package com.hearthclimate;

public final class ClimateMath {
    private ClimateMath() {}

    public static int clamp(int value) { return Math.max(0, Math.min(100, value)); }

    public static int approach(int current, int target, int step) {
        if (current < target) return Math.min(target, current + Math.max(0, step));
        if (current > target) return Math.max(target, current - Math.max(0, step));
        return current;
    }

    /** Biome temperature is normally around 0.0 in cold biomes and 2.0 in deserts. */
    public static int biomeTemperature(float biomeTemperature) {
        if (!Float.isFinite(biomeTemperature)) return 50;
        return clamp(Math.round(35 + biomeTemperature * 25));
    }

    public static int targetTemperature(float biome, boolean night, boolean raining,
                                         int altitude, boolean inWater, int armorWarmth,
                                         int nearbyHeat) {
        int value = biomeTemperature(biome);
        if (night) value -= 9;
        if (raining) value -= 5;
        if (altitude > 80) value -= Math.min(12, (altitude - 80) / 8);
        if (inWater) value -= 18;
        value += armorWarmth;
        value += nearbyHeat;
        return clamp(value);
    }

    public static boolean isCold(int temperature) { return temperature < 25; }
    public static boolean isSevereCold(int temperature) { return temperature < 12; }
    public static boolean isHot(int temperature) { return temperature > 75; }
    public static boolean isSevereHeat(int temperature) { return temperature > 90; }

    public static int hydrationAfterDrain(int hydration, int amount) {
        return clamp(hydration - Math.max(0, amount));
    }

    public static int fatigueAfterAwakeMinute(int fatigue) {
        return clamp(fatigue + 1);
    }

    public static int comfortBand(int temperature) {
        if (temperature < 25) return -1;
        if (temperature > 75) return 1;
        return 0;
    }
}
