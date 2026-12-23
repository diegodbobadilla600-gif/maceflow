package com.maceflow.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Persistent client settings for MaceFlow. */
public final class MaceFlowConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("maceflow.json");
    private static MaceFlowConfig instance = new MaceFlowConfig();

    public int configVersion = 5;
    public boolean spearBoostEnabled = true;
    public boolean stunSlamEnabled = true;
    public boolean pearlCatchEnabled = true;
    public boolean keybindsHud = true;
    public boolean watermark = true;
    public String theme = "Aqua";

    // Minecraft 26.3 SDL scancodes (not GLFW keycodes).
    public int menuKey = InputConstants.KEY_RSHIFT;
    public int spearBoostKey = InputConstants.KEY_K;
    public int stunToggleKey = InputConstants.KEY_M;
    public int pearlCatchKey = InputConstants.KEY_DELETE;

    public static MaceFlowConfig get() {
        return instance;
    }

    public static void load() {
        if (Files.notExists(FILE)) {
            instance = new MaceFlowConfig();
            save();
            return;
        }
        try (Reader reader = Files.newBufferedReader(FILE)) {
            MaceFlowConfig loaded = GSON.fromJson(reader, MaceFlowConfig.class);
            instance = loaded == null ? new MaceFlowConfig() : loaded;
            instance.validate();
            save();
        } catch (IOException | RuntimeException exception) {
            System.err.println("[MaceFlow] Não foi possível ler maceflow.json; usando padrões. " + exception.getMessage());
            instance = new MaceFlowConfig();
            save();
        }
    }

    public static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer writer = Files.newBufferedWriter(FILE)) {
                GSON.toJson(instance, writer);
            }
        } catch (IOException exception) {
            System.err.println("[MaceFlow] Não foi possível salvar maceflow.json: " + exception.getMessage());
        }
    }

    private void validate() {
        if (configVersion < 5) {
            // Reset prototype key values: older builds stored GLFW or unchecked SDL values.
            menuKey = InputConstants.KEY_RSHIFT;
            spearBoostKey = InputConstants.KEY_K;
            stunToggleKey = InputConstants.KEY_M;
            pearlCatchKey = InputConstants.KEY_DELETE;
            configVersion = 5;
        }
        if (theme == null || !theme.matches("Amethyst|Aqua|Rose|Gold|Obsidian")) theme = "Aqua";
        menuKey = validKey(menuKey, InputConstants.KEY_RSHIFT);
        spearBoostKey = validKey(spearBoostKey, InputConstants.KEY_K);
        stunToggleKey = validKey(stunToggleKey, InputConstants.KEY_M);
        pearlCatchKey = validKey(pearlCatchKey, InputConstants.KEY_DELETE);
    }

    /** True only for an addressable SDL keyboard scancode. */
    public static boolean isValidScancode(InputConstants.Key key) {
        return key != null
                && key.getType() == InputConstants.Type.KEYBOARD
                && key.getValue() > 0
                && key.getValue() < 512;
    }

    private static int validKey(int value, int fallback) {
        return value > 0 && value < 512 ? value : fallback;
    }
}
