"""Python Tools Hub - script validator and runner.

This module only ever runs inside the isolated ':sandbox' Android process.
Every public function takes strings and returns a JSON string.

Tool script conventions
-----------------------
* Define ``run()`` - its return value is shown as the tool output.
  Anything printed with ``print()`` is shown too.
* Optional structured inputs (parsed WITHOUT executing the script):

      INPUTS = [("a", "First number", "1"), ("b", "Second number", "2")]

  Each item is ``name`` or ``(name, label[, default])``.  ``run`` may then
  take parameters with those names (``def run(a, b)``), a single dict
  parameter (``def run(inputs)``) or ``**kwargs``.

SECURITY NOTE: this is a best-effort guard, NOT a perfect sandbox.  It blocks
common dangerous modules, confines open() to a private folder, and enforces
time/output/memory limits.  The real isolation is the separate Android
process (no permissions, killable at any time).
"""
import ast
import builtins
import inspect
import json
import os
import platform
import sys
import time
import traceback

BLOCKED_MODULES = frozenset([
    "os", "sys", "subprocess", "socket", "ssl", "ctypes", "shutil",
    "multiprocessing", "threading", "_thread", "importlib", "builtins",
    "io", "_io", "pathlib", "glob", "tempfile", "signal", "pty", "posix",
    "nt", "resource", "gc", "inspect", "webbrowser", "urllib", "http",
    "ftplib", "smtplib", "telnetlib", "asyncio", "selectors", "select",
    "mmap", "fcntl", "pickle", "marshal", "code", "codeop", "runpy",
    "sqlite3", "zipfile", "tarfile", "xmlrpc", "socketserver", "java",
])

MEM_LIMIT_MB = 400
SANDBOX_QUOTA_BYTES = 10 * 1024 * 1024
MAX_INPUTS = 10


# --------------------------------------------------------------------------
# Output capture
# --------------------------------------------------------------------------
class _Capped(object):
    """File-like object that keeps at most `limit` characters."""

    def __init__(self, limit):
        self.parts = []
        self.size = 0
        self.limit = limit
        self.truncated = False

    def write(self, s):
        if not isinstance(s, str):
            s = str(s)
        n = len(s)
        if self.size >= self.limit:
            self.truncated = True
            return n
        room = self.limit - self.size
        if n > room:
            s = s[:room]
            self.truncated = True
        self.parts.append(s)
        self.size += len(s)
        return n

    def flush(self):
        pass

    def isatty(self):
        return False

    def getvalue(self):
        text = "".join(self.parts)
        if self.truncated:
            text += "\n... output truncated"
        return text


# --------------------------------------------------------------------------
# Validation (never executes the script)
# --------------------------------------------------------------------------
def _parse_inputs(value):
    if not isinstance(value, (list, tuple)):
        raise ValueError("INPUTS must be a list")
    out = []
    for item in value:
        if isinstance(item, str):
            name, label, default = item, item, ""
        elif isinstance(item, (list, tuple)) and 1 <= len(item) <= 3:
            name = str(item[0])
            label = str(item[1]) if len(item) > 1 else name
            default = str(item[2]) if len(item) > 2 else ""
        else:
            raise ValueError("each INPUTS item must be name or (name, label, default)")
        if not name.isidentifier():
            raise ValueError("invalid input name %r" % name)
        out.append({"name": name, "label": label, "default": default})
    return out[:MAX_INPUTS]


def validate(code):
    res = {"ok": False, "error": "", "line": 0, "has_run": False,
           "inputs": [], "warnings": []}
    try:
        tree = ast.parse(code, "<tool>", "exec")
    except SyntaxError as e:
        res["error"] = "SyntaxError: %s (line %s)" % (e.msg, e.lineno)
        res["line"] = e.lineno or 0
        return json.dumps(res)
    except Exception as e:  # e.g. null bytes
        res["error"] = "%s: %s" % (type(e).__name__, e)
        return json.dumps(res)

    for node in tree.body:
        if isinstance(node, ast.FunctionDef) and node.name == "run":
            res["has_run"] = True
        elif isinstance(node, ast.Assign):
            for target in node.targets:
                if isinstance(target, ast.Name) and target.id == "INPUTS":
                    try:
                        res["inputs"] = _parse_inputs(ast.literal_eval(node.value))
                    except Exception as e:
                        res["error"] = "INPUTS problem (line %d): %s" % (node.lineno, e)
                        res["line"] = node.lineno
                        return json.dumps(res)

    for node in ast.walk(tree):
        names = []
        if isinstance(node, ast.Import):
            names = [a.name for a in node.names]
        elif isinstance(node, ast.ImportFrom) and node.module and node.level == 0:
            names = [node.module]
        for n in names:
            if n.split(".")[0] in BLOCKED_MODULES:
                res["error"] = ("Import of '%s' is blocked in the sandbox (line %d)"
                                % (n.split(".")[0], node.lineno))
                res["line"] = node.lineno
                return json.dumps(res)

    res["ok"] = True
    return json.dumps(res)


# --------------------------------------------------------------------------
# Execution
# --------------------------------------------------------------------------
def _make_open(sandbox):
    root = os.path.realpath(sandbox)
    real_open = builtins.open

    def safe_open(file, mode="r", *args, **kwargs):
        if not isinstance(file, str):
            raise PermissionError("Only file paths inside the sandbox folder can be opened")
        path = os.path.realpath(os.path.join(root, file))
        if path != root and not path.startswith(root + os.sep):
            raise PermissionError("Access outside the sandbox folder is blocked")
        return real_open(path, mode, *args, **kwargs)

    return safe_open


