package com.forearm_saw_gauntlet.client;

import com.forearm_saw_gauntlet.ForearmSawGauntletMod;
import com.forearm_saw_gauntlet.GauntletConfig;
import com.forearm_saw_gauntlet.client.fx.CameraFx;
import com.forearm_saw_gauntlet.client.fx.GauntletFx;
import com.forearm_saw_gauntlet.client.fx.GauntletParticles;
import com.forearm_saw_gauntlet.client.fx.SawRibbon;
import com.forearm_saw_gauntlet.client.hud.GauntletHud;
import com.forearm_saw_gauntlet.client.render.GauntletItemRenderer;
import com.forearm_saw_gauntlet.client.render.WornGauntletsFeature;
import com.forearm_saw_gauntlet.combat.GauntletCombat;
import com.forearm_saw_gauntlet.item.ForearmSawGauntletItem;
import com.forearm_saw_gauntlet.item.GauntletPhase;
import com.forearm_saw_gauntlet.network.ModPackets;
import com.forearm_saw_gauntlet.network.ModPackets.Fx;
import com.forearm_saw_gauntlet.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.item.ModelPredicateProviderRegistry;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.math.Vec3d;

public class ForearmSawGauntletClient implements ClientModInitializer {
	/** 우클릭을 누르고 있는 동안 되풀이되지 않게 한다. */
	private static boolean useHeld;
	private static float nextSwing;
	private static boolean otherSide;

