package com.vigoroushandshake.settlement;

public enum BuildingType {
    DEFENSE("defense", false),
    INDUSTRY("industry", false),
    LIVING("living", false),
    FARM("farm", false),
    BLACKSMITH("blacksmith", false),
    MINE("mine", false),
    WORKSHOP("workshop", false),
    BARRACKS("barracks", false),
    PALACE("palace", false),
    WATCHTOWER("watchtower", true),
    GATEHOUSE("gatehouse", true),
    BALLISTA("ballista", true),
    TRAP("trap", true);

    public final String id;
    public final boolean defensiveStructure;

    BuildingType(String id, boolean defensiveStructure) {
        this.id = id;
        this.defensiveStructure = defensiveStructure;
    }

    public static BuildingType fromId(String id) {
        for (BuildingType type : values()) if (type.id.equals(id)) return type;
        return null;
    }

    public static boolean isDefensiveStructure(String id) {
        BuildingType type = fromId(id);
        return type != null && type.defensiveStructure;
    }
}
