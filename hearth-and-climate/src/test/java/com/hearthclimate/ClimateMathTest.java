package com.hearthclimate;

public final class ClimateMathTest {
    private static int checks;
    private static void check(boolean ok, String name) {
        checks++;
        if (!ok) throw new AssertionError(name);
    }
    public static void main(String[] args) {
        check(ClimateMath.biomeTemperature(0.0F) == 35, "cold biome baseline");
        check(ClimateMath.biomeTemperature(0.8F) == 55, "temperate biome baseline");
        check(ClimateMath.biomeTemperature(2.0F) == 85, "desert baseline");
        check(ClimateMath.targetTemperature(0.8F, true, false, 64, false, 0, 0) == 46, "night cools");
        check(ClimateMath.targetTemperature(0.8F, false, true, 64, false, 0, 0) == 50, "rain cools");
        check(ClimateMath.targetTemperature(0.8F, false, false, 64, true, 0, 0) == 37, "water cools");
        check(ClimateMath.targetTemperature(0.8F, false, false, 64, false, 8, 18) == 81, "armor and fire warm");
        check(ClimateMath.approach(50, 80, 1) == 51, "gradual warming");
        check(ClimateMath.approach(50, 20, 3) == 47, "gradual cooling");
        check(ClimateMath.approach(50, 50, 3) == 50, "stable target");
        check(ClimateMath.isCold(24) && !ClimateMath.isCold(25), "cold threshold");
        check(ClimateMath.isSevereCold(11) && !ClimateMath.isSevereCold(12), "severe cold threshold");
        check(ClimateMath.isHot(76) && !ClimateMath.isHot(75), "heat threshold");
        check(ClimateMath.isSevereHeat(91) && !ClimateMath.isSevereHeat(90), "severe heat threshold");
        check(ClimateMath.hydrationAfterDrain(2, 3) == 0, "hydration cannot underflow");
        check(ClimateMath.fatigueAfterAwakeMinute(99) == 100, "fatigue caps");
        System.out.println("PASS: " + checks + " climate assertions");
    }
}