	@Override
	public void onInitializeClient() {
		// models/item 의 overrides 가 읽는 값: 0.0 = 수납, 1.0 = 전개
		ModelPredicateProviderRegistry.register(ModItems.GAUNTLET, ForearmSawGauntletMod.id("deployed"),
				(stack, world, entity, seed) -> ForearmSawGauntletItem.isDeployed(stack) ? 1f : 0f);
		BuiltinItemRendererRegistry.INSTANCE.register(ModItems.GAUNTLET, new GauntletItemRenderer());
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerEntityRenderer player) {
				helper.register(new WornGauntletsFeature(player));
			}
		});
		GauntletParticles.register();
		HudRenderCallback.EVENT.register(GauntletHud::render);
		WorldRenderEvents.START.register(context -> ClientGauntletState.beginFrame(MinecraftClient.getInstance().isPaused() ? 0f : context.tickDelta()));
		WorldRenderEvents.BEFORE_ENTITIES.register(SawRibbon::beginFrame);
		WorldRenderEvents.AFTER_ENTITIES.register(GauntletFx::render);

		ForearmSawGauntletItem.clientUse = () -> {
			if (!useHeld) {
				useHeld = true;
				onUse();
			}
		};
		ClientPreAttackCallback.EVENT.register((client, player, clicks) -> onAttack(player));
		ClientTickEvents.END_CLIENT_TICK.register(ForearmSawGauntletClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(ForearmSawGauntletClient::reset));
		registerPackets();
	}

	private static void registerPackets() {
		ClientPlayNetworking.registerGlobalReceiver(ModPackets.SYNC_STATE, (client, handler, buf, sender) -> {
			int id = buf.readVarInt();
			GauntletPhase phase = GauntletPhase.byId(buf.readByte());
			int hold = buf.readVarInt(), dashCooldown = buf.readVarInt(), cooldown = buf.readVarInt();
			client.execute(() -> {
				ClientGauntletState state = ClientGauntletState.byId(id);
				state.phase = phase;
				state.hold = hold;
				state.dashCooldown = dashCooldown;
				state.cooldown = cooldown;
			});
		});
		ClientPlayNetworking.registerGlobalReceiver(ModPackets.FX, (client, handler, buf, sender) -> {
			Fx fx = Fx.byId(buf.readByte());
			int owner = buf.readVarInt();
			Vec3d pos = new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());
			float yaw = buf.readFloat(), power = buf.readFloat();
			List<Vec3d> points = readPoints(buf, pos);
			client.execute(() -> GauntletFx.play(fx, owner, pos, yaw, power, points));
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

	/** 우클릭. 전개 중에 Shift 를 누르고 있으면 과부하, 아니면 전개/돌진. */
	private static void onUse() {
		ClientPlayerEntity player = MinecraftClient.getInstance().player;
		if (player == null || player.isSpectator()) {
			return;
		}
		ClientGauntletState state = ClientGauntletState.of(player);
		if (state.phase == GauntletPhase.OVERLOADING || state.cooldown > 0) {
			return;
		}
		if (state.phase == GauntletPhase.DEPLOYED && player.isSneaking()) {
			// 서버의 답을 기다리지 않고 내 화면에서 먼저 움직인다
			state.phase = GauntletPhase.OVERLOADING;
			ClientPlayNetworking.send(ModPackets.OVERLOAD, PacketByteBufs.empty());
			play(player, Fx.OVERLOAD_START);
			return;
		}
		if (state.dashCooldown > 0) {
			return;
		}
		if (state.phase == GauntletPhase.RETRACTED) {
			state.hold = GauntletConfig.HOLD_TICKS;
			otherSide = false;
		}
		state.phase = GauntletPhase.DEPLOYED;
		state.dashCooldown = GauntletConfig.DASH_COOLDOWN_TICKS;
		ClientPlayNetworking.send(ModPackets.DEPLOY_DASH, PacketByteBufs.empty());
		play(player, Fx.DASH);
		ClientDash.start(player);
		nextSwing = ClientGauntletState.now() + 5f;
	}

	/** 좌클릭. true 를 돌려주면 바닐라 공격과 블록 캐기가 취소된다. 누르고 있으면 좌우로 이어 벤다. */
	private static boolean onAttack(ClientPlayerEntity player) {
		if (player.isSpectator() || !ForearmSawGauntletItem.isHeld(player)) {
			return false;
		}
		ClientGauntletState state = ClientGauntletState.of(player);
		if (!state.phase.open()) {
			return false;
		}
		float now = ClientGauntletState.now();
		if (state.phase != GauntletPhase.DEPLOYED || now < nextSwing) {
			return true;
		}
		// 영상의 동작: 오른팔 바깥으로, 이어서 왼팔 바깥으로. 왼손에 물건이 있으면 오른팔이 되돌아 벤다
		int side = !otherSide ? GauntletCombat.RIGHT : player.getOffHandStack().isEmpty() ? GauntletCombat.LEFT : GauntletCombat.BACK;
		otherSide = !otherSide;
		nextSwing = now + GauntletConfig.SWING_INTERVAL;
		ClientDash.cancel();
		PacketByteBuf buf = PacketByteBufs.create();
		buf.writeByte(side);
		ClientPlayNetworking.send(ModPackets.SWING, buf);
		play(player, side == GauntletCombat.RIGHT ? Fx.SWING_RIGHT : side == GauntletCombat.LEFT ? Fx.SWING_LEFT : Fx.SWING_BACK);
		return true;
	}

	private static void tick(MinecraftClient client) {
		if (client.world == null || client.player == null || client.isPaused()) {
			return;
		}
		ClientGauntletState.tickAll(client.world);
		CameraFx.tick(client.player);
		GauntletFx.tick(client.world);
		GauntletHud.tick(client, client.player);
		if (ForearmSawGauntletItem.isHeld(client.player)) {
			ClientDash.tick(client.player);
		} else {
			ClientDash.cancel();
		}
		if (!client.options.useKey.isPressed()) {
			useHeld = false;
		}
	}

	private static void play(ClientPlayerEntity player, Fx fx) {
		GauntletFx.play(fx, player.getId(), player.getPos(), player.getYaw(), 0f, List.of());
	}

	private static void reset() {
		ClientGauntletState.clear();
		GauntletFx.clear();
		ClientDash.cancel();
		nextSwing = 0f;
		otherSide = false;
	}
}
