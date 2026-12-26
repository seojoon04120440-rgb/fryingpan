package kr.hwando.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import kr.hwando.HwandoBridge;
import kr.hwando.item.HwandoItem;
import kr.hwando.net.HwandoNetworking;
import kr.hwando.registry.ModSounds;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

/** 스태미나와 납도/발도의 기준은 모두 서버에 있다. 클라이언트는 받은 값을 보여 주기만 한다. */
public final class HwandoManager {
	private static final Map<UUID, HwandoState> STATES = new HashMap<>();

	private HwandoManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(HwandoManager::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> STATES.clear());
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			STATES.put(handler.player.getUuid(), new HwandoState());
			HwandoNetworking.sendState(handler.player, handler.player, get(handler.player));
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> STATES.remove(handler.player.getUuid()));
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			if (!alive) {
				STATES.put(newPlayer.getUuid(), new HwandoState());
			}
			HwandoNetworking.sendState(newPlayer, newPlayer, get(newPlayer));
		});
		EntityTrackingEvents.START_TRACKING.register((entity, watcher) -> {
			if (entity instanceof ServerPlayerEntity player) {
				HwandoNetworking.sendState(watcher, player, get(player));
			}
		});
		// 맞으면 전투가 이어지는 것으로 본다.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (entity instanceof ServerPlayerEntity player) {
				get(player).touch();
			}
			return true;
		});
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (hand != Hand.MAIN_HAND || player.isSpectator() || !HwandoItem.isHwando(player.getMainHandStack())) {
				return ActionResult.PASS;
			}
			if (player instanceof ServerPlayerEntity serverPlayer) {
				return attack(serverPlayer) ? ActionResult.PASS : ActionResult.FAIL;
			}
			return HwandoBridge.isExhausted(player) ? ActionResult.FAIL : ActionResult.PASS;
		});
	}

	public static HwandoState get(PlayerEntity player) {
		return STATES.computeIfAbsent(player.getUuid(), id -> new HwandoState());
	}

	// ------------------------------------------------------------------ 행동

	/** 공격 한 번을 받아들인다. 탈진했거나 너무 빠르면 false. */
	public static boolean attack(ServerPlayerEntity player) {
		HwandoState state = get(player);
		long now = player.getServer().getTicks();
		if (state.exhausted() || !state.attackReady(now)) {
			return false;
		}
		draw(player);
		state.setLastAttack(now);
		playToOthers(player, ModSounds.SLASH, 0.8F, 0.95F + player.getRandom().nextFloat() * 0.12F);
		if (state.spend(HwandoConfig.ATTACK_COST)) {
			sync(player, state);
		}
		return true;
	}

	/** 칼을 뽑는다. 이미 뽑았으면 전투 시간만 다시 잰다. */
	public static void draw(ServerPlayerEntity player) {
		HwandoState state = get(player);
		state.touch();
		if (state.sheathed()) {
			state.setSheathed(false);
			// 본인 소리는 클라이언트가 누르는 순간 바로 낸다.
			playToOthers(player, ModSounds.DRAW, 0.9F, 1.0F);
			sync(player, state);
		}
	}

	/** 방어 자세로 공격을 막아 냈다. */
	public static void onBlocked(ServerPlayerEntity player, float damage) {
		HwandoState state = get(player);
		state.touch();
		boolean broken = state.spend(HwandoConfig.BLOCK_COST + damage * HwandoConfig.BLOCK_COST_PER_DAMAGE);
		Vec3d front = player.getEyePos().add(player.getRotationVector().multiply(0.8)).add(0.0, -0.25, 0.0);
		player.getServerWorld().spawnParticles(ParticleTypes.ELECTRIC_SPARK, front.x, front.y, front.z, broken ? 14 : 6, 0.18, 0.18, 0.18, 0.35);
		if (broken) {
			breakGuard(player, state);
		} else {
			player.getWorld().playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.GUARD, SoundCategory.PLAYERS, 0.9F,
					0.94F + player.getRandom().nextFloat() * 0.12F);
			HwandoNetworking.sendEffect(player, HwandoNetworking.EFFECT_GUARD_HIT);
		}
	}

	private static void breakGuard(ServerPlayerEntity player, HwandoState state) {
		player.clearActiveItem();
		player.getWorld().playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.GUARD_BREAK, SoundCategory.PLAYERS, 1.0F, 1.0F);
		HwandoNetworking.sendEffect(player, HwandoNetworking.EFFECT_GUARD_BREAK);
		sync(player, state);
	}

	public static boolean isGuarding(PlayerEntity player) {
		return player.isUsingItem() && player.getActiveHand() == Hand.MAIN_HAND && HwandoItem.isHwando(player.getActiveItem());
	}

	// ------------------------------------------------------------------ 매 틱

	private static void tick(MinecraftServer server) {
		boolean even = server.getTicks() % 2 == 0;
		for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
			if (player.isAlive()) {
				tickPlayer(player, get(player), even);
			}
		}
	}

	private static void tickPlayer(ServerPlayerEntity player, HwandoState state, boolean even) {
		boolean holding = HwandoItem.isHwando(player.getMainHandStack());
		boolean guarding = holding && isGuarding(player);
		if (guarding) {
			draw(player);
			if (state.spend(HwandoConfig.GUARD_COST_PER_TICK)) {
				breakGuard(player, state);
				guarding = false;
			}
		}
		state.tick(guarding);

		if (!state.sheathed()) {
			if (!holding) {
				// 다른 것으로 바꿔 들면 칼은 이미 칼집에 있는 것으로 친다.
				state.setSheathed(true);
			} else if (state.idleTicks() >= HwandoConfig.SHEATHE_AFTER) {
				state.setSheathed(true);
				playToOthers(player, ModSounds.SHEATHE, 0.8F, 1.0F);
			}
		}
		if (state.selfChanged(even)) {
			sync(player, state);
		}
	}

	private static void sync(ServerPlayerEntity player, HwandoState state) {
		HwandoNetworking.sendState(player, player, state);
		if (state.sheathedChanged()) {
			HwandoNetworking.sendStateToTrackers(player, state);
		}
		state.markSent();
	}

	private static void playToOthers(ServerPlayerEntity player, SoundEvent sound, float volume, float pitch) {
		player.getWorld().playSound(player, player.getX(), player.getY() + 1.0, player.getZ(), sound, SoundCategory.PLAYERS, volume, pitch);
	}
}
