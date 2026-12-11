package com.vigoroushandshake.settlement;

public enum BuildingType {
    DEFENSE("defense"),
    INDUSTRY("industry"),
    LIVING("living");

    public final String id;
    BuildingType(String id) { this.id = id; }

    public static BuildingType fromId(String id) {
        for (BuildingType type : values()) if (type.id.equals(id)) return type;
        return null;
    }
}
