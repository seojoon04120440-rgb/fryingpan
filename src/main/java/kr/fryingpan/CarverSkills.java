package kr.fryingpan;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** 예리한 결 썰기(예리함), 교차 카빙 연격, 연마 각성, 출혈 */
public final class CarverSkills {
	static final RegistryKey<DamageType> CARVING =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("carving"));

	private static final class State {
		PlayerEntity player;
		int edge;
		int edgeAt;
		int swingReadyAt;
		int firstAt = -1;
		int secondAt = -1;
		boolean flip;
		int honeEnd;
		int honeReadyAt;
		int crits;
		ItemStack swingStack;
		int sentEdge = -1;
		int sentCrits = -1;
	}

	private static final class Bleed {
		LivingEntity target;
		PlayerEntity owner;
		ItemStack stack;
		int stacks;
		int endAt;
		int nextAt;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final Map<UUID, Bleed> BLEEDS = new HashMap<>();

	private CarverSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(CarverSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			STATES.values().forEach(state -> {
				if (state.swingStack != null) {
					CarverItem.setLook(state.swingStack, CarverItem.EMPTY);
				}
			});
			STATES.clear();
			BLEEDS.clear();
		});
	}

	private static State state(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state == null || state.player != player) {
			state = new State();
			state.player = player;
			STATES.put(player.getUuid(), state);
		}
		return state;
	}

	static boolean usable(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && !Stuns.isStunned(player)
				&& player.getMainHandStack().isOf(FryingPanMod.CHEF_CARVER);
	}

	private static int now(PlayerEntity player) {
		return player.getServer() == null ? 0 : player.getServer().getTicks();
	}

	// ------------------------------------------------------------ 상태

	public static int edge(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player ? state.edge : 0;
	}

	public static int crits(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player ? state.crits : 0;
	}

	public static boolean honed(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player && state.honeEnd > now(player);
	}

	static void addEdge(PlayerEntity player, int amount) {
		State state = state(player);
		state.edge = MathHelper.clamp(state.edge + amount, 0, CarverConfig.MAX_EDGE);
		state.edgeAt = now(player) + CarverConfig.EDGE_HOLD;
		sync(state);
	}

	static void sync(State state) {
		if (state.edge != state.sentEdge || state.crits != state.sentCrits) {
			state.sentEdge = state.edge;
			state.sentCrits = state.crits;
			toSelf(state.player, new CarverStatePayload(state.edge, state.crits));
		}
	}

	static int lookOf(PlayerEntity player, ItemStack stack) {
		if (player.getServer() == null || player.getMainHandStack() != stack) {
			return CarverItem.EMPTY;
		}
		return honed(player) ? CarverItem.HONED : CarverItem.EMPTY;
	}

	static void refresh(PlayerEntity player) {
		ItemStack held = player.getMainHandStack();
		if (held.isOf(FryingPanMod.CHEF_CARVER)) {
			CarverItem.setLook(held, lookOf(player, held));
		}
	}

	// ------------------------------------------------------------ 출혈

	static void addBleed(ServerWorld world, PlayerEntity owner, ItemStack stack, LivingEntity target, int amount) {
		int now = world.getServer().getTicks();
		Bleed bleed = BLEEDS.get(target.getUuid());
		if (bleed == null || bleed.target != target) {
			bleed = new Bleed();
			bleed.target = target;
			bleed.nextAt = now + CarverConfig.BLEED_EVERY;
			BLEEDS.put(target.getUuid(), bleed);
		}
		bleed.owner = owner;
		bleed.stack = stack;
		bleed.stacks = Math.min(CarverConfig.MAX_BLEED, bleed.stacks + amount);
		bleed.endAt = now + CarverConfig.BLEED_TICKS;
	}

	public static int bleeds(LivingEntity target) {
		Bleed bleed = BLEEDS.get(target.getUuid());
		return bleed != null && bleed.target == target ? bleed.stacks : 0;
	}

	/** 출혈을 모두 거두고 겹침 수를 돌려준다. */
	static int takeBleed(LivingEntity target) {
		int stacks = bleeds(target);
		BLEEDS.remove(target.getUuid());
		return stacks;
	}

	public static String zones() {
		return BLEEDS.size() + " bleeds";
	}

	static void clearZones() {
		BLEEDS.clear();
	}

	static boolean cut(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target, float amount) {
		Strikes.weapon = stack;
		boolean damaged = ShearSkills.pierce(world, player, target, CARVING, amount);
		Strikes.weapon = null;
		return damaged;
	}

	// ------------------------------------------------------------ 좌클릭: 교차 카빙 연격

	static int interval(PlayerEntity player) {
		State state = state(player);
		return Math.max(CarverConfig.MIN_INTERVAL, CarverConfig.INTERVAL - state.edge - (honed(player) ? 1 : 0));
	}

	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| CarverFlurry.isActive(player)) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.swingReadyAt) {
			return;
		}
		state.swingReadyAt = now + interval(player) - 1; // 통신 지연을 조금 봐준다.
		state.firstAt = now + CarverConfig.FIRST_DELAY;
		state.secondAt = now + CarverConfig.SECOND_DELAY;
		state.swingStack = player.getMainHandStack();
		state.flip = !state.flip;
		send(player, state.flip ? CarverAnim.CROSS_B : CarverAnim.CROSS_A);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.8F, 1.4F);
	}

	static void cancel(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state != null && state.player == player) {
			state.firstAt = -1;
			state.secondAt = -1;
		}
	}

	private static void slash(ServerWorld world, State state, int index) {
		PlayerEntity player = state.player;
		ItemStack stack = state.swingStack;
		boolean honed = honed(player);
		double range = CarverConfig.RANGE + (honed ? CarverConfig.HONE_REACH : 0.0);
		boolean crit = state.crits > 0;
		boolean hit = false;
		for (LivingEntity target : ShearSkills.front(world, player, range, CarverConfig.ANGLE)) {
			float damage = CarverConfig.DAMAGE + CarverConfig.KEEN_GRAIN * KitchenEnchants.level(stack, KitchenEnchants.KEEN_GRAIN);
			if (honed) {
				damage *= CarverConfig.HONE_DAMAGE_MULT;
			}
			if (crit) {
				damage *= CarverConfig.CRIT_MULT;
			}
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, player, stack, target, damage)) {
				continue; // 방패에 막혔다.
			}
			hit = true;
			if (target.isAlive()) {
				float extra = state.edge * CarverConfig.EDGE_PIERCE + (honed ? CarverConfig.HONE_CUT : 0.0F);
				if (extra > 0.0F) {
					cut(world, player, stack, target, extra);
				}
				addBleed(world, player, stack, target, honed ? 2 : 1);
			}
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, crit ? 10 : 4, 0.25, 0.3, 0.25, 0.3);
			if (honed) {
				world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 3, 0.2, 0.3, 0.2, 0.2);
			}
		}
		cross(world, player, index == 0 ? state.flip : !state.flip, range, honed, index == 1, 0);
		if (hit) {
			addEdge(player, 1);
			if (crit) {
				state.crits--;
				sync(state);
			}
			Vec3d tip = player.getEyePos().add(player.getRotationVector().multiply(range - 0.8));
			ShearSkills.play(world, tip, SoundEvents.BLOCK_CHAIN_HIT, 0.9F, 1.6F + index * 0.15F);
			ShearSkills.play(world, tip, crit ? SoundEvents.ENTITY_PLAYER_ATTACK_CRIT : SoundEvents.ENTITY_PLAYER_ATTACK_STRONG,
					0.8F, 1.1F);
			HitFeel.shake(player, 0.45F);
		}
	}

	/** 눈앞을 가르는 거대한 칼날 환영. steel 이면 반대 손의 연마봉이 벤다. variant 0 은 대각선, 1~4 는 난도질의 각도 */
	static void cross(ServerWorld world, PlayerEntity player, boolean mirrored, double range, boolean honed, boolean steel,
			int variant) {
		double side = mirrored ? -1.0 : 1.0;
		double dist = range - 0.9;
		switch (variant) {
			case 1 -> CarverPhantoms.slash(world, player, steel, honed, dist, side * 1.4, -0.9, 2.8F, 5);
			case 2 -> CarverPhantoms.slash(world, player, steel, honed, dist, side * 1.7, -0.1, 2.8F, 5);
			case 3 -> CarverPhantoms.slash(world, player, steel, honed, dist, side * 1.4, 0.9, 2.8F, 5);
			case 4 -> CarverPhantoms.slash(world, player, steel, honed, dist, side * 0.1, -1.3, 2.8F, 5);
			default -> CarverPhantoms.slash(world, player, steel, honed, dist, side * 1.3, -0.95, 2.4F, 7);
		}
		Vec3d mid = player.getEyePos().add(player.getRotationVector().multiply(dist));
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, mid.x, mid.y - 0.2, mid.z, 1, 0.0, 0.0, 0.0, 0.0);
	}

	// ------------------------------------------------------------ 우클릭: 연마 각성

	static boolean hone(ServerWorld world, PlayerEntity player) {
		if (!usable(player) || CarverFlurry.isActive(player) || player.hasVehicle()) {
			return false;
		}
		State state = state(player);
		ItemStack stack = player.getMainHandStack();
		int now = world.getServer().getTicks();
		if (now < state.honeReadyAt) {
			player.sendMessage(Text.translatable("message.fryingpan.carver_hone_wait", (state.honeReadyAt - now + 19) / 20)
					.formatted(Formatting.RED), true);
			return false;
		}
		state.honeReadyAt = now + CarverConfig.HONE_COOLDOWN;
		int ticks = CarverConfig.HONE_TICKS + CarverConfig.FINE_HONE_TICKS * KitchenEnchants.level(stack, KitchenEnchants.FINE_HONE);
		state.honeEnd = now + ticks;
		state.crits = CarverConfig.HONE_CRITS;
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, ticks, CarverConfig.HONE_STRENGTH_AMP, false, false, true));
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, ticks, CarverConfig.HONE_HASTE_AMP, false, false, true));
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, ticks, CarverConfig.HONE_SPEED_AMP, false, false, true));
		sync(state);
		refresh(player);
		send(player, CarverAnim.HONE);
		Vec3d look = player.getRotationVector();
		Vec3d at = player.getEyePos().add(look.multiply(0.9)).add(0.0, -0.45, 0.0);
		CarverPhantoms.hone(world, player);
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 8, 0.3, 0.12, 0.3, 0.25);
		ShearSkills.play(world, at, SoundEvents.BLOCK_GRINDSTONE_USE, 1.0F, 1.5F);
		ShearSkills.play(world, at, SoundEvents.ITEM_TRIDENT_RETURN, 0.6F, 2.0F);
		later(world, 5, () -> ShearSkills.play(world, at, SoundEvents.BLOCK_GRINDSTONE_USE, 1.0F, 1.8F));
		later(world, 9, () -> {
			ShearSkills.play(world, at, SoundEvents.BLOCK_ANVIL_PLACE, 0.4F, 2.0F);
			world.spawnParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		});
		player.sendMessage(Text.translatable("message.fryingpan.carver_hone").formatted(Formatting.AQUA, Formatting.BOLD), true);
		return true;
	}

	private static void later(ServerWorld world, int ticks, Runnable action) {
		LegendFx.later(world, ticks, action);
	}

	// ------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		for (State state : List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
				STATES.remove(player.getUuid(), state);
				toSelf(player, new CarverStatePayload(0, 0));
				continue;
			}
			if (state.edge > 0 && now >= state.edgeAt) { // 이어 가지 못하면 예리함이 한 칸씩 무뎌진다.
				state.edgeAt = now + 20;
				state.edge--;
				sync(state);
			}
			if (state.honeEnd > 0 && now >= state.honeEnd) {
				state.honeEnd = 0;
				state.crits = 0;
				sync(state);
				refresh(player);
			}
			if (state.honeEnd > now && now % 6 == 0 && player.getMainHandStack().isOf(FryingPanMod.CHEF_CARVER)) {
				Vec3d at = player.getEyePos().add(player.getRotationVector().multiply(1.1)).add(0.0, -0.5, 0.0);
				world.spawnParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 1, 0.12, 0.12, 0.12, 0.0);
			}
			if (state.firstAt >= 0 && now >= state.firstAt) {
				state.firstAt = -1;
				if (usable(player) && player.getMainHandStack() == state.swingStack) {
					slash(world, state, 0);
				}
			}
			if (state.secondAt >= 0 && now >= state.secondAt) {
				state.secondAt = -1;
				if (usable(player) && player.getMainHandStack() == state.swingStack) {
					slash(world, state, 1);
				}
			}
		}
		for (Bleed bleed : List.copyOf(BLEEDS.values())) {
			LivingEntity target = bleed.target;
			if (target.isRemoved() || !target.isAlive() || now >= bleed.endAt
					|| !(target.getWorld() instanceof ServerWorld world)) {
				BLEEDS.remove(target.getUuid(), bleed);
				continue;
			}
			if (now >= bleed.nextAt) {
				bleed.nextAt = now + CarverConfig.BLEED_EVERY;
				float amount = bleed.stacks * (CarverConfig.BLEED_DAMAGE
						+ CarverConfig.BLEED_EDGE * KitchenEnchants.level(bleed.stack, KitchenEnchants.BLEEDING_EDGE));
				cut(world, bleed.owner, bleed.stack, target, amount);
				world.spawnParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getBodyY(0.6), target.getZ(), 1, 0.2, 0.2, 0.2, 0.0);
			}
		}
	}

	static void send(PlayerEntity player, int anim) {
		CustomPayload payload = new CarverAnimPayload(player.getId(), anim);
		for (ServerPlayerEntity other : PlayerLookup.tracking(player)) {
			if (other != player && ServerPlayNetworking.canSend(other, payload.getId())) {
				ServerPlayNetworking.send(other, payload);
			}
		}
		toSelf(player, payload);
	}

	static void toSelf(PlayerEntity player, CustomPayload payload) {
		if (player instanceof ServerPlayerEntity self && self.networkHandler != null
				&& ServerPlayNetworking.canSend(self, payload.getId())) {
			ServerPlayNetworking.send(self, payload);
		}
	}
}
