package com.hearthclimate;

public final class ClimateMathTest {
    private static int checks;
    private static void check(boolean ok, String name) {
        checks++;
        if (!ok) throw new AssertionError(name);
    }
    public static void main(String[] args) {
        check(ClimateMath.biomeBase(1.5F) == 49, "hot biome baseline");
        check(ClimateMath.biomeBase(0.15F) == -36, "cold biome baseline");
        check(ClimateMath.biomeBase(0.8F) == 0, "temperate baseline");
        check(ClimateMath.approach(0, 49, 2) == 2, "gradual warming");
        check(ClimateMath.approach(0, -36, 3) == -3, "gradual cooling");
        check(ClimateMath.temperatureStep(0, 49, false, false) == 3, "ambient step");
        check(ClimateMath.temperatureStep(10, -36, true, false) == 4, "water cools faster");
        check(ClimateMath.temperatureStep(10, 58, false, true) == 4, "combat warmth");
        check(ClimateMath.clampTemperature(-120) == -90 && ClimateMath.clampTemperature(120) == 90, "temperature bounds");
        check(ClimateMath.thirstIncrement(34) == 1 && ClimateMath.thirstIncrement(35) == 4, "heat accelerates thirst");
        check(ClimateMath.thirstPercent(0) == 100 && ClimateMath.thirstPercent(3600) == 0, "thirst gauge");
        check(ClimateMath.exhaustionPercent(12000) == 50 && ClimateMath.exhaustionPercent(24000) == 100, "awake gauge");
        check(ClimateMath.condition(-60).equals("Freezing"), "freezing label");
        check(ClimateMath.condition(62).equals("Overheating"), "overheating label");
        check(ClimateMath.coldHeartsAfterExposure(3) == 3, "cold heart cap");
        check(ClimateMath.coldHeartsAfterRecovery(1) == 0, "cold recovery");
        check(ClimateMath.frostbiteAfterExposure(2) == 3, "frostbite cap");
        System.out.println("PASS: " + checks + " climate assertions");
    }
}
