package com.striker4k.pythonhub.data;

/** A custom tool created by the user from a Python script. */
public class Tool {
    public String id;
    public String name;
    public String description;
    public String code;
    public long createdAt;
    public int icon;
    /** JSON array: [{"name":..,"label":..,"default":..}] */
    public String inputsJson = "[]";
}
