package com.maceflow.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Client-only MaceFlow implementation for Minecraft 26.3 (SDL input). */
public final class MaceFlowClient implements ClientModInitializer {
    private static final Macro MACRO = new Macro();

    public static KeyMapping menuKey;
    public static KeyMapping spearKey;
    public static KeyMapping stunToggleKey;
    public static KeyMapping pearlKey;

    private static int spearCycle;
    private static int stunCooldown;

    @Override
    public void onInitializeClient() {
        MaceFlowConfig.load();
        MaceFlowConfig cfg = MaceFlowConfig.get();
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("maceflow", "main")
        );

        menuKey = register("key.maceflow.clickgui", cfg.menuKey, category);
        spearKey = register("key.maceflow.spearboost", cfg.spearBoostKey, category);
        stunToggleKey = register("key.maceflow.toggle_stunslam", cfg.stunToggleKey, category);
        pearlKey = register("key.maceflow.pearlcatch", cfg.pearlCatchKey, category);

        MaceFlowHud.register();
        ClientTickEvents.END_CLIENT_TICK.register(MaceFlowClient::tick);
    }

    private static KeyMapping register(String translationKey, int scancode, KeyMapping.Category category) {
        int safeScancode = scancode > 0 && scancode < 512 ? scancode : InputConstants.KEY_RSHIFT;
        // Minecraft 26.3 uses SDL physical scancodes. Specify KEYBOARD explicitly;
        // the legacy 3-argument keysym constructor is not used for SDL bindings.
        return KeyMappingHelper.registerKeyMapping(new KeyMapping(
                translationKey,
                InputConstants.Type.KEYBOARD,
                safeScancode,
                category
        ));
    }

    private static void tick(Minecraft mc) {
        // The ClickGUI shortcut is also usable on the title screen.
        while (menuKey.consumeClick()) {
            if (mc.gui.screen() == null) mc.gui.setScreen(new MaceFlowScreen());
            else if (mc.gui.screen() instanceof MaceFlowScreen) mc.gui.setScreen(null);
        }

        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.gameMode == null) {
            MACRO.clear();
            stunCooldown = 0;
            return;
        }

        // Avoid triggering combat actions while a menu or chat field is open.
        if (mc.gui.screen() != null) return;

        MaceFlowConfig cfg = MaceFlowConfig.get();
        while (stunToggleKey.consumeClick()) {
            cfg.stunSlamEnabled = !cfg.stunSlamEnabled;
            MaceFlowConfig.save();
            say(mc, "Stun Slam " + (cfg.stunSlamEnabled ? "ON" : "OFF"));
        }

        MACRO.tick(mc);
        if (stunCooldown > 0) stunCooldown--;
        if (MACRO.isRunning()) return;

        while (spearKey.consumeClick()) {
            if (cfg.spearBoostEnabled) startSpearBoost(mc, player);
        }
        while (pearlKey.consumeClick()) {
            if (cfg.pearlCatchEnabled) startPearlCatch(mc, player);
        }

        if (cfg.stunSlamEnabled && stunCooldown == 0) {
            tryStunSlam(mc, player);
        }
    }

    private static void say(Minecraft mc, String message) {
        mc.gui.hud.getChat().addClientSystemMessage(Component.literal("[MaceFlow] " + message));
    }

    private static String itemPath(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
    }

    private static int findHotbar(LocalPlayer player, Predicate<ItemStack> predicate) {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.isEmpty() && predicate.test(stack)) return slot;
        }
        return -1;
    }

    private static List<Integer> findSpears(LocalPlayer player) {
        List<Integer> result = new ArrayList<>();
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.isEmpty() && itemPath(stack).endsWith("_spear")) result.add(slot);
        }
        return result;
    }

    private static void select(LocalPlayer player, int slot) {
        player.getInventory().setSelectedSlot(slot);
    }

    /** Selects the next spear, performs one normal attack, and restores the slot. */
    private static void startSpearBoost(Minecraft mc, LocalPlayer player) {
        List<Integer> spears = findSpears(player);
        if (spears.isEmpty()) {
            say(mc, "SpearBoost: coloque uma lança na hotbar.");
            return;
        }

        int originalSlot = player.getInventory().getSelectedSlot();
        int spearSlot = spears.get(spearCycle++ % spears.size());
        MACRO.then(0, () -> select(player, spearSlot));
        MACRO.then(0, () -> {
            Entity target = mc.crosshairPickEntity;
            if (target != null && target.isAlive()) mc.gameMode.attack(player, target);
        });
        MACRO.then(2, () -> select(player, originalSlot));
    }

    /**
     * If an entity is visibly blocking with a shield, switches to an axe for the first hit,
     * then to a mace for the follow-up. Both actions still go through the normal game mode.
     */
    private static void tryStunSlam(Minecraft mc, LocalPlayer player) {
        if (!mc.options.keyAttack.isDown()) return;
        Entity target = mc.crosshairPickEntity;
        if (!(target instanceof LivingEntity living) || !living.isAlive() || !living.isBlocking()) return;

        int axeSlot = findHotbar(player, stack -> itemPath(stack).endsWith("_axe"));
        int maceSlot = findHotbar(player, stack -> stack.is(Items.MACE));
        if (axeSlot < 0 || maceSlot < 0) return;

        int originalSlot = player.getInventory().getSelectedSlot();
        MACRO.then(0, () -> select(player, axeSlot));
        MACRO.then(0, () -> {
            if (living.isAlive()) {
                mc.gameMode.attack(player, living);
            }
        });
        MACRO.then(1, () -> select(player, maceSlot));
        MACRO.then(0, () -> {
            if (living.isAlive()) {
                mc.gameMode.attack(player, living);
            }
        });
        MACRO.then(1, () -> select(player, originalSlot));
        stunCooldown = 12;
    }

    /** Throws a pearl, tracks the projectile briefly, aims the wind charge, then restores view/slot. */
    private static void startPearlCatch(Minecraft mc, LocalPlayer player) {
        int pearlSlot = findHotbar(player, stack -> stack.is(Items.ENDER_PEARL));
        int windSlot = findHotbar(player, stack -> stack.is(Items.WIND_CHARGE));
        if (pearlSlot < 0 || windSlot < 0) {
            say(mc, "Pearl Catch: precisa de Ender Pearl e Wind Charge na hotbar.");
            return;
        }

        int originalSlot = player.getInventory().getSelectedSlot();
        Entity[] pearl = new Entity[1];
        float[] oldRotation = new float[2];
        boolean[] rotationChanged = new boolean[1];

        MACRO.then(0, () -> {
            select(player, pearlSlot);
            mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
        });
        // Retry briefly until the just-thrown pearl appears. On timeout the queue continues
        // so that the original slot is still restored below.
        MACRO.thenTry(1, 6, game -> {
            pearl[0] = findOwnedPearl(game, player);
            return pearl[0] != null;
        });
        MACRO.then(0, () -> {
            Entity target = pearl[0];
            if (target == null || !target.isAlive()) return;
            select(player, windSlot);
            oldRotation[0] = player.getYRot();
            oldRotation[1] = player.getXRot();
            rotationChanged[0] = true;
            Vec3 aim = target.position().add(target.getDeltaMovement().scale(2.0));
            Vec3 eye = player.getEyePosition();
            double dx = aim.x - eye.x;
            double dy = aim.y - eye.y;
            double dz = aim.z - eye.z;
            double horizontal = Math.sqrt(dx * dx + dz * dz);
            player.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
            player.setXRot((float) -Math.toDegrees(Math.atan2(dy, horizontal)));
        });
        MACRO.then(1, () -> {
            if (pearl[0] != null && pearl[0].isAlive()) {
                mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
            }
            if (rotationChanged[0]) {
                player.setYRot(oldRotation[0]);
                player.setXRot(oldRotation[1]);
            }
        });
        MACRO.then(1, () -> select(player, originalSlot));
    }

    private static Entity findOwnedPearl(Minecraft mc, LocalPlayer player) {
        List<Entity> nearby = mc.level.getEntities(player, player.getBoundingBox().inflate(10.0),
                entity -> entity instanceof ThrownEnderpearl);
        Entity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity entity : nearby) {
            boolean belongsToPlayer = entity instanceof Projectile projectile && projectile.getOwner() == player;
            double distance = entity.distanceToSqr(player);
            if ((belongsToPlayer || distance < 36.0) && distance < bestDistance) {
                best = entity;
                bestDistance = distance;
            }
        }
        return best;
    }

    public static String keyName(KeyMapping mapping) {
        return mapping == null ? "—" : mapping.getTranslatedKeyMessage().getString();
    }
}
