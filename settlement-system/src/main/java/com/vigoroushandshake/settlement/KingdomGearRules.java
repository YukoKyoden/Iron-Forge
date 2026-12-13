package com.vigoroushandshake.settlement;

import java.util.Map;

/** Pure policy shared by the client and server. Values are tier ordinals. */
public final class KingdomGearRules {
    private KingdomGearRules() {}
    private static final Map<String,int[]> LIMITS=Map.ofEntries(
        Map.entry("sharpness",new int[]{5,5,5,5,6,7}),
        Map.entry("smite",new int[]{5,5,5,5,6,7}),
        Map.entry("bane_of_arthropods",new int[]{5,5,5,5,6,7}),
        Map.entry("protection",new int[]{4,4,4,4,5,6}),
        Map.entry("fire_protection",new int[]{4,4,4,4,5,6}),
        Map.entry("blast_protection",new int[]{4,4,4,4,5,6}),
        Map.entry("projectile_protection",new int[]{4,4,4,4,5,6}),
        Map.entry("efficiency",new int[]{5,5,5,5,6,7}),
        Map.entry("unbreaking",new int[]{3,3,3,3,4,5}),
        Map.entry("fortune",new int[]{3,3,3,3,4,5}),
        Map.entry("looting",new int[]{3,3,3,3,4,5}),
        Map.entry("power",new int[]{5,5,5,5,6,7}),
        Map.entry("feather_falling",new int[]{4,4,4,4,5,6}),
        Map.entry("fire_aspect",new int[]{2,2,2,2,3,4}),
        Map.entry("respiration",new int[]{3,3,3,3,4,5}),
        Map.entry("sweeping_edge",new int[]{3,3,3,3,4,5})
    );
    public static int limit(String id,int tier,int vanilla) {
        int[] limits=LIMITS.get(id); return limits==null?vanilla:limits[Math.max(0,Math.min(5,tier))];
    }
    public static int enchantTier(String id,int level,int vanilla) {
        for(int t=0;t<6;t++) if(level<=limit(id,t,vanilla)) return t;
        return 6;
    }
    public static int combineLimit(String id,int vanilla) {
        int max=limit(id,5,vanilla); return max;
    }
    public static int itemTier(String namespace,String path) {
        if(namespace.equals("minecraft")) {
            if(path.matches("netherite_(sword|axe|pickaxe|shovel|hoe|helmet|chestplate|leggings|boots)")) return 3;
            if(path.matches("diamond_(pickaxe|shovel|hoe|axe)")) return 1;
            if(path.matches("diamond_(sword|helmet|chestplate|leggings|boots)")) return 2;
            if(path.matches("iron_(sword|axe|pickaxe|shovel|hoe|helmet|chestplate|leggings|boots)")||path.startsWith("chainmail_")) return 0;
            if(path.equals("mace")||path.equals("trident")) return 3;
            if(path.equals("elytra")) return 5;
        }
        if(namespace.equals("simplyswords")) {
            if(path.startsWith("netherite_")) return 3;
            if(path.startsWith("diamond_")) return 2;
            if(path.startsWith("iron_")||path.startsWith("gold_")||path.startsWith("golden_")) return 0;
            if(path.startsWith("runic_")) return 4;
            if(path.contains("sword")||path.contains("blade")||path.contains("katana")||path.contains("rapier")
                ||path.contains("spear")||path.contains("dagger")||path.contains("glaive")||path.contains("scythe")
                ||path.contains("saber")||path.contains("claymore")||path.contains("halberd")||path.contains("greataxe")
                ||path.contains("cutlass")||path.contains("chakram")||path.contains("hammer")) return 4;
        }
        return 0;
    }
}
