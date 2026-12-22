package com.maceflow.client;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** Small watermark and keybind panel inspired by the reference clip. */
public final class MaceFlowHud {
    private MaceFlowHud() { }

    public static void register() {
        HudElementRegistry.attachElementAfter(
                VanillaHudElements.HOTBAR,
                Identifier.fromNamespaceAndPath("maceflow", "overlay"),
                MaceFlowHud::extract
        );
    }

    private static void extract(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        MaceFlowConfig config = MaceFlowConfig.get();
        if (mc.player == null || mc.gui.hud.isHidden() || mc.gui.screen() != null) return;

        int accent = MaceFlowScreen.accentColor(config.theme);
        if (config.watermark) {
            graphics.fill(8, 8, 100, 29, 0xA910111A);
            graphics.fill(8, 8, 11, 29, accent);
            graphics.text(mc.font, "MaceFlow", 17, 14, 0xFFF3F4FA, true);
            graphics.text(mc.font, "2.7.2", 71, 16, 0xFF9AA0B2, false);
        }

        if (config.keybindsHud) {
            int x = Math.max(8, mc.getWindow().getGuiScaledWidth() - 164);
            int y = 12;
            graphics.fill(x, y, x + 154, y + 84, 0xC90B0D16);
            graphics.fill(x, y, x + 154, y + 2, accent);
            graphics.outline(x, y, 154, 84, 0x705E657B);
            graphics.text(mc.font, "KEYBINDS", x + 10, y + 8, 0xFFE8EAF2, true);
            graphics.text(mc.font, "SpearBoost", x + 10, y + 25, config.spearBoostEnabled ? 0xFFE7E9F2 : 0xFF777D8B, false);
            graphics.text(mc.font, MaceFlowClient.keyName(MaceFlowClient.spearKey), x + 119, y + 25, accent, true);
            graphics.text(mc.font, "Stun Slam", x + 10, y + 42, config.stunSlamEnabled ? 0xFFE7E9F2 : 0xFF777D8B, false);
            graphics.text(mc.font, "LMB", x + 119, y + 42, accent, true);
            graphics.text(mc.font, "Pearl Catch", x + 10, y + 59, config.pearlCatchEnabled ? 0xFFE7E9F2 : 0xFF777D8B, false);
            graphics.text(mc.font, MaceFlowClient.keyName(MaceFlowClient.pearlKey), x + 119, y + 59, accent, true);
        }
    }
}
