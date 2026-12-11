package com.hearthclimate;

public final class ClimateMath {
    private ClimateMath() {}

    public static int clampTemperature(int value) { return Math.max(-90, Math.min(90, value)); }
    public static int clampPercent(int value) { return Math.max(0, Math.min(100, value)); }

    public static int biomeBase(float biomeTemperature) {
        if (!Float.isFinite(biomeTemperature)) return 0;
        if (biomeTemperature >= 1.5F) return 49;
        if (biomeTemperature <= 0.15F) return -36;
        return 0;
    }

    public static int approach(int current, int ambient, int step) {
        int delta = Math.max(-Math.max(0, step), Math.min(Math.max(0, step), ambient - current));
        return clampTemperature(current + delta);
    }

    public static int temperatureStep(int current, int ambient, boolean inWater, boolean combatWarmth) {
        if (inWater && ambient < current) return 4;
        int step = Math.abs(ambient) >= Math.abs(current) ? 3 : ambient < 0 ? 3 : ambient > 0 ? 2 : 1;
        if (combatWarmth && ambient > current) step = 4;
        return step;
    }

    public static int thirstIncrement(int temperature) { return temperature >= 35 ? 4 : 1; }
    public static int thirstPercent(int waterTicks) { return clampPercent(100 - Math.max(0, waterTicks) / 36); }
    public static int exhaustionPercent(int awakeTicks) { return clampPercent(Math.max(0, awakeTicks) * 100 / 24000); }

    public static String condition(int temperature) {
        if (temperature <= -60) return "Freezing";
        if (temperature <= -30) return "Cold";
        if (temperature <= -15) return "Cool";
        if (temperature >= 55) return "Overheating";
        if (temperature >= 35) return "Hot";
        if (temperature >= 15) return "Warm";
        return "Comfortable";
    }

    public static int coldHeartsAfterRecovery(int coldHearts) { return Math.max(0, coldHearts - 1); }
    public static int coldHeartsAfterExposure(int coldHearts) { return Math.min(3, coldHearts + 1); }
    public static int frostbiteAfterExposure(int frostbite) { return Math.min(3, frostbite + 1); }
}
