package com.hearthclimate;

import java.io.InputStream;
import java.io.OutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.neoforged.fml.loading.FMLPaths;

final class Settings {
    static final Properties P = new Properties();
    private Settings() {}

    static void load() {
        P.setProperty("temperatureEnabled", "true");
        P.setProperty("thirstEnabled", "true");
        P.setProperty("fatigueEnabled", "true");
        P.setProperty("effectsEnabled", "true");
        P.setProperty("hud", "true");
        P.setProperty("temperatureStepTicks", "40");
        P.setProperty("thirstDrainTicks", "1200");
        P.setProperty("fatigueDrainTicks", "1200");
        P.setProperty("daySleepTicks", "400");
        P.setProperty("hudOffsetX", "0");
        P.setProperty("hudOffsetY", "0");
        Path file = FMLPaths.CONFIGDIR.get().resolve("hearthclimate.properties");
        try {
            Files.createDirectories(file.getParent());
            if (Files.exists(file)) try (InputStream in = Files.newInputStream(file)) { P.load(in); }
            try (OutputStream out = Files.newOutputStream(file)) {
                P.store(out, "Hearth & Climate - server-authoritative survival settings; restart after changes.");
            }
        } catch (IOException e) {
            System.err.println("[Hearth & Climate] Config: " + e);
        }
    }

    static boolean on(String key) { return Boolean.parseBoolean(P.getProperty(key, "true")); }
    static int num(String key, int fallback, int min, int max) {
        try { return Math.max(min, Math.min(max, Integer.parseInt(P.getProperty(key)))); }
        catch (Exception e) { return fallback; }
    }
}