def _make_builtins(sandbox):
    safe = dict(vars(builtins))
    for name in ("input", "breakpoint", "exit", "quit", "help",
                 "copyright", "credits", "license"):
        safe.pop(name, None)
    real_import = builtins.__import__

    def guarded_import(name, globals=None, locals=None, fromlist=(), level=0):
        # Imports done by the standard library itself pass their own module
        # globals and are allowed.  Imports from user code (module name
        # "__main__", or a direct __import__ call without globals) are checked.
        from_user = globals is None or globals.get("__name__") == "__main__"
        if from_user and level == 0:
            root = name.split(".")[0]
            if root in BLOCKED_MODULES:
                raise ImportError("Import of '%s' is blocked in the Tools Hub sandbox" % root)
        return real_import(name, globals, locals, fromlist, level)

    safe["__import__"] = guarded_import
    safe["open"] = _make_open(sandbox)
    return safe


def _call_run(fn, inputs):
    try:
        params = inspect.signature(fn).parameters
    except (TypeError, ValueError):
        return fn()
    if not params:
        return fn()
    if any(p.kind == p.VAR_KEYWORD for p in params.values()):
        return fn(**inputs)
    names = [n for n, p in params.items()
             if p.kind in (p.POSITIONAL_OR_KEYWORD, p.KEYWORD_ONLY)]
    if any(n in inputs for n in names):
        return fn(**dict((n, inputs[n]) for n in names if n in inputs))
    if len(params) == 1:
        return fn(inputs)
    return fn()


def _format(value):
    if value is None:
        return ""
    if isinstance(value, str):
        return value
    if isinstance(value, (bool, int, float)):
        return str(value)
    if isinstance(value, (dict, list, tuple)):
        try:
            return json.dumps(value, indent=2, ensure_ascii=False, default=str)
        except Exception:
            pass
    return str(value)


def _rss_mb():
    try:
        with open("/proc/self/statm") as f:
            pages = int(f.read().split()[1])
        return pages * 4096 / (1024.0 * 1024.0)
    except Exception:
        return 0


def _clean_traceback():
    etype, err, tb = sys.exc_info()
    last = "".join(traceback.format_exception_only(etype, err)).strip()
    if isinstance(err, SyntaxError):
        return "SyntaxError: %s (line %s)" % (err.msg, err.lineno)
    frames = [f for f in traceback.extract_tb(tb) if f.filename == "<tool>"]
    lines = []
    if frames:
        lines.append("Traceback (most recent call last):")
        for f in frames:
            lines.append("  line %d, in %s" % (f.lineno, f.name))
    lines.append(last)
    return "\n".join(lines)


def _enforce_quota(sandbox):
    total = 0
    paths = []
    for base, _dirs, files in os.walk(sandbox):
        for name in files:
            p = os.path.join(base, name)
            try:
                total += os.path.getsize(p)
                paths.append(p)
            except OSError:
                pass
    if total > SANDBOX_QUOTA_BYTES:
        for p in paths:
            try:
                os.remove(p)
            except OSError:
                pass
        return True
    return False


def execute(code, inputs_json, timeout_s, sandbox_dir, max_output):
    timeout_s = float(timeout_s)
    max_output = int(max_output)
    try:
        inputs = json.loads(inputs_json or "{}")
        if not isinstance(inputs, dict):
            inputs = {}
    except ValueError:
        inputs = {}

    try:
        os.makedirs(sandbox_dir, exist_ok=True)
        os.chdir(sandbox_dir)
    except OSError:
        pass

    out = _Capped(max_output)
    ok = True
    error = ""
    result_text = ""
    start = time.time()
    counter = [0]

    def tracer(frame, event, arg):
        counter[0] += 1
        if time.time() - start > timeout_s:
            raise TimeoutError("Execution stopped: time limit of %d s exceeded" % int(timeout_s))
        if counter[0] % 20000 == 0 and _rss_mb() > MEM_LIMIT_MB:
            raise MemoryError("Execution stopped: memory limit of %d MB exceeded" % MEM_LIMIT_MB)
        return tracer

    globs = {"__name__": "__main__", "__builtins__": _make_builtins(sandbox_dir)}
    old_out, old_err = sys.stdout, sys.stderr
    sys.stdout = out
    sys.stderr = out
    try:
        try:
            compiled = compile(code, "<tool>", "exec")
            sys.settrace(tracer)
            exec(compiled, globs)
            fn = globs.get("run")
            if callable(fn):
                result_text = _format(_call_run(fn, inputs))
        finally:
            sys.settrace(None)
    except BaseException:
        ok = False
        error = _clean_traceback()
    finally:
        sys.stdout, sys.stderr = old_out, old_err

    notes = ""
    try:
        if _enforce_quota(sandbox_dir):
            notes = "Sandbox storage limit (10 MB) exceeded - files were deleted."
    except Exception:
        pass

    return json.dumps({
        "ok": ok,
        "stdout": out.getvalue(),
        "result": result_text,
        "error": error,
        "notes": notes,
        "ms": int((time.time() - start) * 1000),
    })


def info():
    return json.dumps({
        "version": platform.python_version(),
        "implementation": platform.python_implementation(),
        "machine": platform.machine(),
    })
