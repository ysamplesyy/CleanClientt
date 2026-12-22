package de.cleanclient;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ConfigStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("cleanclient.json");
    private ConfigStore() {}

    public static void load() {
        if (!Files.exists(FILE)) return;
        try {
            var data = GSON.fromJson(Files.readString(FILE), ConfigData.class);
            if (data == null || data.modules == null) return;
            for (ClientModule module : ModuleRegistry.MODULES) {
                ModuleData saved = data.modules.get(module.name);
                if (saved == null && module.name.equals("Bigger Hitboxes"))
                    saved = data.modules.get("Bigger Hitboxes (visual)");
                if (saved == null) continue;
                module.enabled = saved.enabled;
                module.favorite = saved.favorite;
                if (saved.guiX != null && saved.guiY != null) { module.guiX = saved.guiX; module.guiY = saved.guiY; }
                module.keyCode = saved.keyCode >= 0 && saved.keyCode <= 348 ? saved.keyCode : 0;
                double defaultRange = module.name.equals("Player ESP") ? 64.0
                        : module.name.equals("Auto Crystal") ? 5.0
                        : module.name.equals("Bigger Hitboxes") ? 6.0 : 3.0;
                double maxRange = module.name.equals("Player ESP") ? 128.0 : 64.0;
                module.range = Double.isFinite(saved.range) && saved.range >= 1.0
                        ? Math.min(maxRange, saved.range) : defaultRange;
                module.minFallHeight = Double.isFinite(saved.minFallHeight) && saved.minFallHeight >= 0.0
                        ? Math.min(20.0, saved.minFallHeight) : 3.0;
                module.delayMs = Math.max(0, Math.min(500, saved.delayMs));
                module.delayTicks = saved.delayTicks < 1 ? 4 : Math.min(40, saved.delayTicks);
                module.hungerThreshold = saved.hungerThreshold < 1 ? 10 : Math.min(20, saved.hungerThreshold);
                module.visualHitboxSize = !Double.isFinite(saved.visualHitboxSize) || saved.visualHitboxSize < 1.0
                        ? 1.5 : Math.min(2.5, saved.visualHitboxSize);
                module.flySpeed = !Double.isFinite(saved.flySpeed) || saved.flySpeed < 0.01
                        ? 0.05 : Math.min(0.20, saved.flySpeed);
                module.hudX = Math.max(0, saved.hudX);
                module.hudY = Math.max(0, saved.hudY);
                module.hudAlpha = saved.hudAlpha <= 0 ? 210 : Math.min(255, saved.hudAlpha);
                module.hudColor = saved.hudColor == 0 ? 0x62B6FF : saved.hudColor;
            }
        } catch (Exception ignored) { }
    }

    public static void save() {
        try {
            ConfigData data = new ConfigData();
            for (ClientModule module : ModuleRegistry.MODULES) {
                ModuleData saved = new ModuleData();
                saved.enabled = module.enabled; saved.favorite = module.favorite; saved.guiX = module.guiX; saved.guiY = module.guiY; saved.keyCode = module.keyCode;
                saved.range = module.range; saved.minFallHeight = module.minFallHeight; saved.delayMs = module.delayMs;
                saved.delayTicks = module.delayTicks; saved.hungerThreshold = module.hungerThreshold; saved.visualHitboxSize = module.visualHitboxSize; saved.flySpeed = module.flySpeed;
                saved.hudX = module.hudX; saved.hudY = module.hudY;
                saved.hudAlpha = module.hudAlpha; saved.hudColor = module.hudColor;
                data.modules.put(module.name, saved);
            }
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(data));
        } catch (IOException ignored) { }
    }

    private static final class ConfigData { Map<String, ModuleData> modules = new LinkedHashMap<>(); }
    private static final class ModuleData { boolean enabled; boolean favorite; Integer guiX; Integer guiY; int keyCode; double range; double minFallHeight; int delayMs; int delayTicks = 4; int hungerThreshold = 10; double visualHitboxSize = 1.5; double flySpeed = 0.05; int hudX = 8; int hudY = 8; int hudAlpha = 210; int hudColor = 0x62B6FF; }
}
