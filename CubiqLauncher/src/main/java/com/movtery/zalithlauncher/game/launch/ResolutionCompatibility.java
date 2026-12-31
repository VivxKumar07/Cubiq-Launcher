package com.movtery.zalithlauncher.game.launch;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

final class ResolutionCompatibility {
    private static final String DISABLED = "-Dfabric.debug.disableModIds=";

    private ResolutionCompatibility() {}

    // Both mods scale the world target in this combination. Keep BetterResolution
    // and skip the extra scaler via Fabric for this JVM only.
    static boolean apply(File gameDir, String minecraft, List<String> args) {
        if (!"26.3".equals(minecraft) || args.contains("-Dcubiq.allowStackedScalers=true")) return false;
        int index = -1;
        String existing = "";
        for (int i = 0; i < args.size(); i++) {
            if (args.get(i).startsWith(DISABLED)) {
                index = i;
                existing = args.get(i).substring(DISABLED.length());
            }
        }
        for (String id : existing.split(",")) {
            if ("resolutionscaler".equals(id.trim()) || "betterresolution".equals(id.trim())) return false;
        }

        File[] jars = new File(gameDir, "mods").listFiles(f -> f.isFile()
                && !f.isHidden() && f.getName().endsWith(".jar"));
        if (jars == null) return false;
        boolean better = false, scaler = false;
        for (File jar : jars) {
            try (ZipFile zip = new ZipFile(jar)) {
                ZipEntry entry = zip.getEntry("fabric.mod.json");
                if (entry == null || entry.getSize() < 0 || entry.getSize() > 1048576) continue;
                try (InputStreamReader reader = new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8)) {
                    JsonObject mod = JsonParser.parseReader(reader).getAsJsonObject();
                    if (!mod.has("id") || !mod.has("version")) continue;
                    String id = mod.get("id").getAsString();
                    String version = mod.get("version").getAsString();
                    better |= "betterresolution".equals(id) && "1.1.0".equals(version);
                    scaler |= "resolutionscaler".equals(id) && "1.2.3+mc26.3".equals(version);
                }
            } catch (IOException | RuntimeException ignored) {
                // Let Fabric diagnose unrelated unreadable or malformed mods.
                continue;
            }
            if (better && scaler) {
                String flag = DISABLED + (existing.isEmpty() ? "" : existing + ",") + "resolutionscaler";
                if (index < 0) args.add(flag);
                else args.set(index, flag);
                return true;
            }
        }
        return false;
    }
}
