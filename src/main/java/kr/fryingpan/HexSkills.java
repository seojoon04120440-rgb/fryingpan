package kr.fryingpan;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.Angerable;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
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
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * 심연의 저주인형. 조준한 적 1체를 결속하고, 그 둘레의 적 무리(최대 8체)에게 저주를 번지게 한다.
 * 좌클릭 헥스 링크 스트라이크, 우클릭 커스 레조넌스, 압정 스킬 4종과 조율.
 */
public final class HexSkills {
	public static final int EYE = 0;
	public static final int HEART = 1;
	public static final int LEGS = 2;
	public static final int THROAT = 3;
	public static final int TUNE = 4;
	public static final int FINISH = 5;
	public static final int SKILLS = 6;
	public static final String[] NAMES = { "eye", "heart", "legs", "throat", "tune", "finish" };
	/** 재사용 시간 배열에서 레조넌스의 자리 */
	private static final int RESONANCE = 5;

	static final RegistryKey<DamageType> STRIKE =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("hex_strike"));
	static final RegistryKey<DamageType> CURSE =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("hex_curse"));

	/** 결속: 인형과 이어진 적 1체 */
	static final class Bond {
		LivingEntity target;
		int stacks;
		final int[] pinUntil = new int[4];
		int expiresAt;

		int mask(int now) {
			int mask = 0;
			for (int i = 0; i < 4; i++) {
				if (now < pinUntil[i]) {
					mask |= 1 << i;
				}
			}
			return mask;
		}

		int pins(int now) {
			return Integer.bitCount(mask(now));
		}

		void clearPins() {
			for (int i = 0; i < 4; i++) {
				pinUntil[i] = 0;
			}
		}

		void add(int amount) {
			stacks = Math.min(HexDollConfig.MAX_STACKS, stacks + amount);
		}
	}

	private static final class State {
		PlayerEntity player;
		Bond bond;
		LivingEntity gazing;
		int gazeSince;
		int swingReadyAt;
		int hitAt = -1;
		ItemStack swingStack;
		int resonateAt = -1;
		ItemStack resonateStack;
		int glowUntil;
		int pinAt = -1;
		int pinSkill;
		ItemStack pinStack;
		int busyUntil;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	/** 압정 5종(0~4)과 레조넌스(5)를 다시 쓸 수 있는 서버 틱. 죽어도 남는다. */
	private static final Map<UUID, int[]> READY = new HashMap<>();

	private HexSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(HexSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			STATES.clear();
			READY.clear();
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

	private static int[] ready(PlayerEntity player) {
		return READY.computeIfAbsent(player.getUuid(), uuid -> new int[6]);
	}

	static boolean usable(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && !Stuns.isStunned(player)
				&& player.getMainHandStack().isOf(FryingPanMod.HEX_DOLL);
	}

	private static boolean free(PlayerEntity player) {
		return usable(player) && !TongsSkills.isHeld(player) && !HexFinisher.isActive(player);
	}

	/** 지금 인형과 이어진 적 (없으면 null) */
	public static LivingEntity bound(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player && state.bond != null ? state.bond.target : null;
	}

	public static int stacks(PlayerEntity player) {
		Bond bond = bond(player);
		return bond == null ? 0 : bond.stacks;
	}

	public static int pins(PlayerEntity player) {
		Bond bond = bond(player);
		return bond == null || player.getServer() == null ? 0 : bond.mask(player.getServer().getTicks());
	}

	/** 압정·조율(0~4)의 남은 재사용 틱 */
	public static int cooldown(PlayerEntity player, int skill) {
		if (skill == FINISH) {
			return SkillCooldowns.remaining(player, FryingPanMod.HEX_DOLL);
		}
		return player.getServer() == null ? 0 : Math.max(0, ready(player)[skill] - player.getServer().getTicks());
	}

	static Bond bond(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player ? state.bond : null;
	}

	/** 인형의 모양: 꽂힌 압정과 기운 */
	static void look(PlayerEntity player, ItemStack stack) {
		if (player.getServer() == null) {
			return;
		}
		int pins = 0;
		int mood = HexDollItem.CALM;
		if (player.getMainHandStack() == stack) {
			pins = pins(player);
			State state = STATES.get(player.getUuid());
			if (HexFinisher.isActive(player)) {
				mood = HexDollItem.UNLEASHED;
			} else if (state != null && state.player == player && player.getServer().getTicks() < state.glowUntil) {
				mood = HexDollItem.RESONATING;
			}
		}
		HexDollItem.setLook(stack, pins, mood);
	}

	// ------------------------------------------------------------ 결속과 전이

	/** 크로스헤어에 걸린 가장 가까운 적 */
	public static LivingEntity gaze(ServerWorld world, PlayerEntity player, double range) {
		Vec3d eye = player.getEyePos();
		Vec3d end = eye.add(player.getRotationVector().multiply(range));
		LivingEntity best = null;
		double bestDistance = Double.MAX_VALUE;
		// 벽 가림 검사(canSee)는 비싸므로, 조준선에 걸리고 지금까지보다 가까운 대상만 검사한다.
		for (LivingEntity target : Targets.find(world, player,
				player.getBoundingBox().stretch(end.subtract(eye)).expand(1.0), false)) {
			Box box = target.getBoundingBox().expand(0.35);
			double distance = box.contains(eye) ? 0.0
					: box.raycast(eye, end).map(eye::squaredDistanceTo).orElse(Double.MAX_VALUE);
			if (distance < bestDistance && ShearSkills.mayHit(player, target) && player.canSee(target)) {
				best = target;
				bestDistance = distance;
			}
		}
		return best;
	}

	private static boolean holds(PlayerEntity player, Bond bond, int now) {
		LivingEntity target = bond.target;
		return !target.isRemoved() && target.isAlive() && target.getWorld() == player.getWorld()
				&& now < bond.expiresAt && player.distanceTo(target) <= HexDollConfig.KEEP_RANGE
				&& ShearSkills.mayHit(player, target);
	}

	private static Bond bind(ServerWorld world, State state, LivingEntity target) {
		PlayerEntity player = state.player;
		Bond bond = state.bond;
		if (bond == null || bond.target != target) {
			if (bond != null) {
				HexCurse.clearPins(bond.target); // 눈길을 돌려 옮기면 쌓은 저주는 흩어진다.
			}
			bond = new Bond();
			bond.target = target;
			state.bond = bond;
			announce(world, player, target);
		}
		state.gazing = null;
		bond.expiresAt = world.getServer().getTicks() + HexDollConfig.IDLE_TICKS;
		return bond;
	}

	private static void announce(ServerWorld world, PlayerEntity player, LivingEntity target) {
		player.sendMessage(Text.translatable("message.fryingpan.hex_bound", target.getName())
				.formatted(Formatting.DARK_PURPLE), true);
		chain(world, hand(player), target.getBoundingBox().getCenter(), HexCurse.PURPLE);
		ShearSkills.play(world, target.getPos(), SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.7F, 0.5F);
	}

	/** 지금 결속을 쓰고, 없으면 조준한 적을 묶는다. 대상이 없으면 알려 주고 null */
	static Bond require(ServerWorld world, PlayerEntity player) {
		State state = state(player);
		int now = world.getServer().getTicks();
		if (state.bond != null && holds(player, state.bond, now)) {
			state.bond.expiresAt = now + HexDollConfig.IDLE_TICKS;
			return state.bond;
		}
		state.bond = null;
		LivingEntity target = gaze(world, player, HexDollConfig.BIND_RANGE);
		if (target == null) {
			player.sendMessage(Text.translatable("message.fryingpan.hex_no_target").formatted(Formatting.GRAY), true);
			return null;
		}
		return bind(world, state, target);
	}

	/** 결속 대상 둘레에서 저주가 번지는 적들 (가까운 순) */
	public static List<LivingEntity> linked(ServerWorld world, PlayerEntity player, LivingEntity bound) {
		return Targets.find(world, player, bound.getBoundingBox().expand(HexDollConfig.LINK_RANGE), false).stream()
				.filter(target -> target != bound && ShearSkills.mayHit(player, target)
						&& target.distanceTo(bound) <= HexDollConfig.LINK_RANGE && foe(player, target))
				.sorted(Comparator.comparingDouble((LivingEntity target) -> target.squaredDistanceTo(bound)))
				.limit(HexDollConfig.LINKS).toList();
	}

	/** 저주가 번지는 상대: 적대적인 몹과 나를 노리는 몹. 가축·주민·다른 플레이어·얌전한 중립 몹은 휘말리지 않는다. */
	static boolean foe(PlayerEntity player, LivingEntity other) {
		return other instanceof MobEntity mob && mob.getTarget() == player
				|| other instanceof Monster && !(other instanceof Angerable);
	}

	private static float ratio(ItemStack stack) {
		return HexDollConfig.LINK_RATIO
				+ HexDollConfig.SOUL_LINK_RATIO * KitchenEnchants.level(stack, KitchenEnchants.SOUL_LINK);
	}

	static float grudge(ItemStack stack) {
		return HexDollConfig.GRUDGE_DAMAGE * KitchenEnchants.level(stack, KitchenEnchants.DEEP_GRUDGE);
	}

	private static int longer(ItemStack stack) {
		return HexDollConfig.LONG_CURSE_TICKS * KitchenEnchants.level(stack, KitchenEnchants.LONG_CURSE);
	}

	/** 저주 피해 (방어구를 뚫고 밀치지 않는다) */
	static boolean curse(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target, float amount) {
		Strikes.weapon = stack;
		boolean damaged = ShearSkills.pierce(world, player, target, CURSE, amount);
		Strikes.weapon = null;
		return damaged;
	}

	static Vec3d hand(PlayerEntity player) {
		Vec3d forward = Vec3d.fromPolar(0.0F, player.getYaw());
		Vec3d left = new Vec3d(forward.z, 0.0, -forward.x);
		return player.getEyePos().add(0.0, -0.45, 0.0).add(forward.multiply(0.7)).add(left.multiply(0.3));
	}

	/** 저주의 실: 두 점을 잇는 입자 */
	static void chain(ServerWorld world, Vec3d from, Vec3d to, ParticleEffect particle) {
		Vec3d line = to.subtract(from);
		int steps = Math.max(2, (int) (line.length() * 1.5)); // 점마다 패킷이 하나씩 나간다.
		for (int i = 0; i <= steps; i++) {
			double t = (double) i / steps;
			double sag = Math.sin(t * Math.PI * 3.0) * 0.12;
			Vec3d at = from.add(line.multiply(t));
			world.spawnParticles(particle, at.x, at.y + sag, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		}
	}

	// ------------------------------------------------------------ 좌클릭: 헥스 링크 스트라이크

	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !free(player) || player.isUsingItem()) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.swingReadyAt || state.pinAt >= 0 || state.resonateAt >= 0) {
			return;
		}
		state.swingReadyAt = now + HexDollConfig.INTERVAL - 1; // 통신 지연을 조금 봐준다.
		state.hitAt = now + HexDollConfig.HIT_DELAY;
		state.swingStack = player.getMainHandStack();
		send(player, HexAnim.STRIKE);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_RETURN, 0.4F, 1.8F); // 압정을 뽑아 드는 소리
	}

	private static void strike(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.swingStack;
		int now = world.getServer().getTicks();
		// 손에 든 인형에 압정이 박히는 순간 (맞출 적이 없어도 찌르기는 한다)
		Vec3d doll = hand(player);
		world.spawnParticles(ParticleTypes.CRIT, doll.x, doll.y, doll.z, 5, 0.05, 0.05, 0.05, 0.15);
		ShearSkills.play(world, doll, SoundEvents.ENTITY_ARROW_HIT, 0.7F, 1.6F);
		LivingEntity target = null;
		if (state.bond != null && holds(player, state.bond, now) && strikeable(player, state.bond.target)) {
			target = state.bond.target;
		} else {
			target = gaze(world, player, HexDollConfig.STRIKE_RANGE);
		}
		if (target == null) {
			return;
		}
		Bond bond = bind(world, state, target);
		Vec3d at = target.getBoundingBox().getCenter();
		chain(world, hand(player), at, HexCurse.PURPLE);
		DamageSource source = new DamageSource(
				world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(STRIKE), player);
		float amount = EnchantmentHelper.getDamage(world, stack, target, source, HexDollConfig.STRIKE_DAMAGE);
		target.timeUntilRegen = 0;
		Strikes.weapon = stack;
		boolean damaged = target.damage(world, source, amount);
		Strikes.weapon = null;
		if (!damaged) {
			return;
		}
		player.onAttacking(target);
		EnchantmentHelper.onTargetDamaged(world, target, source, stack);
		bond.add(1);
		world.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 8, 0.25, 0.3, 0.25, 0.3);
		world.spawnParticles(ParticleTypes.SOUL, at.x, at.y, at.z, 6, 0.2, 0.3, 0.2, 0.05);
		for (LivingEntity other : linked(world, player, target)) {
			if (curse(world, player, stack, other, amount * ratio(stack))) {
				chain(world, at, other.getBoundingBox().getCenter(), HexCurse.VOID);
			}
		}
		ring(world, target.getPos().add(0.0, 0.25, 0.0), 1.6, ParticleTypes.SOUL_FIRE_FLAME, 16);
		pierce(world, at);
		ShearSkills.play(world, at, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1.0F, 0.7F);
		ShearSkills.play(world, at, SoundEvents.ENTITY_ARROW_HIT, 1.0F, 0.8F);
		ShearSkills.play(world, at, SoundEvents.PARTICLE_SOUL_ESCAPE.value(), 2.0F, 0.7F);
		HitFeel.shake(player, 0.8F);
	}

	/** 허공에서 나타난 압정들이 한 점으로 꽂힌다. */
	private static void pierce(ServerWorld world, Vec3d at) {
		for (int i = 0; i < 5; i++) {
			double angle = Math.PI * 2.0 * i / 5.0 + world.getRandom().nextDouble();
			Vec3d out = new Vec3d(Math.cos(angle), i % 2 == 0 ? 0.55 : -0.15, Math.sin(angle)).normalize();
			chain(world, at.add(out.multiply(1.5)), at.add(out.multiply(0.35)), ParticleTypes.CRIT);
		}
	}

	private static boolean strikeable(PlayerEntity player, LivingEntity target) {
		Vec3d to = target.getBoundingBox().getCenter().subtract(player.getEyePos());
		return player.distanceTo(target) <= HexDollConfig.STRIKE_RANGE && player.canSee(target)
				&& (to.length() < 2.5 || to.normalize().dotProduct(player.getRotationVector()) >= 0.5);
	}

	// ------------------------------------------------------------ 우클릭: 커스 레조넌스

	static boolean resonate(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !free(player)) {
			return false;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (state.resonateAt >= 0 || state.pinAt >= 0) {
			return false;
		}
		int[] ready = ready(player);
		if (now < ready[RESONANCE]) {
			player.sendMessage(Text.translatable("message.fryingpan.hex_resonance_wait",
					(ready[RESONANCE] - now + 19) / 20).formatted(Formatting.GRAY), true);
			return false;
		}
		if (require(world, player) == null) {
			return false;
		}
		ready[RESONANCE] = now + HexDollConfig.RESONANCE_COOLDOWN;
		state.resonateAt = now + HexDollConfig.RESONANCE_DELAY;
		state.resonateStack = player.getMainHandStack();
		state.glowUntil = now + 30;
		state.hitAt = -1;
		look(player, state.resonateStack);
		send(player, HexAnim.RESONANCE);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_BEACON_POWER_SELECT, 1.0F, 0.5F);
		sync(state);
		return true;
	}

	private static void release(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.resonateStack;
		int now = world.getServer().getTicks();
		Bond bond = state.bond;
		if (bond == null || !holds(player, bond, now)) {
			return;
		}
		LivingEntity target = bond.target;
		int pins = bond.pins(now);
		float amount = HexDollConfig.RESONANCE_DAMAGE + HexDollConfig.RESONANCE_PER_STACK * bond.stacks
				+ HexDollConfig.RESONANCE_PER_PIN * pins + grudge(stack);
		boolean wither = bond.stacks >= 5 || pins >= 2;
		List<LivingEntity> others = linked(world, player, target);
		bond.stacks = 0;
		resonance(world, player, stack, target, amount, wither, 1.0F);
		float splash = Math.min(1.0F, HexDollConfig.RESONANCE_SPLASH
				+ HexDollConfig.SOUL_LINK_RATIO * KitchenEnchants.level(stack, KitchenEnchants.SOUL_LINK));
		for (LivingEntity other : others) {
			chain(world, target.getBoundingBox().getCenter(), other.getBoundingBox().getCenter(), HexCurse.VOID);
			resonance(world, player, stack, other, amount * splash, wither, HexDollConfig.LINK_DURATION);
		}
		Vec3d at = target.getBoundingBox().getCenter();
		chain(world, hand(player), at, HexCurse.BLOOD);
		Vec3d floor = target.getPos().add(0.0, 0.2, 0.0);
		ring(world, floor, 2.0, ParticleTypes.SOUL_FIRE_FLAME, 24);
		ring(world, floor, HexDollConfig.LINK_RANGE * 0.6, HexCurse.PURPLE, 36);
		ring(world, floor, HexDollConfig.LINK_RANGE, HexCurse.VOID, 48);
		world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		ShearSkills.play(world, at, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 0.8F, 0.7F);
		world.spawnParticles(ParticleTypes.SONIC_BOOM, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		ShearSkills.play(world, at, SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, 0.8F, 1.4F);
		ShearSkills.play(world, at, SoundEvents.ENTITY_WITHER_HURT, 0.8F, 0.6F);
		HitFeel.shake(player, 1.2F);
	}

	private static void resonance(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target,
			float amount, boolean wither, float scale) {
		curse(world, player, stack, target, amount);
		if (!target.isAlive()) {
			return;
		}
		int extra = longer(stack);
		target.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS,
				Math.round((HexDollConfig.RESONANCE_WEAKNESS + extra) * scale), 0), player);
		HexCurse.bleed(world, player, stack, target,
				Math.round((HexDollConfig.RESONANCE_BLEED + extra) * scale));
		if (wither) {
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER,
					Math.round((HexDollConfig.RESONANCE_WITHER + extra) * scale), 1), player);
		}
		world.spawnParticles(HexCurse.PURPLE, target.getX(), target.getBodyY(0.5), target.getZ(), 30, 0.35, 0.5,
				0.35, 0.0);		LegendFx.shockwave(world, target.getPos(), 3.5, 5, 0.25, ParticleTypes.WITCH, ParticleTypes.SOUL_FIRE_FLAME);
		LegendFx.pillar(world, target.getPos(), 4.0, 0.5, HexCurse.PURPLE, ParticleTypes.SCULK_SOUL);
		LegendFx.burst(world, target.getPos().add(0.0, target.getHeight() * 0.5, 0.0), 36, 0.5, ParticleTypes.WITCH);
		LegendFx.slam(world, target.getPos(), 0.7F);
	}

	static void ring(ServerWorld world, Vec3d center, double radius, ParticleEffect particle, int count) {
		for (int i = 0; i < count; i++) {
			double angle = i * Math.PI * 2.0 / count;
			world.spawnParticles(particle, center.x + Math.cos(angle) * radius, center.y,
					center.z + Math.sin(angle) * radius, 1, 0.0, 0.0, 0.0, 0.0);
		}
	}

	// ------------------------------------------------------------ 전용 키: 압정과 조율

	static void skill(PlayerEntity player, int skill) {
		if (skill == FINISH) {
			HexFinisher.tryStart(player);
			return;
		}
		if (skill < 0 || skill > TUNE || !(player.getWorld() instanceof ServerWorld world) || !free(player)) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (state.pinAt >= 0 || state.resonateAt >= 0 || now < state.busyUntil) {
			return;
		}
		int left = cooldown(player, skill);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.hex_skill_wait",
					Text.translatable("skill.fryingpan.hex_" + NAMES[skill]), (left + 19) / 20)
					.formatted(Formatting.GRAY), true);
			return;
		}
		if (skill == TUNE) {
			tune(world, state);
			return;
		}
		if (require(world, player) == null) {
			return;
		}
		state.pinAt = now + HexDollConfig.PIN_DELAY;
		state.pinSkill = skill;
		state.pinStack = player.getMainHandStack();
		state.busyUntil = now + HexDollConfig.PIN_BUSY;
		state.hitAt = -1;
		send(player, HexAnim.PIN_EYE + skill);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_ARMOR_EQUIP_LEATHER.value(), 1.0F, 0.6F);
	}

	/** 압정이 인형에 박히는 순간 */
	private static void pin(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.pinStack;
		int skill = state.pinSkill;
		int now = world.getServer().getTicks();
		Bond bond = state.bond;
		if (bond == null || !holds(player, bond, now)) {
			return;
		}
		LivingEntity target = bond.target;
		ready(player)[skill] = now + HexDollConfig.COOLDOWN[skill]
				- HexDollConfig.RITUAL_PIN * KitchenEnchants.level(stack, KitchenEnchants.BLACK_RITUAL);
		bond.pinUntil[skill] = now + HexDollConfig.PIN_TICKS + longer(stack);
		bond.expiresAt = now + HexDollConfig.IDLE_TICKS;
		bond.add(1);
		List<LivingEntity> others = linked(world, player, target);
		float amount = HexDollConfig.PIN_DAMAGE[skill] + grudge(stack);
		curse(world, player, stack, target, amount);
		HexCurse.apply(world, player, stack, target, skill, 1.0F, longer(stack));
		burst(world, target, skill, true);
		for (LivingEntity other : others) {
			chain(world, target.getBoundingBox().getCenter(), other.getBoundingBox().getCenter(), HexCurse.VOID);
			curse(world, player, stack, other, amount * ratio(stack));
			HexCurse.apply(world, player, stack, other, skill, HexDollConfig.LINK_DURATION, longer(stack));
			burst(world, other, skill, false);
		}
		look(player, stack);
		ShearSkills.play(world, hand(player), SoundEvents.ITEM_TRIDENT_HIT, 0.8F, 1.7F);
		ShearSkills.play(world, target.getPos(), SoundEvents.ENTITY_VEX_HURT, 1.0F, 0.6F);
		player.sendMessage(Text.translatable("message.fryingpan.hex_pin_" + NAMES[skill], target.getName())
				.formatted(Formatting.RED), true);
		HitFeel.shake(player, 0.6F);
		sync(state);
	}

	/** 압정이 꽂힌 부위에서 터지는 저주. 소리는 결속 대상에서만 낸다. */
	private static void burst(ServerWorld world, LivingEntity target, int skill, boolean loud) {
		double x = target.getX();
		double z = target.getZ();
		switch (skill) {
			case EYE -> {
				LegendFx.burst(world, target.getPos().add(0.0, target.getHeight() * 0.9, 0.0), 22, 0.35, ParticleTypes.SQUID_INK);
				LegendFx.pillar(world, target.getPos(), 3.0, 0.3, ParticleTypes.SMOKE, ParticleTypes.WITCH);
				world.spawnParticles(ParticleTypes.SQUID_INK, x, target.getEyeY(), z, 20, 0.2, 0.15, 0.2, 0.08);
				if (loud) {
					ShearSkills.play(world, target.getPos(), SoundEvents.ENTITY_SQUID_SQUIRT, 1.0F, 0.6F);
				}
			}
			case HEART -> {
				LegendFx.shockwave(world, target.getPos(), 2.5, 4, 0.2, ParticleTypes.CRIMSON_SPORE, ParticleTypes.SOUL_FIRE_FLAME);
				LegendFx.burst(world, target.getPos().add(0.0, target.getHeight() * 0.65, 0.0), 24, 0.4, HexCurse.BLOOD);
				world.spawnParticles(HexCurse.BLOOD, x, target.getBodyY(0.65), z, 30, 0.25, 0.25, 0.25, 0.0);
				world.spawnParticles(ParticleTypes.DAMAGE_INDICATOR, x, target.getBodyY(0.65), z, 6, 0.2, 0.2, 0.2,
						0.1);
				if (loud) {
					ShearSkills.play(world, target.getPos(), SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1.5F, 0.7F);
				}
			}
			case LEGS -> {
				LegendFx.spiral(world, target.getPos(), 1.0, 2.0, 2.0, ParticleTypes.SOUL_FIRE_FLAME);
				LegendFx.shockwave(world, target.getPos(), 2.2, 3, 0.15, ParticleTypes.SCULK_SOUL, ParticleTypes.SOUL_FIRE_FLAME);
				ring(world, target.getPos().add(0.0, 0.15, 0.0), 1.0, ParticleTypes.SOUL_FIRE_FLAME, 16);
				world.spawnParticles(ParticleTypes.SCULK_SOUL, x, target.getY() + 0.2, z, 6, 0.3, 0.1, 0.3, 0.03);
				if (loud) {
					ShearSkills.play(world, target.getPos(), SoundEvents.BLOCK_CHAIN_PLACE, 1.5F, 0.5F);
				}
			}
			default -> {
				LegendFx.spiral(world, target.getPos(), 0.9, target.getHeight() + 0.8, 2.5, ParticleTypes.WITCH);
				LegendFx.burst(world, target.getPos().add(0.0, target.getHeight() * 0.8, 0.0), 20, 0.3, ParticleTypes.WITCH);
				world.spawnParticles(ParticleTypes.WITCH, x, target.getBodyY(0.78), z, 24, 0.25, 0.1, 0.25, 0.1);
				world.spawnParticles(ParticleTypes.SMOKE, x, target.getBodyY(0.78), z, 12, 0.2, 0.1, 0.2, 0.03);
				if (loud) {
					ShearSkills.play(world, target.getPos(), SoundEvents.ENTITY_ILLUSIONER_PREPARE_BLINDNESS, 0.9F,
							0.6F);
				}
			}
		}
	}

	/** 조율: 다른 적을 조준하면 결속을 옮기고, 아니면 압정을 뽑아 저주로 거둔다. */
	private static void tune(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = player.getMainHandStack();
		int now = world.getServer().getTicks();
		Bond bond = state.bond;
		if (bond != null && !holds(player, bond, now)) {
			bond = state.bond = null;
		}
		LivingEntity aimed = gaze(world, player, HexDollConfig.BIND_RANGE);
		if (aimed != null && (bond == null || aimed != bond.target)) {
			if (bond == null) {
				bind(world, state, aimed);
			} else {
				LivingEntity old = bond.target;
				bond.target = aimed;
				bond.expiresAt = now + HexDollConfig.IDLE_TICKS;
				state.gazing = null;
				HexCurse.move(world, player, stack, old, aimed);
				chain(world, old.getBoundingBox().getCenter(), aimed.getBoundingBox().getCenter(), HexCurse.PURPLE);
				announce(world, player, aimed);
			}
		} else if (bond != null && bond.pins(now) > 0) {
			int pins = bond.pins(now);
			HexCurse.clearPins(bond.target);
			bond.clearPins();
			bond.add(HexDollConfig.RETRIEVE_STACKS * pins);
			bond.expiresAt = now + HexDollConfig.IDLE_TICKS;
			int[] ready = ready(player);
			for (int i = 0; i < TUNE; i++) {
				ready[i] -= HexDollConfig.RETRIEVE_REFUND;
			}
			chain(world, bond.target.getBoundingBox().getCenter(), hand(player), HexCurse.BLOOD);
			player.sendMessage(Text.translatable("message.fryingpan.hex_retrieve", pins, bond.stacks)
					.formatted(Formatting.LIGHT_PURPLE), true);
		} else {
			player.sendMessage(Text.translatable("message.fryingpan.hex_nothing").formatted(Formatting.GRAY), true);
			return;
		}
		ready(player)[TUNE] = now + HexDollConfig.COOLDOWN[TUNE]
				- HexDollConfig.RITUAL_PIN * KitchenEnchants.level(stack, KitchenEnchants.BLACK_RITUAL);
		state.busyUntil = now + HexDollConfig.PIN_BUSY;
		state.hitAt = -1;
		look(player, stack);
		send(player, HexAnim.TUNE);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, 1.5F, 0.6F);
		sync(state);
	}

	/** 피니시가 시작될 때 예약된 동작을 지운다. */
	static void cancel(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state != null && state.player == player) {
			state.hitAt = -1;
			state.resonateAt = -1;
			state.pinAt = -1;
		}
	}

	// ------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
			if (player.getMainHandStack().isOf(FryingPanMod.HEX_DOLL)) {
				state(player);
			}
		}
		for (State state : List.copyOf(STATES.values())) {
			update(state, now);
		}
	}

	private static void update(State state, int now) {
		PlayerEntity player = state.player;
		if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
			STATES.remove(player.getUuid(), state);
			return;
		}
		boolean changed = false;
		if (state.bond != null && !holds(player, state.bond, now)) {
			state.bond = null;
			changed = true;
		}
		if (state.hitAt >= 0 && now >= state.hitAt) {
			state.hitAt = -1;
			if (free(player) && player.getMainHandStack() == state.swingStack) {
				strike(world, state);
				changed = true;
			}
		}
		if (state.resonateAt >= 0 && now >= state.resonateAt) {
			state.resonateAt = -1;
			if (free(player) && player.getMainHandStack() == state.resonateStack) {
				release(world, state);
				changed = true;
			}
		}
		if (state.pinAt >= 0 && now >= state.pinAt) {
			state.pinAt = -1;
			if (free(player) && player.getMainHandStack() == state.pinStack) {
				pin(world, state);
			}
		}
		if (!player.getMainHandStack().isOf(FryingPanMod.HEX_DOLL)) {
			return;
		}
		if (now % 2 == 0 && free(player)) {
			watch(world, state, now);
		}
		if (state.bond != null && now % 4 == 0) { // 결속 표식: 머리 위를 도는 저주 고리
			LivingEntity target = state.bond.target;
			for (int i = 0; i < 3; i++) {
				double angle = now * 0.15 + i * Math.PI * 2.0 / 3.0;
				world.spawnParticles(HexCurse.PURPLE, target.getX() + Math.cos(angle) * 0.45,
						target.getY() + target.getHeight() + 0.35, target.getZ() + Math.sin(angle) * 0.45, 1, 0.0,
						0.0, 0.0, 0.0);
			}
		}
		if (changed || now % 5 == 0) {
			sync(state);
		}
	}

	/** 시선 결속: 비어 있으면 바로 묶고, 다른 적은 한동안 계속 봐야 옮겨 간다. */
	private static void watch(ServerWorld world, State state, int now) {
		LivingEntity seen = gaze(world, state.player, HexDollConfig.BIND_RANGE);
		if (seen == null) {
			state.gazing = null;
		} else if (state.bond == null || state.bond.target == seen) {
			bind(world, state, seen);
		} else if (state.gazing != seen) {
			state.gazing = seen;
			state.gazeSince = now;
		} else if (now - state.gazeSince >= HexDollConfig.SWITCH_TICKS) {
			bind(world, state, seen);
		}
	}

	/** 시선 확인을 지금 한 번 한다. (게임 테스트용) */
	static void watchNow(PlayerEntity player) {
		if (player.getWorld() instanceof ServerWorld world && free(player)) {
			watch(world, state(player), world.getServer().getTicks());
		}
	}

	private static void sync(State state) {
		if (!(state.player instanceof ServerPlayerEntity self) || self.networkHandler == null
				|| !ServerPlayNetworking.canSend(self, HexStatePayload.ID)) {
			return;
		}
		List<Integer> cooldowns = new ArrayList<>();
		for (int i = 0; i <= FINISH; i++) {
			cooldowns.add(cooldown(self, i));
		}
		cooldowns.add(Math.max(0, ready(self)[RESONANCE] - self.getServer().getTicks()));
		ServerPlayNetworking.send(self, new HexStatePayload(
				state.bond == null ? -1 : state.bond.target.getId(), stacks(self), pins(self), cooldowns));
	}

	static void send(PlayerEntity player, int anim) {
		CustomPayload payload = new HexDollAnimPayload(player.getId(), anim);
		for (ServerPlayerEntity other : PlayerLookup.tracking(player)) {
			if (other != player && ServerPlayNetworking.canSend(other, payload.getId())) {
				ServerPlayNetworking.send(other, payload);
			}
		}
		if (player instanceof ServerPlayerEntity self && self.networkHandler != null
				&& ServerPlayNetworking.canSend(self, payload.getId())) {
			ServerPlayNetworking.send(self, payload);
		}
	}
}
