package com.maceflow.client;

import java.util.List;
import java.util.function.Predicate;

import org.lwjgl.glfw.GLFW;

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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public class MaceFlowClient implements ClientModInitializer {
	// Liga/desliga cada função
	private static boolean spearBoostOn = true;
	private static boolean stunSlamOn = true;
	private static boolean pearlCatchOn = true;

	private static KeyMapping spearKey;
	private static KeyMapping pearlKey;
	private static KeyMapping toggleSpear;
	private static KeyMapping toggleStun;
	private static KeyMapping togglePearl;

	private static final Macro macro = new Macro();
	private static int spearCycle = 0;
	private static int cooldown = 0;

	@Override
	public void onInitializeClient() {
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("maceflow", "main"));

		spearKey = reg("key.maceflow.spearboost", GLFW.GLFW_KEY_R, category);
		pearlKey = reg("key.maceflow.pearlcatch", GLFW.GLFW_KEY_B, category);
		toggleSpear = reg("key.maceflow.toggle_spearboost", GLFW.GLFW_KEY_UNKNOWN, category);
		toggleStun = reg("key.maceflow.toggle_stunslam", GLFW.GLFW_KEY_UNKNOWN, category);
		togglePearl = reg("key.maceflow.toggle_pearlcatch", GLFW.GLFW_KEY_UNKNOWN, category);

		ClientTickEvents.END_CLIENT_TICK.register(MaceFlowClient::tick);
	}

	private static KeyMapping reg(String name, int key, KeyMapping.Category category) {
		return KeyMappingHelper.registerKeyMapping(new KeyMapping(name, InputConstants.Type.KEYSYM, key, category));
	}

	private static void say(Minecraft mc, String text) {
		mc.gui.getChat().addMessage(Component.literal("[MaceFlow] " + text));
	}

	private static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null || mc.level == null || mc.gameMode == null) {
			macro.clear();
			return;
		}

		// Toggles (funcionam sempre que a tecla for apertada)
		while (toggleSpear.consumeClick()) {
			spearBoostOn = !spearBoostOn;
			say(mc, "SpearBoost: " + (spearBoostOn ? "ON" : "OFF"));
		}
		while (toggleStun.consumeClick()) {
			stunSlamOn = !stunSlamOn;
			say(mc, "Stun Slam: " + (stunSlamOn ? "ON" : "OFF"));
		}
		while (togglePearl.consumeClick()) {
			pearlCatchOn = !pearlCatchOn;
			say(mc, "Pearl Catch: " + (pearlCatchOn ? "ON" : "OFF"));
		}

		macro.tick(mc);
		if (cooldown > 0) cooldown--;

		// Não faz nada com menu aberto
		if (mc.screen != null) {
			while (spearKey.consumeClick()) { }
			while (pearlKey.consumeClick()) { }
			return;
		}

		while (spearKey.consumeClick()) {
			if (spearBoostOn && !macro.isRunning()) startSpearBoost(mc, player);
		}
		while (pearlKey.consumeClick()) {
			if (pearlCatchOn && !macro.isRunning()) startPearlCatch(mc, player);
		}
		if (stunSlamOn && !macro.isRunning() && cooldown == 0) {
			tryStunSlam(mc, player);
		}
	}

	// ---------- helpers ----------

	private static String path(ItemStack stack) {
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
	}

	private static int findHotbar(LocalPlayer player, Predicate<ItemStack> test) {
		for (int i = 0; i < 9; i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (!stack.isEmpty() && test.test(stack)) return i;
		}
		return -1;
	}

	private static void select(LocalPlayer player, int slot) {
		player.getInventory().setSelectedSlot(slot);
	}

	// ---------- SpearBoost ----------
	// Pega as lanças da hotbar, troca sozinho entre elas e dá o golpe (jab) de cada uma,
	// sem você precisar apertar 1-9 toda hora. Depois volta pro slot original.
	private static void startSpearBoost(Minecraft mc, LocalPlayer player) {
		int original = player.getInventory().getSelectedSlot();
		List<Integer> spears = new java.util.ArrayList<>();
		for (int i = 0; i < 9; i++) {
			ItemStack s = player.getInventory().getItem(i);
			if (!s.isEmpty() && path(s).endsWith("_spear")) spears.add(i);
		}
		if (spears.isEmpty()) {
			say(mc, "SpearBoost: nenhuma lança na hotbar.");
			return;
		}
		spearCycle = (spearCycle + 1) % spears.size();
		int slot = spears.get(spearCycle);
		macro.then(0, () -> select(player, slot));
		macro.then(1, () -> KeyMapping.click(InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_LEFT)));
		macro.then(3, () -> select(player, original));
	}

	// ---------- Stun Slam / Shield Breaker ----------
	// Segurando o botão de ataque num inimigo com escudo levantado: machado (quebra o escudo)
	// e logo depois a mace (dano da mace).
	private static void tryStunSlam(Minecraft mc, LocalPlayer player) {
		if (!mc.options.keyAttack.isDown()) return;
		Entity target = mc.crosshairPickEntity;
		if (!(target instanceof LivingEntity living) || !living.isBlocking()) return;

		int axe = findHotbar(player, s -> path(s).endsWith("_axe"));
		int mace = findHotbar(player, s -> s.is(Items.MACE));
		if (axe < 0 || mace < 0) return;

		int original = player.getInventory().getSelectedSlot();
		macro.then(0, () -> {
			select(player, axe);
			mc.gameMode.attack(player, living);
			player.swing(InteractionHand.MAIN_HAND);
		});
		macro.then(1, () -> {
			select(player, mace);
			mc.gameMode.attack(player, living);
			player.swing(InteractionHand.MAIN_HAND);
		});
		macro.then(1, () -> select(player, original));
		cooldown = 12;
	}

	// ---------- Pearl Catch ----------
	// Joga a pérola, e logo em seguida joga uma Wind Charge mirando na pérola.
	private static void startPearlCatch(Minecraft mc, LocalPlayer player) {
		int pearl = findHotbar(player, s -> s.is(Items.ENDER_PEARL));
		int wind = findHotbar(player, s -> s.is(Items.WIND_CHARGE));
		if (pearl < 0 || wind < 0) {
			say(mc, "Pearl Catch: precisa de Ender Pearl e Wind Charge na hotbar.");
			return;
		}
		int original = player.getInventory().getSelectedSlot();
		final Entity[] thrown = new Entity[1];

		macro.then(0, () -> {
			select(player, pearl);
			mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
		});

		// espera a pérola aparecer no mundo (até ~6 ticks)
		macro.thenTry(1, 6, m -> {
			List<Entity> found = m.level.getEntities(player, player.getBoundingBox().inflate(8.0),
					e -> e.getType() == EntityType.ENDER_PEARL);
			Entity best = null;
			double bestDist = Double.MAX_VALUE;
			for (Entity e : found) {
				boolean mine = e instanceof Projectile p && p.getOwner() == player;
				double d = e.distanceToSqr(player);
				if ((mine || d < 36.0) && d < bestDist) {
					best = e;
					bestDist = d;
				}
			}
			thrown[0] = best;
			return best != null;
		});

		// joga a Wind Charge mirando na pérola
		macro.then(0, () -> {
			Entity target = thrown[0];
			select(player, wind);
			if (target != null && target.isAlive()) {
				float oldYaw = player.getYRot();
				float oldPitch = player.getXRot();
				Vec3 aim = target.position().add(target.getDeltaMovement().scale(2.0));
				Vec3 eye = player.getEyePosition();
				double dx = aim.x - eye.x;
				double dy = aim.y - eye.y;
				double dz = aim.z - eye.z;
				double flat = Math.sqrt(dx * dx + dz * dz);
				player.setYRot((float) (Math.toDegrees(Math.atan2(-dx, dz))));
				player.setXRot((float) (-Math.toDegrees(Math.atan2(dy, flat))));
				mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
				player.setYRot(oldYaw);
				player.setXRot(oldPitch);
			}
		});
		macro.then(1, () -> select(player, original));
	}
}
