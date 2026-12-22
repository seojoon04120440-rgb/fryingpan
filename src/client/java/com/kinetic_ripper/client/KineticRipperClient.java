package com.kinetic_ripper.client;

import com.kinetic_ripper.RipperConfig;
import com.kinetic_ripper.client.fx.RipperFx;
import com.kinetic_ripper.client.fx.RipperParticles;
import com.kinetic_ripper.client.fx.SawLoopSound;
import com.kinetic_ripper.client.fx.ScreenShake;
import com.kinetic_ripper.client.hud.ClientRipperHud;
import com.kinetic_ripper.client.render.AfterimageFeature;
import com.kinetic_ripper.client.render.GrappleHookRenderer;
import com.kinetic_ripper.client.render.RipperGauntletRenderer;
import com.kinetic_ripper.entity.GrappleHookEntity;
import com.kinetic_ripper.item.KineticRipperItem;
import com.kinetic_ripper.network.ModPackets;
import com.kinetic_ripper.network.ModPackets.Fx;
import com.kinetic_ripper.registry.ModEntities;
import com.kinetic_ripper.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.InputUtil;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

public class KineticRipperClient implements ClientModInitializer {
	private static KeyBinding overdriveKey;
	private static boolean overdriveHeld;
	/** 우클릭을 누르고 있는 동안 훅이 켜졌다 꺼졌다 하지 않게 한다. */
	private static boolean useHeld;
	private static float nextAttack;
	private static float lastAttack = -1000f;
	private static int combo;

