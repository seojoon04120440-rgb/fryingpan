package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.DamageTypeTags;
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

/**
 * 연옥의 식칼. 베면 칼날의 담금질 온도가 오르고, 온도가 높을수록 피해·사거리·흑염 화상이 커진다.
 * 좌클릭 연옥 대참격, 우클릭 강철 쳐내기, 전용 키(저주인형과 같은 슬롯) 5개 스킬.
 */
public final class PurgatorySkills {
	public static final int EMBER = 0;
	public static final int QUENCH = 1;
	public static final int IAIDO = 2;
	public static final int FURNACE = 3;
	public static final int FORGE = 4;
	public static final int FINISH = 5;
	public static final String[] NAMES = { "ember", "quench", "iaido", "furnace", "forge", "judgment" };

	static final RegistryKey<DamageType> BLACK_FLAME =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("black_flame"));
	private static final Identifier QUENCH_ID = FryingPanMod.id("purgatory_quench");
	private static final Identifier SHRED_ID = FryingPanMod.id("purgatory_shred");

	private static final class State {
		PlayerEntity player;
		int heat;
		int holdUntil;
		int nextCool;
		int emberUntil;
		int quenchUntil;
		int guardUntil = -1;
		boolean countered;
		int swingReadyAt;
		int hitAt = -1;
		int busyUntil;
		int safeUntil;
		boolean overhead;
		boolean wasHeld;
		boolean dirty = true;
		ItemStack swingStack;
		final int[] ready = new int[5];
	}

	/** 흑염 화상: 겹칠수록 아프다. 방어구를 무시한다. */
	private static final class Scorch {
		LivingEntity target;
		PlayerEntity owner;
		ItemStack stack;
		int stacks;
		int endAt;
		int nextAt;
	}

	private record Delayed(int at, Runnable task) {
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final Map<UUID, Scorch> SCORCHES = new HashMap<>();
	private static final Map<UUID, Integer> SHREDS = new HashMap<>();
	private static final Map<UUID, LivingEntity> SHREDDED = new HashMap<>();
	private static final List<Delayed> DELAYED = new ArrayList<>();

	private PurgatorySkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(PurgatorySkills::tick);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (!(entity instanceof PlayerEntity player) || source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
				return true;
			}
			State state = STATES.get(player.getUuid());
			if (state == null || state.player != player || player.getServer() == null) {
				return true;
			}
			int now = player.getServer().getTicks();
			if (now < state.safeUntil) {
				return false;
			}
			return !(now < state.guardUntil && usable(player) && blocked(player, state, source));
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> clearZones());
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
				&& player.getMainHandStack().isOf(FryingPanMod.PURGATORY_CLEAVER);
	}

	private static int now(PlayerEntity player) {
		return player.getServer() == null ? 0 : player.getServer().getTicks();
	}

	// ------------------------------------------------------------ 담금질 온도

	public static int heat(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player ? state.heat : 0;
	}

	static void addHeat(PlayerEntity player, int amount) {
		State state = state(player);
		int next = MathHelper.clamp(state.heat + amount, 0, PurgatoryConfig.MAX_HEAT);
		if (next != state.heat) {
			state.heat = next;
			state.dirty = true;
		}
		if (amount > 0) {
			state.holdUntil = now(player) + PurgatoryConfig.HEAT_HOLD_TICKS;
			state.nextCool = state.holdUntil + PurgatoryConfig.HEAT_COOL_EVERY;
		}
		refresh(player);
	}

	static float multiplier(PlayerEntity player) {
		return 1.0F + (float) (PurgatoryConfig.HEAT_DAMAGE * heat(player));
	}

	static double reach(PlayerEntity player) {
		return PurgatoryConfig.RANGE + PurgatoryConfig.HEAT_RANGE * heat(player);
	}

	static boolean emberOn(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player && now(player) < state.emberUntil;
	}

	static int lookOf(PlayerEntity player, ItemStack stack) {
		if (player.getServer() == null || player.getMainHandStack() != stack) {
			return PurgatoryCleaverItem.COLD;
		}
		int heat = heat(player);
		return heat >= PurgatoryConfig.BLAZE_HEAT ? PurgatoryCleaverItem.BLAZE
				: heat >= PurgatoryConfig.HOT_HEAT ? PurgatoryCleaverItem.HOT : PurgatoryCleaverItem.COLD;
	}

	static void refresh(PlayerEntity player) {
		ItemStack held = player.getMainHandStack();
		if (held.isOf(FryingPanMod.PURGATORY_CLEAVER)) {
			PurgatoryCleaverItem.setLook(held, lookOf(player, held));
		}
	}

	// ------------------------------------------------------------ 흑염 화상

	static boolean flameDamage(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target, float amount) {
		Strikes.weapon = stack;
		boolean damaged = ShearSkills.pierce(world, player, target, BLACK_FLAME, amount);
		Strikes.weapon = null;
		return damaged;
	}

	static void addScorch(ServerWorld world, PlayerEntity owner, ItemStack stack, LivingEntity target, int amount) {
		int now = world.getServer().getTicks();
		Scorch scorch = SCORCHES.get(target.getUuid());
		if (scorch == null || scorch.target != target) {
			scorch = new Scorch();
			scorch.target = target;
			scorch.nextAt = now + PurgatoryConfig.SCORCH_EVERY;
			SCORCHES.put(target.getUuid(), scorch);
		}
		scorch.owner = owner;
		scorch.stack = stack;
		scorch.stacks = Math.min(PurgatoryConfig.MAX_SCORCH, scorch.stacks + amount);
		scorch.endAt = now + PurgatoryConfig.SCORCH_TICKS;
	}

	public static int scorches(LivingEntity target) {
		Scorch scorch = SCORCHES.get(target.getUuid());
		return scorch != null && scorch.target == target ? scorch.stacks : 0;
	}

	private static int scorchPerHit(PlayerEntity player) {
		return 1 + (heat(player) >= PurgatoryConfig.RICH_HEAT ? 1 : 0) + (emberOn(player) ? 1 : 0);
	}

	/** 베기 한 번: 온도에 따른 피해, 흑염 화상, 화염 담금질 잔상, 임계 온도 스파크 */
	private static boolean cut(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target, float base) {
		float amount = base * multiplier(player);
		target.timeUntilRegen = 0;
		if (!Strikes.hit(world, player, stack, target, amount)) {
			return false;
		}
		if (target.isAlive()) {
			addScorch(world, player, stack, target, scorchPerHit(player));
			Vec3d at = target.getBoundingBox().getCenter();
			if (emberOn(player)) {
				flameDamage(world, player, stack, target, PurgatoryConfig.EMBER_BONUS);
				world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 10, 0.3, 0.4, 0.3, 0.05);
			}
			if (heat(player) >= PurgatoryConfig.MAX_HEAT && target.isAlive()) {
				flameDamage(world, player, stack, target, PurgatoryConfig.CRITICAL_SPARK);
				world.spawnParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 6, 0.3, 0.4, 0.3, 0.0);
				world.spawnParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 8, 0.25, 0.3, 0.25, 0.12);
			}
		}
		return true;
	}

	// ------------------------------------------------------------ 좌클릭: 연옥 대참격

	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| PurgatoryJudgment.isActive(player)) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.swingReadyAt || now < state.busyUntil) {
			return;
		}
		state.swingReadyAt = now + PurgatoryConfig.INTERVAL - 1; // 통신 지연을 조금 봐준다.
		state.hitAt = now + PurgatoryConfig.HIT_DELAY;
		state.swingStack = player.getMainHandStack();
		state.overhead = !state.overhead;
		send(player, state.overhead ? PurgatoryAnim.SWING_OVER : PurgatoryAnim.SWING_SIDE);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.0F, 0.6F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_FIRECHARGE_USE, 0.5F, 0.8F);
	}

	private static void swing(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.swingStack;
		int gained = 0;
		int perHit = PurgatoryConfig.HEAT_PER_HIT + PurgatoryConfig.TEMPER_PER_LEVEL
				* KitchenEnchants.level(stack, KitchenEnchants.TEMPER_ART);
		double range = reach(player);
		for (LivingEntity target : ShearSkills.front(world, player, range, PurgatoryConfig.ANGLE)) {
			if (!cut(world, player, stack, target, PurgatoryConfig.DAMAGE)) {
				continue; // 방패에 막혔다.
			}
			gained += perHit;
			if (target.isAlive()) {
				Vec3d away = target.getPos().subtract(player.getPos());
				Strikes.knockback(world, player, stack, target, PurgatoryConfig.KNOCKBACK, away.x, away.z);
			}
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
			world.spawnParticles(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, 8, 0.3, 0.3, 0.3, 0.04);
		}
		Vec3d tip = player.getEyePos().add(0.0, -0.5, 0.0).add(player.getRotationVector().multiply(range - 1.2));
		boolean hot = heat(player) >= 60;
		boolean flip = (world.getServer().getTicks() / 8) % 2 == 0;
		LegendFx.crescent(world, player.getPos().add(0.0, 1.15, 0.0), Vec3d.fromPolar(0.0F, player.getYaw()), range - 0.9,
				flip ? -62.0 : 62.0, flip ? 62.0 : -62.0, flip ? 0.9 : -0.9, 16,
				hot ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME, ParticleTypes.LAVA);
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, tip.x, tip.y, tip.z, 3, 0.6, 0.2, 0.6, 0.0);
		world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, tip.x, tip.y, tip.z, 6 + heat(player) / 10, 0.7, 0.2, 0.7, 0.03);
		if (gained > 0) {
			addHeat(player, Math.min(gained, PurgatoryConfig.HEAT_PER_SWING + perHit));
			ShearSkills.play(world, tip, SoundEvents.BLOCK_ANVIL_LAND, 0.6F, 0.7F);
			ShearSkills.play(world, tip, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 1.0F, 0.7F);
			ShearSkills.play(world, tip, SoundEvents.BLOCK_LAVA_POP, 0.8F, 0.8F);
			HitFeel.shake(player, 1.0F);
		}
	}

	// ------------------------------------------------------------ 우클릭: 강철 쳐내기

	static boolean guard(ServerWorld world, PlayerEntity player) {
		if (!usable(player) || PurgatoryJudgment.isActive(player) || player.hasVehicle()) {
			return false;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		ItemStack stack = player.getMainHandStack();
		if (now < state.busyUntil || player.getItemCooldownManager().isCoolingDown(stack)) {
			return false;
		}
		int level = KitchenEnchants.level(stack, KitchenEnchants.STEEL_PARRY);
		state.guardUntil = now + PurgatoryConfig.PARRY_TICKS + PurgatoryConfig.PARRY_TICKS_PER_LEVEL * level;
		state.countered = false;
		player.getItemCooldownManager().set(stack, PurgatoryConfig.PARRY_COOLDOWN);
		send(player, PurgatoryAnim.GUARD);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_ARMOR_EQUIP_IRON, 1.2F, 0.5F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_IRON_GOLEM_ATTACK, 0.7F, 0.6F);
		Vec3d front = player.getEyePos().add(player.getRotationVector().multiply(1.2));
		world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, front.x, front.y - 0.3, front.z, 6, 0.4, 0.4, 0.4, 0.02);
		return true;
	}

	/** 쳐내는 중에 앞에서 들어오는 피해. true 면 막았다. */
	private static boolean blocked(PlayerEntity player, State state, DamageSource source) {
		if (!(player.getWorld() instanceof ServerWorld world) || source.isIn(DamageTypeTags.BYPASSES_SHIELD)
				|| source.isIn(DamageTypeTags.IS_FALL)) {
			return false;
		}
		Vec3d from = source.getPosition();
		if (from == null) {
			return false;
		}
		Vec3d way = new Vec3d(from.x - player.getX(), 0.0, from.z - player.getZ());
		if (way.lengthSquared() > 0.0001 && way.normalize().dotProduct(Vec3d.fromPolar(0.0F, player.getYaw())) < 0.0) {
			return false; // 뒤에서 온 공격은 막지 못한다.
		}
		Vec3d spark = player.getEyePos().add(player.getRotationVector().multiply(1.0));
		world.spawnParticles(ParticleTypes.LAVA, spark.x, spark.y - 0.3, spark.z, 4, 0.2, 0.2, 0.2, 0.0);
		world.spawnParticles(ParticleTypes.FLAME, spark.x, spark.y - 0.3, spark.z, 10, 0.2, 0.2, 0.2, 0.1);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_ANVIL_LAND, 0.8F, 1.6F);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_LAVA_EXTINGUISH, 0.6F, 1.4F);
		if (source.getAttacker() instanceof LivingEntity attacker && source.getSource() == attacker && !state.countered) {
			state.countered = true;
			ItemStack stack = player.getMainHandStack();
			int at = world.getServer().getTicks() + 1;
			DELAYED.add(new Delayed(at, () -> counter(world, player, stack, attacker)));
		}
		return true;
	}

	/** 피해를 받는 도중에 반격하면 꼬이니 다음 틱에 벤다. */
	private static void counter(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity attacker) {
		if (!usable(player) || player.getWorld() != world || attacker.getWorld() != world || !attacker.isAlive()
				|| !ShearSkills.mayHit(player, attacker)) {
			return;
		}
		int level = KitchenEnchants.level(stack, KitchenEnchants.STEEL_PARRY);
		float damage = (PurgatoryConfig.PARRY_COUNTER + PurgatoryConfig.PARRY_PER_LEVEL * level) * multiplier(player);
		if (flameDamage(world, player, stack, attacker, damage) && attacker.isAlive()) {
			Strikes.knockback(world, player, stack, attacker, 1.0, attacker.getX() - player.getX(),
					attacker.getZ() - player.getZ());
			addScorch(world, player, stack, attacker, 2);
		}
		addHeat(player, PurgatoryConfig.PARRY_HEAT);
		send(player, PurgatoryAnim.GUARD);
		Vec3d at = attacker.getBoundingBox().getCenter();
		world.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 14, 0.4, 0.4, 0.4, 0.08);
		ShearSkills.play(world, at, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 0.5F, 1.8F);
		player.sendMessage(Text.translatable("message.fryingpan.purgatory_counter")
				.formatted(Formatting.GOLD, Formatting.BOLD), true);
		HitFeel.shake(player, 1.2F);
	}

	// ------------------------------------------------------------ 전용 키 스킬 5개 (저주인형과 같은 키 슬롯)

	static void skill(PlayerEntity player, int index) {
		if (index == FINISH) {
			PurgatoryJudgment.tryStart(player);
			return;
		}
		if (index < 0 || index > FORGE || !(player.getWorld() instanceof ServerWorld world) || !usable(player)
				|| PurgatoryJudgment.isActive(player) || TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.busyUntil) {
			return;
		}
		int left = state.ready[index] - now;
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.purgatory_wait",
					Text.translatable("skill.fryingpan.purgatory_" + NAMES[index]), (left + 19) / 20)
					.formatted(Formatting.GRAY), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		boolean done = switch (index) {
			case EMBER -> ember(world, player, state, stack);
			case QUENCH -> quench(world, player, state, stack);
			case IAIDO -> iaido(world, player, state, stack);
			case FURNACE -> furnace(world, player, state, stack);
			default -> forge(world, player, state, stack);
		};
		if (!done) {
			return;
		}
		int cooldown = PurgatoryConfig.COOLDOWN[index];
		if (index == FURNACE) {
			cooldown -= PurgatoryConfig.FURNACE_CUT * KitchenEnchants.level(stack, KitchenEnchants.FURNACE_LORD);
		}
		state.ready[index] = now + cooldown;
		state.dirty = true;
		refresh(player);
	}

	/** 스킬 1: 화염 담금질. 온도를 단숨에 끌어올리고 한동안 모든 베기에 흑염이 따라붙는다. */
	private static boolean ember(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		int now = world.getServer().getTicks();
		state.emberUntil = now + PurgatoryConfig.EMBER_TICKS;
		addHeat(player, PurgatoryConfig.EMBER_HEAT);
		state.busyUntil = now + 8;
		for (LivingEntity target : around(world, player, player.getPos(), PurgatoryConfig.EMBER_RADIUS)) {
			if (flameDamage(world, player, stack, target, PurgatoryConfig.EMBER_BURST * multiplier(player)) && target.isAlive()) {
				addScorch(world, player, stack, target, 1);
				Strikes.knockback(world, player, stack, target, 0.6, target.getX() - player.getX(),
						target.getZ() - player.getZ());
			}
		}
		Vec3d p = player.getPos();
		for (int i = 0; i < 24; i++) { // 발밑에서 번지는 불길의 고리
			double a = Math.PI * 2.0 * i / 24.0;
			world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x + Math.cos(a) * 2.2, p.y + 0.15, p.z + Math.sin(a) * 2.2,
					2, 0.05, 0.1, 0.05, 0.04);
			world.spawnParticles(ParticleTypes.FLAME, p.x + Math.cos(a) * 1.2, p.y + 0.3, p.z + Math.sin(a) * 1.2,
					1, 0.05, 0.4, 0.05, 0.05);
		}
		LegendFx.shockwave(world, p, PurgatoryConfig.EMBER_RADIUS, 5, 0.2, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.FLAME);
		LegendFx.pillar(world, p, 3.5, 0.35, ParticleTypes.FLAME, ParticleTypes.LAVA);
		LegendFx.burst(world, p.add(0.0, 0.8, 0.0), 26, 0.25, ParticleTypes.FLAME);
		ShearSkills.play(world, p, SoundEvents.ENTITY_BLAZE_SHOOT, 1.2F, 0.5F);
		ShearSkills.play(world, p, SoundEvents.BLOCK_LAVA_POP, 1.0F, 0.6F);
		HitFeel.shake(player, 1.0F);
		send(player, PurgatoryAnim.EMBER);
		player.sendMessage(Text.translatable("message.fryingpan.purgatory_ember").formatted(Formatting.GOLD,
				Formatting.BOLD), true);
		return true;
	}

	/** 스킬 2: 냉각 경화. 온도를 쓰고 증기 파동으로 주변을 밀어낸 뒤 단단해진다. */
	private static boolean quench(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		if (state.heat < PurgatoryConfig.QUENCH_COST) {
			player.sendMessage(Text.translatable("message.fryingpan.purgatory_cold").formatted(Formatting.RED), true);
			return false;
		}
		int now = world.getServer().getTicks();
		addHeat(player, -PurgatoryConfig.QUENCH_COST);
		state.busyUntil = now + 8;
		state.quenchUntil = now + PurgatoryConfig.QUENCH_TICKS;
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, PurgatoryConfig.QUENCH_TICKS, 1, false, true, true));
		EntityAttributeInstance knock = player.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
		if (knock != null && !knock.hasModifier(QUENCH_ID)) {
			knock.addTemporaryModifier(new EntityAttributeModifier(QUENCH_ID, 1.0,
					EntityAttributeModifier.Operation.ADD_VALUE));
		}
		for (LivingEntity target : around(world, player, player.getPos(), PurgatoryConfig.QUENCH_RADIUS)) {
			if (flameDamage(world, player, stack, target, PurgatoryConfig.QUENCH_DAMAGE * multiplier(player)) && target.isAlive()) {
				Strikes.knockback(world, player, stack, target, 1.3, target.getX() - player.getX(),
						target.getZ() - player.getZ());
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 1, false, true, false));
			}
		}
		Vec3d p = player.getPos();
		for (int i = 0; i < 30; i++) {
			double a = Math.PI * 2.0 * i / 30.0;
			double r = PurgatoryConfig.QUENCH_RADIUS * 0.8;
			world.spawnParticles(ParticleTypes.CLOUD, p.x + Math.cos(a) * r, p.y + 0.4, p.z + Math.sin(a) * r, 2, 0.1, 0.2, 0.1, 0.05);
			world.spawnParticles(ParticleTypes.WHITE_SMOKE, p.x + Math.cos(a) * r * 0.5, p.y + 0.8, p.z + Math.sin(a) * r * 0.5, 1, 0.1, 0.3, 0.1, 0.02);
		}
		LegendFx.shockwave(world, p, PurgatoryConfig.QUENCH_RADIUS, 6, 0.3, ParticleTypes.CLOUD, ParticleTypes.SNOWFLAKE);
		LegendFx.burst(world, p.add(0.0, 0.6, 0.0), 30, 0.3, ParticleTypes.WHITE_SMOKE);
		LegendFx.spiral(world, p, 1.4, 3.0, 2.0, ParticleTypes.END_ROD);
		LegendFx.slam(world, p, 0.8F);
		HitFeel.shake(player, 1.4F);
		ShearSkills.play(world, p, SoundEvents.BLOCK_LAVA_EXTINGUISH, 1.6F, 0.6F);
		ShearSkills.play(world, p, SoundEvents.ENTITY_GENERIC_SPLASH, 1.2F, 0.7F);
		ShearSkills.play(world, p, SoundEvents.BLOCK_ANVIL_USE, 0.8F, 0.8F);
		send(player, PurgatoryAnim.QUENCH);
		return true;
	}

	/** 스킬 3: 칠흑 발도 일섬. 순간 돌진으로 베고, 지나간 길에 늦게 터지는 흑염 참격선을 남긴다. */
	private static boolean iaido(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		int now = world.getServer().getTicks();
		state.safeUntil = now + PurgatoryConfig.IAIDO_SAFE;
		state.busyUntil = now + 8;
		Vec3d forward = Vec3d.fromPolar(0.0F, player.getYaw());
		Vec3d start = player.getPos();
		Box body = player.getBoundingBox();
		Vec3d moved = Vec3d.ZERO;
		Set<LivingEntity> crossed = new LinkedHashSet<>();
		for (double d = 0.5; d <= PurgatoryConfig.IAIDO_RANGE + 0.001; d += 0.5) { // 벽에 막히면 멈추고, 한 칸 턱은 오른다.
			Vec3d next = new Vec3d(forward.x * d, moved.y, forward.z * d);
			if (!world.isSpaceEmpty(player, body.offset(next))) {
				next = next.add(0.0, 1.0, 0.0);
				if (!world.isSpaceEmpty(player, body.offset(next))) {
					break;
				}
			}
			moved = next;
			crossed.addAll(Targets.find(world, player, body.offset(moved).expand(1.0, 0.5, 1.0), false));
		}
		crossed.addAll(Targets.find(world, player, body.offset(moved.add(forward)).expand(0.6, 0.5, 0.6), false));
		Vec3d end = start.add(moved);
		for (double t = 0.0; t <= 1.0; t += 0.05) {
			Vec3d at = start.lerp(end, t).add(0.0, 1.0, 0.0);
			world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 3, 0.1, 0.3, 0.1, 0.0);
			world.spawnParticles(ParticleTypes.SMOKE, at.x, at.y - 0.3, at.z, 2, 0.1, 0.1, 0.1, 0.0);
		}
		LegendFx.jagged(world, start.add(0.0, 1.0, 0.0), end.add(0.0, 1.0, 0.0), 0.5, ParticleTypes.SOUL_FIRE_FLAME);
		LegendFx.burst(world, start.add(0.0, 0.9, 0.0), 14, 0.2, ParticleTypes.LARGE_SMOKE);
		player.requestTeleport(end.x, end.y, end.z);
		player.onLanding();
		LegendFx.burst(world, end.add(0.0, 1.0, 0.0), 22, 0.35, ParticleTypes.SOUL_FIRE_FLAME);
		LegendFx.crescent(world, end.add(0.0, 1.0, 0.0), forward, 1.6, -80.0, 80.0, 0.0, 18, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.FLAME);
		HitFeel.shake(player, 1.0F);
		int gained = 0;
		for (LivingEntity target : crossed) {
			if (!ShearSkills.mayHit(player, target) || !cut(world, player, stack, target, PurgatoryConfig.IAIDO_DAMAGE)) {
				continue;
			}
			gained += PurgatoryConfig.HEAT_PER_HIT;
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		}
		if (gained > 0) {
			addHeat(player, Math.min(gained, PurgatoryConfig.HEAT_PER_SWING));
		}
		Vec3d from = start.add(0.0, 0.2, 0.0);
		Vec3d to = end.add(0.0, 0.2, 0.0);
		DELAYED.add(new Delayed(now + PurgatoryConfig.IAIDO_DELAY, () -> afterglow(world, player, stack, from, to)));
		send(player, PurgatoryAnim.IAIDO);
		ShearSkills.play(world, end, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.4F, 0.5F);
		ShearSkills.play(world, end, SoundEvents.ITEM_TRIDENT_RIPTIDE_2, 1.0F, 1.3F);
		return true;
	}

	/** 한 박자 늦게 터지는 흑염 참격선 */
	private static void afterglow(ServerWorld world, PlayerEntity owner, ItemStack stack, Vec3d from, Vec3d to) {
		Vec3d way = to.subtract(from);
		double length = way.length();
		if (length < 0.1) {
			return;
		}
		Vec3d dir = way.multiply(1.0 / length);
		for (double d = 0.0; d <= length; d += 0.6) {
			Vec3d at = from.add(dir.multiply(d));
			world.spawnParticles(ParticleTypes.FLAME, at.x, at.y + 0.6, at.z, 4, 0.2, 0.5, 0.2, 0.06);
			world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 0.9, at.z, 3, 0.15, 0.4, 0.15, 0.04);
		}
		for (double d = 1.0; d <= length; d += 2.0) {
			LegendFx.pillar(world, from.add(dir.multiply(d)), 3.0, 0.25, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.FLAME);
		}
		for (LivingEntity target : lane(world, owner, from, dir, length, PurgatoryConfig.IAIDO_WIDTH)) {
			if (flameDamage(world, owner, stack, target, PurgatoryConfig.IAIDO_LINE * multiplier(owner)) && target.isAlive()) {
				addScorch(world, owner, stack, target, 1);
			}
		}
		ShearSkills.play(world, to, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 0.7F, 1.6F);
		ShearSkills.play(world, from.add(dir.multiply(length * 0.5)), SoundEvents.BLOCK_LAVA_POP, 1.0F, 0.7F);
	}

	/** 스킬 4: 용광로 지면 파쇄. 내려찍으면 앞쪽 직선으로 용암 균열이 달려간다. */
	private static boolean furnace(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		int now = world.getServer().getTicks();
		state.busyUntil = now + PurgatoryConfig.FURNACE_DELAY + 4;
		Vec3d dir = Vec3d.fromPolar(0.0F, player.getYaw());
		Vec3d from = player.getPos();
		send(player, PurgatoryAnim.FURNACE);
		ShearSkills.play(world, from, SoundEvents.BLOCK_LAVA_POP, 1.2F, 0.5F);
		for (int i = 0; i < PurgatoryConfig.FURNACE_DELAY; i++) { // 내려찍기 전에 칼날 끝에 불이 모인다.
			int tick = now + i;
			DELAYED.add(new Delayed(tick, () -> {
				Vec3d tip = player.getEyePos().add(0.0, 0.5, 0.0);
				world.spawnParticles(ParticleTypes.FLAME, tip.x, tip.y, tip.z, 5, 0.3, 0.3, 0.3, 0.02);
			}));
		}
		DELAYED.add(new Delayed(now + PurgatoryConfig.FURNACE_DELAY, () -> {
			if (!usable(player) || player.getWorld() != world) {
				return;
			}
			int level = KitchenEnchants.level(stack, KitchenEnchants.FURNACE_LORD);
			float damage = (PurgatoryConfig.FURNACE_DAMAGE + PurgatoryConfig.FURNACE_BONUS * level) * multiplier(player);
			for (LivingEntity target : lane(world, player, from, dir, PurgatoryConfig.FURNACE_LENGTH, PurgatoryConfig.FURNACE_WIDTH)) {
				Stuns.free(target); // 띄워 올려야 하니 묶인 것을 푼다.
				target.timeUntilRegen = 0;
				if (!Strikes.hit(world, player, stack, target, damage) || !target.isAlive()) {
					continue;
				}
				Vec3d v = target.getVelocity();
				target.setVelocity(v.x, Math.max(v.y, PurgatoryConfig.FURNACE_LIFT), v.z);
				target.velocityModified = true;
				addScorch(world, player, stack, target, 2);
				shred(world, target);
			}
			for (double d = 1.0; d <= PurgatoryConfig.FURNACE_LENGTH; d += 0.8) { // 달려가는 균열
				Vec3d at = from.add(dir.multiply(d));
				for (double side = -1.0; side <= 1.0; side += 1.0) {
					world.spawnParticles(ParticleTypes.LAVA, at.x + dir.z * side, at.y + 0.2, at.z - dir.x * side, 2, 0.1, 0.1, 0.1, 0.0);
				}
				world.spawnParticles(ParticleTypes.FLAME, at.x, at.y + 0.3, at.z, 6, 0.3, 0.6, 0.3, 0.1);
				world.spawnParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.5, at.z, 2, 0.3, 0.5, 0.3, 0.02);
			}
			Vec3d tip = from.add(dir.multiply(PurgatoryConfig.FURNACE_LENGTH));
			for (double d = 1.5; d <= PurgatoryConfig.FURNACE_LENGTH; d += 1.6) { // 균열을 따라 불기둥이 차례로 솟는다.
				Vec3d spot = from.add(dir.multiply(d));
				LegendFx.later(world, (int) (d / 1.6), () -> {
					LegendFx.pillar(world, spot, 4.5, 0.4, ParticleTypes.FLAME, ParticleTypes.LAVA);
					LegendFx.burst(world, spot.add(0.0, 0.4, 0.0), 8, 0.3, ParticleTypes.LAVA);
					ShearSkills.play(world, spot, SoundEvents.BLOCK_LAVA_POP, 0.7F, 0.6F);
				});
			}
			LegendFx.shockwave(world, from, 4.0, 4, 0.2, ParticleTypes.FLAME, ParticleTypes.SMOKE);
			LegendFx.slam(world, from.add(dir.multiply(2.0)), 1.0F);
			world.spawnParticles(ParticleTypes.EXPLOSION, tip.x, tip.y + 0.4, tip.z, 2, 0.6, 0.2, 0.6, 0.0);
			ShearSkills.play(world, from.add(dir.multiply(2.0)), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.0F, 0.6F);
			ShearSkills.play(world, from.add(dir.multiply(5.0)), SoundEvents.BLOCK_ANVIL_LAND, 1.2F, 0.5F);
			HitFeel.shake(player, 1.6F);
		}));
		return true;
	}

	/** 방어력을 깎아 내린다. (구운 쇠처럼 물러짐) */
	static void shred(ServerWorld world, LivingEntity target) {
		EntityAttributeInstance armor = target.getAttributeInstance(EntityAttributes.ARMOR);
		if (armor == null) {
			return;
		}
		if (!armor.hasModifier(SHRED_ID)) {
			armor.addTemporaryModifier(new EntityAttributeModifier(SHRED_ID, -0.4,
					EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
		SHREDS.put(target.getUuid(), world.getServer().getTicks() + PurgatoryConfig.SHRED_TICKS);
		SHREDDED.put(target.getUuid(), target);
	}

	public static boolean isShredded(LivingEntity target) {
		return SHREDS.containsKey(target.getUuid());
	}

	/** 스킬 5: 불꽃 제련 회수. 쌓인 온도를 태워 체력을 되찾고 둘레에 불꽃 칼날을 흩뿌린다. */
	private static boolean forge(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		if (state.heat < PurgatoryConfig.FORGE_MIN) {
			player.sendMessage(Text.translatable("message.fryingpan.purgatory_cold").formatted(Formatting.RED), true);
			return false;
		}
		int spent = Math.min(state.heat, PurgatoryConfig.FORGE_COST);
		addHeat(player, -spent);
		state.busyUntil = world.getServer().getTicks() + 8;
		player.heal(PurgatoryConfig.FORGE_HEAL + spent * 0.16F);
		for (LivingEntity target : around(world, player, player.getPos(), PurgatoryConfig.FORGE_RADIUS)) {
			if (flameDamage(world, player, stack, target, PurgatoryConfig.FORGE_DAMAGE * multiplier(player)) && target.isAlive()) {
				addScorch(world, player, stack, target, 2);
				Strikes.knockback(world, player, stack, target, 0.5, target.getX() - player.getX(),
						target.getZ() - player.getZ());
			}
		}
		Vec3d p = player.getPos().add(0.0, 1.0, 0.0);
		for (int blade = 0; blade < 6; blade++) { // 둘레로 뻗어 나가는 불꽃 칼날 6자루
			double a = Math.PI * 2.0 * blade / 6.0;
			for (double r = 0.8; r <= PurgatoryConfig.FORGE_RADIUS; r += 0.5) {
				world.spawnParticles(ParticleTypes.FLAME, p.x + Math.cos(a) * r, p.y + (r * 0.05), p.z + Math.sin(a) * r, 1, 0.03, 0.03, 0.03, 0.01);
				world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x + Math.cos(a + 0.2) * r, p.y, p.z + Math.sin(a + 0.2) * r, 1, 0.02, 0.02, 0.02, 0.0);
			}
		}
		world.spawnParticles(ParticleTypes.HEART, player.getX(), player.getBodyY(1.1), player.getZ(), 4, 0.4, 0.4, 0.4, 0.0);
		LegendFx.spiral(world, player.getPos(), 1.6, 3.4, 2.5, ParticleTypes.FLAME);
		LegendFx.spiral(world, player.getPos(), 1.0, 3.0, 3.0, ParticleTypes.SOUL_FIRE_FLAME);
		LegendFx.shockwave(world, player.getPos(), PurgatoryConfig.FORGE_RADIUS, 5, 0.25, ParticleTypes.FLAME, ParticleTypes.LAVA);
		HitFeel.shake(player, 1.0F);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_BEACON_POWER_SELECT, 1.0F, 0.6F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_FIRECHARGE_USE, 1.4F, 0.5F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.2F, 0.5F);
		send(player, PurgatoryAnim.FORGE);
		return true;
	}

	// ------------------------------------------------------------ 범위 도우미

	static List<LivingEntity> around(ServerWorld world, PlayerEntity owner, Vec3d center, double radius) {
		Box area = new Box(center, center).expand(radius, 1.6, radius).offset(0.0, 1.0, 0.0);
		return Targets.find(world, owner, area, false).stream()
				.filter(target -> ShearSkills.mayHit(owner, target)
						&& Math.hypot(target.getX() - center.x, target.getZ() - center.z) <= radius).toList();
	}

	/** from 에서 dir(수평 단위 벡터) 방향으로 length 만큼 뻗은 폭 2*halfWidth 의 띠 안의 대상 */
	static List<LivingEntity> lane(ServerWorld world, PlayerEntity owner, Vec3d from, Vec3d dir, double length, double halfWidth) {
		Vec3d end = from.add(dir.multiply(length));
		Box area = new Box(from, end).expand(halfWidth, 2.0, halfWidth);
		return Targets.find(world, owner, area, false).stream().filter(target -> {
			if (!ShearSkills.mayHit(owner, target)) {
				return false;
			}
			double rx = target.getX() - from.x;
			double rz = target.getZ() - from.z;
			double along = rx * dir.x + rz * dir.z;
			double side = Math.abs(rx * dir.z - rz * dir.x);
			return along >= -0.5 && along <= length + 0.5 && side <= halfWidth + target.getWidth() * 0.5;
		}).toList();
	}

	// ------------------------------------------------------------ 시험과 정리

	public static String zones() {
		return SCORCHES.size() + " scorches " + SHREDS.size() + " shreds " + DELAYED.size() + " delayed";
	}

	static void clearZones() {
		SCORCHES.clear();
		DELAYED.clear();
		for (LivingEntity target : SHREDDED.values()) {
			EntityAttributeInstance armor = target.getAttributeInstance(EntityAttributes.ARMOR);
			if (armor != null) {
				armor.removeModifier(SHRED_ID);
			}
		}
		SHREDS.clear();
		SHREDDED.clear();
		STATES.values().forEach(state -> {
			state.hitAt = -1;
			state.guardUntil = -1;
			state.busyUntil = 0;
			state.safeUntil = 0;
			state.emberUntil = 0;
			state.quenchUntil = 0;
			state.heat = 0;
			state.dirty = true;
			java.util.Arrays.fill(state.ready, 0);
			EntityAttributeInstance knock = state.player.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
			if (knock != null) {
				knock.removeModifier(QUENCH_ID);
			}
		});
	}

	/** 예약된 베기를 바로 멈춘다. */
	static void cancel(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state != null && state.player == player) {
			state.hitAt = -1;
		}
	}

	static int cooldownLeft(PlayerEntity player, int index) {
		State state = STATES.get(player.getUuid());
		return state == null || state.player != player ? 0 : Math.max(0, state.ready[index] - now(player));
	}

	// ------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		for (Delayed delayed : List.copyOf(DELAYED)) {
			if (now >= delayed.at()) {
				DELAYED.remove(delayed);
				delayed.task().run();
			}
		}
		for (State state : List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
				STATES.remove(player.getUuid(), state);
				EntityAttributeInstance knock = player.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
				if (knock != null) {
					knock.removeModifier(QUENCH_ID);
				}
				toSelf(player, new PurgatoryStatePayload(0, 0, List.of(0, 0, 0, 0, 0, 0)));
				continue;
			}
			if (state.heat > 0 && now >= state.holdUntil && now >= state.nextCool && now >= state.quenchUntil) { // 천천히 식는다.
				state.nextCool = now + PurgatoryConfig.HEAT_COOL_EVERY;
				state.heat--;
				state.dirty = true;
				refresh(player);
			}
			if (state.quenchUntil > 0 && now >= state.quenchUntil) {
				state.quenchUntil = 0;
				EntityAttributeInstance knock = player.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
				if (knock != null) {
					knock.removeModifier(QUENCH_ID);
				}
			}
			boolean held = usable(player);
			if (held && !state.wasHeld) {
				state.dirty = true;
			}
			state.wasHeld = held;
			if (state.hitAt >= 0 && now >= state.hitAt) {
				state.hitAt = -1;
				if (held && player.getMainHandStack() == state.swingStack) {
					swing(world, state);
				}
			}
			if (held && state.heat >= PurgatoryConfig.HOT_HEAT && now % 6 == 0) { // 달아오른 칼날에서 불티가 날린다.
				Vec3d hand = player.getEyePos().add(player.getRotationVector().multiply(0.9)).add(0.0, -0.6, 0.0);
				world.spawnParticles(state.heat >= PurgatoryConfig.BLAZE_HEAT ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SMALL_FLAME,
						hand.x, hand.y, hand.z, 1, 0.25, 0.25, 0.25, 0.01);
			}
			if (state.dirty && held) {
				state.dirty = false;
				List<Integer> cooldowns = new ArrayList<>();
				for (int i = 0; i < 5; i++) {
					cooldowns.add(Math.max(0, state.ready[i] - now));
				}
				cooldowns.add(SkillCooldowns.remaining(player, FryingPanMod.PURGATORY_CLEAVER));
				toSelf(player, new PurgatoryStatePayload(state.heat, Math.max(0, state.emberUntil - now), cooldowns));
			}
		}
		for (Scorch scorch : List.copyOf(SCORCHES.values())) {
			LivingEntity target = scorch.target;
			if (target.isRemoved() || !target.isAlive() || now >= scorch.endAt
					|| !(target.getWorld() instanceof ServerWorld world)) {
				SCORCHES.remove(target.getUuid(), scorch);
				continue;
			}
			if (now >= scorch.nextAt) {
				scorch.nextAt = now + PurgatoryConfig.SCORCH_EVERY;
				float amount = scorch.stacks * (PurgatoryConfig.SCORCH_DAMAGE
						+ PurgatoryConfig.SCORCH_PER_LEVEL * KitchenEnchants.level(scorch.stack, KitchenEnchants.BLACK_FLAME));
				flameDamage(world, scorch.owner, scorch.stack, target, amount);
				world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, target.getX(), target.getBodyY(0.8), target.getZ(), 2, 0.2, 0.3, 0.2, 0.02);
			}
		}
		SHREDS.entrySet().removeIf(entry -> {
			LivingEntity target = SHREDDED.get(entry.getKey());
			if (target != null && !target.isRemoved() && target.isAlive() && now < entry.getValue()) {
				return false;
			}
			if (target != null) {
				EntityAttributeInstance armor = target.getAttributeInstance(EntityAttributes.ARMOR);
				if (armor != null) {
					armor.removeModifier(SHRED_ID);
				}
			}
			SHREDDED.remove(entry.getKey());
			return true;
		});
	}

	static void send(PlayerEntity player, int anim) {
		CustomPayload payload = new PurgatoryAnimPayload(player.getId(), anim);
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

	/** 심판이 끝나면 재사용 대기 표시를 새로 보낸다. */
	static void markDirty(PlayerEntity player) {
		state(player).dirty = true;
	}

	/** 심판에서 쓰려고: 온도를 모두 쓰고 그만큼을 돌려준다. */
	static int spendAllHeat(PlayerEntity player) {
		int heat = heat(player);
		addHeat(player, -heat);
		return heat;
	}

	/** 심판 중에는 다른 동작을 잠깐 막는다. */
	static void busy(PlayerEntity player, int ticks) {
		State state = state(player);
		state.busyUntil = Math.max(state.busyUntil, now(player) + ticks);
	}
}
