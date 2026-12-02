package kr.fryingpan;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** 그릴 열기, 스퀘어 스러스트(직선 관통), 시어링 런지(돌진 관통, 방어구 약화) */
public final class SkewerSkills {
	static final RegistryKey<DamageType> SEARING =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("searing"));
	private static final Identifier SEAR_ID = FryingPanMod.id("searing_armor");

	private static final class State {
		PlayerEntity player;
		int heat;
		int heatAt;
		int swingReadyAt;
		int hitAt = -1;
		boolean flip;
		ItemStack swingStack;
		int lungeReadyAt;
		int lungeEnd;
		Vec3d lungeDir = Vec3d.ZERO;
		final Set<UUID> lungeHit = new HashSet<>();
		int sentHeat = -1;
	}

	/** 녹은 방어구: 일정 시간 방어력이 깎인다. */
	private static final class Weak {
		LivingEntity target;
		int endAt;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final Map<UUID, Weak> WEAK = new HashMap<>();
	private static final Map<UUID, Integer> STAGGERED = new HashMap<>();

	private SkewerSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(SkewerSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			STATES.values().forEach(state -> {
				if (state.swingStack != null) {
					SkewerItem.setLook(state.swingStack, SkewerItem.EMPTY);
				}
			});
			STATES.clear();
			WEAK.values().forEach(weak -> unweaken(weak.target));
			WEAK.clear();
			STAGGERED.clear();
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
				&& player.getMainHandStack().isOf(FryingPanMod.ROTISSERIE_SKEWER);
	}

	// ------------------------------------------------------------ 그릴 열기

	public static int heat(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player ? state.heat : 0;
	}

	static void addHeat(PlayerEntity player, int amount) {
		State state = state(player);
		state.heat = MathHelper.clamp(state.heat + amount, 0, SkewerConfig.MAX_HEAT);
		state.heatAt = now(player) + SkewerConfig.HEAT_HOLD;
		sync(state);
		refresh(player);
	}

	static void spendAll(PlayerEntity player) {
		State state = state(player);
		state.heat = 0;
		sync(state);
		refresh(player);
	}

	private static int now(PlayerEntity player) {
		return player.getServer() == null ? 0 : player.getServer().getTicks();
	}

	static void sync(State state) {
		if (state.heat != state.sentHeat) {
			state.sentHeat = state.heat;
			toSelf(state.player, new SkewerStatePayload(state.heat, SkewerConfig.MAX_HEAT));
		}
	}

	static int lookOf(PlayerEntity player, ItemStack stack) {
		if (player.getServer() == null || player.getMainHandStack() != stack) {
			return SkewerItem.EMPTY;
		}
		return heat(player) >= SkewerConfig.IGNITE_HEAT ? SkewerItem.HOT : SkewerItem.EMPTY;
	}

	static void refresh(PlayerEntity player) {
		ItemStack held = player.getMainHandStack();
		if (held.isOf(FryingPanMod.ROTISSERIE_SKEWER)) {
			SkewerItem.setLook(held, lookOf(player, held));
		}
	}

	// ------------------------------------------------------------ 공통

	static double reach(ItemStack stack) {
		return SkewerConfig.REACH + SkewerConfig.LONG_SPIT * KitchenEnchants.level(stack, KitchenEnchants.LONG_SPIT);
	}

	/** 시선 방향의 좁고 긴 직선에 걸린 대상 (벽 뒤는 제외) */
	static List<LivingEntity> line(ServerWorld world, PlayerEntity player, double reach, double width) {
		Vec3d eye = player.getEyePos();
		Vec3d end = eye.add(player.getRotationVector().multiply(reach));
		Box area = new Box(eye, end).expand(width + 1.0);
		return Targets.find(world, player, area, true).stream()
				.filter(target -> ShearSkills.mayHit(player, target)
						&& target.getBoundingBox().expand(width).raycast(eye, end).isPresent()).toList();
	}

	/** 방어구를 무시하는 불꽃·찌름 피해 */
	static boolean sear(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target, float amount) {
		Strikes.weapon = stack;
		boolean damaged = ShearSkills.pierce(world, player, target, SEARING, amount);
		Strikes.weapon = null;
		return damaged;
	}

	static float fire(ItemStack stack, int heat) {
		return heat * (SkewerConfig.HEAT_FIRE + SkewerConfig.GRILL_MASTER * KitchenEnchants.level(stack, KitchenEnchants.GRILL_MASTER));
	}

	static void stagger(ServerWorld world, LivingEntity target, int ticks) {
		int now = world.getServer().getTicks();
		Integer ready = STAGGERED.get(target.getUuid());
		if (ready == null || now >= ready) {
			STAGGERED.put(target.getUuid(), now + 30);
			Stuns.stunOnLanding(world, target, 1, ticks);
		}
	}

	static void weaken(ServerWorld world, LivingEntity target) {
		EntityAttributeInstance armor = target.getAttributeInstance(EntityAttributes.ARMOR);
		if (armor == null) {
			return;
		}
		armor.removeModifier(SEAR_ID);
		armor.addTemporaryModifier(new EntityAttributeModifier(SEAR_ID, -SkewerConfig.ARMOR_CUT,
				EntityAttributeModifier.Operation.ADD_VALUE));
		Weak weak = new Weak();
		weak.target = target;
		weak.endAt = world.getServer().getTicks() + SkewerConfig.ARMOR_CUT_TICKS;
		WEAK.put(target.getUuid(), weak);
	}

	private static void unweaken(LivingEntity target) {
		EntityAttributeInstance armor = target.getAttributeInstance(EntityAttributes.ARMOR);
		if (armor != null) {
			armor.removeModifier(SEAR_ID);
		}
	}

	public static boolean weakened(LivingEntity target) {
		Weak weak = WEAK.get(target.getUuid());
		return weak != null && weak.target == target;
	}

	public static String zones() {
		return WEAK.size() + " weak";
	}

	static void clearZones() {
		WEAK.values().forEach(weak -> unweaken(weak.target));
		WEAK.clear();
	}

	/** 직선으로 찌른다. 맞힌 수를 돌려준다. */
	static int thrust(ServerWorld world, PlayerEntity player, ItemStack stack, double reach, float base, float pierce, int heat) {
		int hits = 0;
		for (LivingEntity target : line(world, player, reach, SkewerConfig.WIDTH)) {
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, player, stack, target, base)) {
				continue; // 방패에 막혔다.
			}
			hits++;
			if (target.isAlive()) {
				float extra = pierce + fire(stack, heat);
				if (extra > 0.0F) {
					sear(world, player, stack, target, extra);
				}
				if (heat >= SkewerConfig.IGNITE_HEAT) {
					target.setOnFireFor(3);
				}
			}
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 4, 0.2, 0.3, 0.2, 0.25);
			if (heat > 0) {
				world.spawnParticles(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, 3, 0.2, 0.3, 0.2, 0.03);
			}
		}
		return hits;
	}

	static void streak(ServerWorld world, PlayerEntity player, double reach, boolean hot) {
		Vec3d eye = player.getEyePos().add(0.0, -0.3, 0.0);
		Vec3d look = player.getRotationVector();
		for (int i = 1; i <= 6; i++) {
			Vec3d at = eye.add(look.multiply(reach * i / 6.0));
			world.spawnParticles(hot ? ParticleTypes.FLAME : ParticleTypes.CRIT, at.x, at.y, at.z, 1, 0.03, 0.03, 0.03, 0.0);
		}
		Vec3d tip = eye.add(look.multiply(reach));
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, tip.x, tip.y, tip.z, 1, 0.0, 0.0, 0.0, 0.0);
	}

	// ------------------------------------------------------------ 좌클릭: 스퀘어 스러스트

	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| SkewerInferno.isActive(player)) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.swingReadyAt) {
			return;
		}
		state.swingReadyAt = now + SkewerConfig.INTERVAL - 1; // 통신 지연을 조금 봐준다.
		state.hitAt = now + SkewerConfig.HIT_DELAY;
		state.swingStack = player.getMainHandStack();
		state.flip = !state.flip;
		send(player, state.flip ? SkewerAnim.THRUST_B : SkewerAnim.THRUST_A);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.7F, 0.8F);
	}

	static void cancel(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state != null && state.player == player) {
			state.hitAt = -1;
			state.lungeEnd = 0;
		}
	}

	private static void swing(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.swingStack;
		int heat = state.heat;
		double reach = reach(stack);
		int hits = thrust(world, player, stack, reach, SkewerConfig.DAMAGE, SkewerConfig.PIERCE, heat);
		streak(world, player, reach, heat >= SkewerConfig.IGNITE_HEAT);
		if (hits > 0) {
			for (LivingEntity target : line(world, player, reach, SkewerConfig.WIDTH)) {
				if (target.isAlive()) {
					stagger(world, target, SkewerConfig.STAGGER);
				}
			}
			addHeat(player, 1); // 찌를 때마다 그릴 열기가 오른다.
			Vec3d tip = player.getEyePos().add(player.getRotationVector().multiply(reach - 0.8));
			ShearSkills.play(world, tip, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 0.9F, 0.7F);
			ShearSkills.play(world, tip, SoundEvents.ITEM_TRIDENT_HIT, 0.7F, 1.3F);
			ShearSkills.play(world, tip, SoundEvents.BLOCK_FIRE_AMBIENT, 0.6F, 1.2F);
			HitFeel.shake(player, 0.6F);
		}
	}

	// ------------------------------------------------------------ 우클릭: 시어링 런지

	static boolean lunge(ServerWorld world, PlayerEntity player) {
		if (!usable(player) || SkewerInferno.isActive(player) || player.hasVehicle()) {
			return false;
		}
		State state = state(player);
		ItemStack stack = player.getMainHandStack();
		int now = world.getServer().getTicks();
		if (now < state.lungeReadyAt) {
			player.sendMessage(Text.translatable("message.fryingpan.skewer_lunge_wait", (state.lungeReadyAt - now + 19) / 20)
					.formatted(Formatting.RED), true);
			return false;
		}
		state.lungeReadyAt = now + SkewerConfig.LUNGE_COOLDOWN
				- SkewerConfig.SEAR_COOLDOWN_CUT * KitchenEnchants.level(stack, KitchenEnchants.SEAR_MASTER);
		state.lungeEnd = now + SkewerConfig.LUNGE_TICKS;
		state.lungeHit.clear();
		Vec3d look = player.getRotationVector();
		state.lungeDir = new Vec3d(look.x, 0.0, look.z).normalize();
		state.swingStack = stack;
		send(player, SkewerAnim.LUNGE);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_RIPTIDE_1, 0.8F, 1.5F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_BLAZE_SHOOT, 0.6F, 1.2F);
		return true;
	}

	private static void lungeTick(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.swingStack;
		Vec3d v = player.getVelocity();
		player.setVelocity(state.lungeDir.x * SkewerConfig.LUNGE_SPEED, v.y, state.lungeDir.z * SkewerConfig.LUNGE_SPEED);
		player.velocityModified = true;
		Vec3d pos = player.getPos().add(0.0, 0.9, 0.0);
		world.spawnParticles(ParticleTypes.FLAME, pos.x, pos.y, pos.z, 3, 0.2, 0.3, 0.2, 0.02);
		world.spawnParticles(ParticleTypes.CLOUD, pos.x, pos.y, pos.z, 1, 0.2, 0.3, 0.2, 0.02);
		float damage = SkewerConfig.LUNGE_DAMAGE + SkewerConfig.SEAR_MASTER * KitchenEnchants.level(stack, KitchenEnchants.SEAR_MASTER);
		for (LivingEntity target : line(world, player, SkewerConfig.LUNGE_REACH, SkewerConfig.LUNGE_WIDTH)) {
			if (!state.lungeHit.add(target.getUuid())) {
				continue; // 한 번씩만
			}
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, player, stack, target, damage)) {
				continue;
			}
			addHeat(player, SkewerConfig.LUNGE_HEAT);
			if (target.isAlive()) {
				Strikes.knockback(world, player, stack, target, SkewerConfig.LUNGE_KNOCK, state.lungeDir.x, state.lungeDir.z);
				target.setOnFireFor(SkewerConfig.BURN_SECONDS);
				weaken(world, target);
			}
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 8, 0.3, 0.4, 0.3, 0.06);
			world.spawnParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 2, 0.3, 0.3, 0.3, 0.0);
			ShearSkills.play(world, at, SoundEvents.ITEM_TRIDENT_HIT, 0.9F, 0.9F);
			ShearSkills.play(world, at, SoundEvents.ENTITY_GENERIC_BURN, 0.6F, 1.0F);
			HitFeel.shake(player, 0.6F);
		}
	}

	// ------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		STAGGERED.values().removeIf(ready -> now >= ready);
		for (State state : List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
				STATES.remove(player.getUuid(), state);
				toSelf(player, new SkewerStatePayload(0, SkewerConfig.MAX_HEAT));
				continue;
			}
			if (state.heat > 0 && now >= state.heatAt) { // 이어 가지 못하면 열기가 식는다.
				state.heatAt = now + 20;
				state.heat--;
				sync(state);
				refresh(player);
			}
			if (state.hitAt >= 0 && now >= state.hitAt) {
				state.hitAt = -1;
				if (usable(player) && player.getMainHandStack() == state.swingStack) {
					swing(world, state);
				}
			}
			if (state.lungeEnd > now) {
				if (usable(player) && player.getMainHandStack() == state.swingStack) {
					lungeTick(world, state);
				} else {
					state.lungeEnd = 0;
				}
			}
		}
		for (Weak weak : List.copyOf(WEAK.values())) {
			LivingEntity target = weak.target;
			if (target.isRemoved() || !target.isAlive() || now >= weak.endAt) {
				unweaken(target);
				WEAK.remove(target.getUuid(), weak);
			}
		}
	}

	static void send(PlayerEntity player, int anim) {
		CustomPayload payload = new SkewerAnimPayload(player.getId(), anim);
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