	@Override
	public void onInitializeClient() {
		overdriveKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.kinetic_ripper.overdrive", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.kinetic_ripper"));

		BuiltinItemRendererRegistry.INSTANCE.register(ModItems.KINETIC_RIPPER, new RipperGauntletRenderer());
		EntityRendererRegistry.register(ModEntities.GRAPPLE_HOOK, GrappleHookRenderer::new);
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerEntityRenderer player) {
				helper.register(new AfterimageFeature(player));
			}
		});
		RipperParticles.register();
		HudRenderCallback.EVENT.register(ClientRipperHud::render);
		WorldRenderEvents.BEFORE_ENTITIES.register(AfterimageFeature::captureView);
		WorldRenderEvents.AFTER_ENTITIES.register(RipperFx::render);

		KineticRipperItem.clientUse = () -> {
			if (!useHeld) {
				useHeld = true;
				ClientGrapple.toggle();
			}
		};
		ClientPreAttackCallback.EVENT.register((client, player, clicks) -> onAttack(player));
		ClientTickEvents.END_CLIENT_TICK.register(KineticRipperClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(KineticRipperClient::reset));
		registerPackets();
	}

	private static void registerPackets() {
		ClientPlayNetworking.registerGlobalReceiver(ModPackets.SYNC_STATE, (client, handler, buf, sender) -> {
			int id = buf.readVarInt();
			float rpm = buf.readFloat();
			int nextCombo = buf.readByte();
			boolean hookActive = buf.readBoolean();
			int hookId = buf.readInt();
			int overdrive = buf.readVarInt();
			client.execute(() -> {
				ClientRipperState state = ClientRipperState.byId(id);
				state.rpm = rpm;
				state.combo = nextCombo;
				state.hookActive = hookActive;
				state.hookId = hookId;
				state.overdrive = overdrive;
			});
		});
		ClientPlayNetworking.registerGlobalReceiver(ModPackets.FX, (client, handler, buf, sender) -> {
			Fx fx = Fx.byId(buf.readByte());
			int owner = buf.readVarInt();
			Vec3d pos = new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());
			float yaw = buf.readFloat();
			float power = buf.readFloat();
			List<Vec3d> points = readPoints(buf, pos);
			client.execute(() -> RipperFx.play(fx, owner, pos, yaw, power, points));
		});
	}

	private static List<Vec3d> readPoints(PacketByteBuf buf, Vec3d origin) {
		int count = buf.readByte();
		List<Vec3d> points = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			points.add(origin.add(buf.readFloat(), buf.readFloat(), buf.readFloat()));
		}
		return points;
	}

	/** 좌클릭. true 를 돌려주면 바닐라 공격과 블록 캐기가 취소된다. 누르고 있으면 콤보가 이어진다. */
	private static boolean onAttack(ClientPlayerEntity player) {
		if (player.isSpectator() || !KineticRipperItem.isHeld(player)) {
			return false;
		}
		ClientRipperState state = ClientRipperState.of(player);
		float now = ClientRipperState.now();
		if (state.overdrive > 0) {
			return true;
		}
		GrappleHookEntity hook = ClientGrapple.current(player);
		if (hook != null && hook.isLatched()) {
			ClientGrapple.dive(player, hook);
			send(ModPackets.COMBO_ATTACK);
			play(player, Fx.DIVE_START, 1f);
			nextAttack = now + RipperConfig.COMBO_TICKS[0];
			return true;
		}
		if (now < nextAttack) {
			return true;
		}
		if (now - lastAttack > RipperConfig.COMBO_RESET_TICKS) {
			combo = 0;
		}
		send(ModPackets.COMBO_ATTACK);
		play(player, combo == 0 ? Fx.SLASH_RIGHT : combo == 1 ? Fx.SLASH_LEFT : Fx.FINISHER, state.rpm);
		nextAttack = now + RipperConfig.comboTicks(combo, state.rpm);
		lastAttack = now;
		combo = (combo + 1) % 3;
		return true;
	}

	private static void tick(MinecraftClient client) {
		if (client.world == null || client.player == null || client.isPaused()) {
			return;
		}
		ClientPlayerEntity player = client.player;
		ClientRipperState.tickAll(client.world);
		ScreenShake.tick();
		RipperFx.tick(client.world);
		SawLoopSound.tickAll(client, client.world);
		if (!client.options.useKey.isPressed()) {
			useHeld = false;
		}
		ClientRipperHud.tick(client, player);
		boolean held = KineticRipperItem.isHeld(player);
		boolean pressed = overdrivePressed(client);
		if (ClientRipperState.now() - lastAttack > RipperConfig.COMBO_RESET_TICKS) {
			ClientRipperState.of(player).combo = 0;
		}
		if (held) {
			ClientGrapple.tick(player);
			ClientRipperState state = ClientRipperState.of(player);
			if (pressed && !overdriveHeld && !player.isSpectator()) {
				if (state.overdrive <= 0 && state.rpm >= RipperConfig.OVERDRIVE_MIN_RPM) {
					send(ModPackets.OVERDRIVE);
					combo = 0;
				} else if (state.overdrive <= 0) {
					ClientRipperHud.denied();
				}
			}
		}
		overdriveHeld = pressed;
	}

	/**
	 * 마인크래프트는 키 하나에 기능 하나만 연결하므로, 다른 모드가 R 을 쓰면 wasPressed 가 불리지 않는다.
	 * 그래서 설정된 키가 실제로 눌렸는지를 직접 본다. 건틀릿을 들었을 때만 쓰인다.
	 */
	private static boolean overdrivePressed(MinecraftClient client) {
		if (client.currentScreen != null) {
			return false;
		}
		InputUtil.Key key = KeyBindingHelper.getBoundKeyOf(overdriveKey);
		if (key.getCategory() == InputUtil.Type.KEYSYM && key.getCode() != InputUtil.UNKNOWN_KEY.getCode()) {
			return InputUtil.isKeyPressed(client.getWindow().getHandle(), key.getCode());
		}
		return overdriveKey.isPressed();
	}

	private static void play(ClientPlayerEntity player, Fx fx, float power) {
		RipperFx.play(fx, player.getId(), player.getPos(), player.getYaw(), power, List.of());
	}

	private static void send(Identifier id) {
		ClientPlayNetworking.send(id, PacketByteBufs.empty());
	}

	private static void reset() {
		ClientRipperState.clear();
		RipperFx.clear();
		AfterimageFeature.clear();
		SawLoopSound.clear();
		ClientGrapple.reset();
		combo = 0;
		nextAttack = 0;
		lastAttack = -1000f;
	}
}
