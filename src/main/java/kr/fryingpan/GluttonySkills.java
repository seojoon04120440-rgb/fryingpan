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
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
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
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * 포식의 은식기 세트. 허공에 떠 있는 은식기 6자루를 염동력으로 쏘고 거둔다.
 * 맞힐 때마다 포식 스택이 쌓여 피해와 흡혈이 커지고, 스택은 회수와 최후의 만찬에서 쓴다.
 */
public final class GluttonySkills {
	public static final int AEGIS = 0;
	public static final int BARRAGE = 1;
	public static final int VORTEX = 2;
	public static final int GUILLOTINE = 3;
	public static final int DEVOUR = 4;
	public static final int FINISH = 5;
	public static final String[] NAMES = { "aegis", "barrage", "vortex", "guillotine", "devour", "feast" };

	static final RegistryKey<DamageType> DEVOUR_DAMAGE =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("devour"));

	private static final class State {
		PlayerEntity player;
		int stacks;
		int holdUntil;
		int nextDecay;
		final List<Integer> flying = new ArrayList<>();
		int aegisUntil;
		int nextAegis;
		int swingReadyAt;
		int hitAt = -1;
		boolean alt;
		ItemStack swingStack;
		int busyUntil;
		boolean wasHeld;
		boolean dirty = true;
		final int[] ready = new int[5];
	}

	private static final class Bleed {
		LivingEntity target;
		PlayerEntity owner;
		ItemStack stack;
		int stacks;
		int endAt;
		int nextAt;
	}

	private static final class Vortex {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		Vec3d center;
		int endAt;
		int nextHit;
	}

	private record Delayed(int at, Runnable task) {
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final Map<UUID, Bleed> BLEEDS = new HashMap<>();
	private static final List<Vortex> VORTEXES = new ArrayList<>();
	private static final List<Delayed> DELAYED = new ArrayList<>();

	private GluttonySkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(GluttonySkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> clear());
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
				&& player.getMainHandStack().isOf(FryingPanMod.GLUTTONY_SILVERWARE);
	}

	private static int now(PlayerEntity player) {
		return player.getServer() == null ? 0 : player.getServer().getTicks();
	}

	// ------------------------------------------------------------ 포식 스택과 은식기

	public static int stacks(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player ? state.stacks : 0;
	}

	static int maxStacks(ItemStack stack) {
		return GluttonyConfig.MAX_STACK + GluttonyConfig.HUNGER_STACK_PER_LEVEL * KitchenEnchants.level(stack, KitchenEnchants.DEEP_HUNGER);
	}

	static void addStacks(PlayerEntity player, int amount) {
		State state = state(player);
		int cap = Math.max(state.stacks, maxStacks(player.getMainHandStack()));
		int next = MathHelper.clamp(state.stacks + amount, 0, cap);
		if (next != state.stacks) {
			state.stacks = next;
			state.dirty = true;
		}
		if (amount > 0) {
			state.holdUntil = now(player) + GluttonyConfig.STACK_HOLD;
			state.nextDecay = state.holdUntil + GluttonyConfig.STACK_DECAY;
		}
		refresh(player);
	}

	public static int ready(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state == null || state.player != player ? GluttonyConfig.UTENSILS : GluttonyConfig.UTENSILS - state.flying.size();
	}

	/** 은식기를 n자루 내보낸다. 실제로 내보낸 수를 돌려준다. */
	private static int spend(PlayerEntity player, int n) {
		State state = state(player);
		int recall = recallTicks(player.getMainHandStack());
		int sent = Math.min(n, GluttonyConfig.UTENSILS - state.flying.size());
		for (int i = 0; i < sent; i++) {
			state.flying.add(now(player) + recall + i * 2);
		}
		if (sent > 0) {
			state.dirty = true;
		}
		return sent;
	}

	private static void refill(PlayerEntity player) {
		State state = state(player);
		if (!state.flying.isEmpty()) {
			state.flying.clear();
			state.dirty = true;
		}
	}

	static int recallTicks(ItemStack stack) {
		return Math.max(12, GluttonyConfig.RECALL_TICKS - GluttonyConfig.RECALL_PER_LEVEL * KitchenEnchants.level(stack, KitchenEnchants.SWIFT_RECALL));
	}

	static float multiplier(PlayerEntity player) {
		return 1.0F + (float) (GluttonyConfig.STACK_DAMAGE * stacks(player));
	}

	static int lookOf(PlayerEntity player, ItemStack stack) {
		if (player.getServer() == null || player.getMainHandStack() != stack) {
			return SilverwareItem.PLAIN;
		}
		int stacks = stacks(player);
		return stacks >= 8 ? SilverwareItem.RAVENOUS : stacks >= 4 ? SilverwareItem.STARVED : SilverwareItem.PLAIN;
	}

	static void refresh(PlayerEntity player) {
		ItemStack held = player.getMainHandStack();
		if (held.isOf(FryingPanMod.GLUTTONY_SILVERWARE)) {
			SilverwareItem.setLook(held, lookOf(player, held));
		}
	}

	// ------------------------------------------------------------ 피해

	/** 방어구에 깎이는 피해 base 와 방어구를 무시하는 관통 피해 pierce 를 한 번 넣는다. 맞았으면 true */
	static boolean strike(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target, float base, float pierce) {
		float mult = multiplier(player);
		float edge = GluttonyConfig.EDGE_PER_LEVEL * KitchenEnchants.level(stack, KitchenEnchants.SILVER_EDGE);
		boolean hit = false;
		if (base > 0.0F) {
			target.timeUntilRegen = 0;
			hit = Strikes.hit(world, player, stack, target, base * mult + edge);
			if (!hit) {
				return false; // 방패에 막혔다.
			}
		}
		if (target.isAlive() && pierce > 0.0F) {
			Strikes.weapon = stack;
			hit |= ShearSkills.pierce(world, player, target, DEVOUR_DAMAGE, pierce * mult + edge * 0.5F);
			Strikes.weapon = null;
		}
		if (hit) {
			int full = maxStacks(stack);
			if (stacks(player) >= full && target.isAlive()) { // 가득 찬 포식은 한 번 더 꿰뚫는다.
				Strikes.weapon = stack;
				ShearSkills.pierce(world, player, target, DEVOUR_DAMAGE, GluttonyConfig.FULL_STACK_STAB);
				Strikes.weapon = null;
			}
			addStacks(player, 1);
			player.heal(GluttonyConfig.BASE_HEAL + GluttonyConfig.STACK_HEAL * stacks(player) * 0.5F);
			player.getHungerManager().add(1, 0.2F);
		}
		return hit;
	}

	static void addBleed(ServerWorld world, PlayerEntity owner, ItemStack stack, LivingEntity target, int amount) {
		int now = world.getServer().getTicks();
		Bleed bleed = BLEEDS.get(target.getUuid());
		if (bleed == null || bleed.target != target) {
			bleed = new Bleed();
			bleed.target = target;
			bleed.nextAt = now + GluttonyConfig.BLEED_EVERY;
			BLEEDS.put(target.getUuid(), bleed);
		}
		bleed.owner = owner;
		bleed.stack = stack;
		bleed.stacks = Math.min(GluttonyConfig.MAX_BLEED, bleed.stacks + amount);
		bleed.endAt = now + GluttonyConfig.BLEED_TICKS;
	}

	public static int bleeds(LivingEntity target) {
		Bleed bleed = BLEEDS.get(target.getUuid());
		return bleed != null && bleed.target == target ? bleed.stacks : 0;
	}

	/** 시선 방향으로 가장 가까운 대상 (좁은 부채꼴) */
	private static List<LivingEntity> sight(ServerWorld world, PlayerEntity player, double range, double angle) {
		Vec3d eye = player.getEyePos();
		return ShearSkills.front(world, player, range, angle).stream()
				.sorted(Comparator.comparingDouble(target -> target.squaredDistanceTo(eye))).toList();
	}

	private static void streak(ServerWorld world, Vec3d from, Vec3d to) {
		Vec3d way = to.subtract(from);
		double length = way.length();
		for (double d = 0.0; d <= length; d += 0.6) {
			Vec3d at = from.add(way.multiply(d / Math.max(length, 0.01)));
			world.spawnParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		}
		world.spawnParticles(ParticleTypes.WITCH, to.x, to.y, to.z, 4, 0.15, 0.15, 0.15, 0.0);
	}

	// ------------------------------------------------------------ 좌클릭: 은빛 만찬의 칼날

	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| GluttonyFeast.isActive(player)) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.swingReadyAt || now < state.busyUntil) {
			return;
		}
		state.swingReadyAt = now + GluttonyConfig.INTERVAL - 1;
		state.hitAt = now + GluttonyConfig.HIT_DELAY;
		state.swingStack = player.getMainHandStack();
		state.alt = !state.alt;
		send(player, state.alt ? GluttonyAnim.THROW_ALT : GluttonyAnim.THROW);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_THROW, 0.8F, 1.5F);
	}

	private static void throwKnife(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.swingStack;
		Vec3d eye = player.getEyePos();
		Vec3d hand = eye.add(player.getRotationVector().multiply(0.6)).add(0.0, -0.35, 0.0);
		if (spend(player, 1) == 0) { // 모두 나가 있으면 손에 쥔 채 찌른다.
			for (LivingEntity target : ShearSkills.front(world, player, GluttonyConfig.POKE_RANGE, 50.0)) {
				if (strike(world, player, stack, target, GluttonyConfig.POKE_DAMAGE, 0.0F) && target.isAlive()) {
					Strikes.knockback(world, player, stack, target, 0.3, target.getX() - player.getX(), target.getZ() - player.getZ());
				}
			}
			Vec3d tip = hand.add(player.getRotationVector().multiply(1.8));
			world.spawnParticles(ParticleTypes.SWEEP_ATTACK, tip.x, tip.y, tip.z, 1, 0.0, 0.0, 0.0, 0.0);
			return;
		}
		List<LivingEntity> targets = sight(world, player, GluttonyConfig.KNIFE_RANGE, 5.0);
		Vec3d end = eye.add(player.getRotationVector().multiply(GluttonyConfig.KNIFE_RANGE));
		if (!targets.isEmpty()) {
			LivingEntity target = targets.get(0);
			end = target.getBoundingBox().getCenter();
			if (strike(world, player, stack, target, GluttonyConfig.KNIFE_DAMAGE, GluttonyConfig.KNIFE_PIERCE) && target.isAlive()) {
				addBleed(world, player, stack, target, 1);
				world.spawnParticles(ParticleTypes.CRIT, end.x, end.y, end.z, 8, 0.2, 0.3, 0.2, 0.2);
				ShearSkills.play(world, end, SoundEvents.BLOCK_CHAIN_BREAK, 0.8F, 1.6F);
				HitFeel.shake(player, 0.7F);
			}
		}
		streak(world, hand, end);
		ShearSkills.play(world, hand, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.6F, 1.8F);
	}

	// ------------------------------------------------------------ 우클릭: 만찬의 포크 결박

	static boolean fork(ServerWorld world, PlayerEntity player) {
		if (!usable(player) || GluttonyFeast.isActive(player) || player.hasVehicle()) {
			return false;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		ItemStack stack = player.getMainHandStack();
		if (now < state.busyUntil || player.getItemCooldownManager().isCoolingDown(stack)) {
			return false;
		}
		if (spend(player, 1) == 0) {
			player.sendMessage(Text.translatable("message.fryingpan.gluttony_empty").formatted(Formatting.GRAY), true);
			return false;
		}
		player.getItemCooldownManager().set(stack, GluttonyConfig.FORK_COOLDOWN);
		send(player, GluttonyAnim.FORK);
		Vec3d eye = player.getEyePos();
		Vec3d hand = eye.add(player.getRotationVector().multiply(0.6)).add(0.0, -0.35, 0.0);
		Vec3d end = eye.add(player.getRotationVector().multiply(GluttonyConfig.FORK_RANGE));
		List<LivingEntity> targets = sight(world, player, GluttonyConfig.FORK_RANGE, 6.0);
		if (!targets.isEmpty()) {
			LivingEntity target = targets.get(0);
			end = target.getBoundingBox().getCenter();
			if (strike(world, player, stack, target, GluttonyConfig.FORK_DAMAGE, 1.5F) && target.isAlive()) {
				Strikes.knockback(world, player, stack, target, GluttonyConfig.FORK_KNOCK, target.getX() - player.getX(),
						target.getZ() - player.getZ());
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, GluttonyConfig.FORK_BIND, 4, false, true, true));
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, GluttonyConfig.FORK_BIND, 1, false, true, false));
				PurgatorySkills.shred(world, target);
				world.spawnParticles(ParticleTypes.ENCHANTED_HIT, end.x, end.y, end.z, 16, 0.3, 0.4, 0.3, 0.3);
			}
		}
		streak(world, hand, end);
		ShearSkills.play(world, hand, SoundEvents.ITEM_TRIDENT_THROW, 1.0F, 0.8F);
		ShearSkills.play(world, end, SoundEvents.BLOCK_ANVIL_LAND, 0.6F, 1.4F);
		return true;
	}

	// ------------------------------------------------------------ 전용 키 스킬 5개 (전설 무기 공용 키 슬롯)

	static void skill(PlayerEntity player, int index) {
		if (index == FINISH) {
			GluttonyFeast.tryStart(player);
			return;
		}
		if (index < 0 || index > DEVOUR || !(player.getWorld() instanceof ServerWorld world) || !usable(player)
				|| GluttonyFeast.isActive(player) || TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.busyUntil) {
			return;
		}
		int left = state.ready[index] - now;
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.gluttony_wait",
					Text.translatable("skill.fryingpan.gluttony_" + NAMES[index]), (left + 19) / 20).formatted(Formatting.GRAY), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		boolean done = switch (index) {
			case AEGIS -> aegis(world, player, state, stack);
			case BARRAGE -> barrage(world, player, state, stack);
			case VORTEX -> vortex(world, player, state, stack);
			case GUILLOTINE -> guillotine(world, player, state, stack);
			default -> devour(world, player, state, stack);
		};
		if (!done) {
			return;
		}
		int cooldown = GluttonyConfig.COOLDOWN[index];
		if (index == DEVOUR) {
			cooldown -= GluttonyConfig.RECALL_PER_LEVEL * 3 * KitchenEnchants.level(stack, KitchenEnchants.SWIFT_RECALL);
		}
		state.ready[index] = now + cooldown;
		state.dirty = true;
		refresh(player);
	}

	/** 스킬 1: 은빛 원탁의 장벽. 식기를 둘레에 고속으로 돌려 닿는 적을 베고 받는 피해를 줄인다. */
	private static boolean aegis(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		int now = world.getServer().getTicks();
		state.aegisUntil = now + GluttonyConfig.AEGIS_TICKS;
		state.nextAegis = now + 2;
		state.busyUntil = now + 8;
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, GluttonyConfig.AEGIS_TICKS, 1, false, true, true));
		state.dirty = true;
		send(player, GluttonyAnim.AEGIS);
		LegendFx.shockwave(world, player.getPos(), 4.0, 5, 0.2, ParticleTypes.END_ROD, ParticleTypes.WITCH);
		LegendFx.spiral(world, player.getPos(), 1.5, 3.2, 2.0, ParticleTypes.END_ROD);
		LegendFx.burst(world, player.getPos().add(0.0, 1.0, 0.0), 24, 0.3, ParticleTypes.END_ROD);
		HitFeel.shake(player, 0.8F);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 1.4F, 0.6F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_ARMOR_EQUIP_IRON, 1.0F, 1.4F);
		player.sendMessage(Text.translatable("message.fryingpan.gluttony_aegis").formatted(Formatting.GRAY, Formatting.BOLD), true);
		return true;
	}

	private static void aegisTick(ServerWorld world, State state, int now) {
		PlayerEntity player = state.player;
		ItemStack stack = player.getMainHandStack();
		double spin = now * 0.5;
		for (int i = 0; i < 6; i++) {
			double a = spin + Math.PI * 2.0 * i / 6.0;
			world.spawnParticles(ParticleTypes.END_ROD, player.getX() + Math.cos(a) * 2.2, player.getBodyY(0.55) + 0.1 * Math.sin(a * 2.0),
					player.getZ() + Math.sin(a) * 2.2, 1, 0.0, 0.0, 0.0, 0.0);
			world.spawnParticles(ParticleTypes.ENCHANTED_HIT, player.getX() + Math.cos(a + 0.4) * 2.8, player.getBodyY(0.4),
					player.getZ() + Math.sin(a + 0.4) * 2.8, 1, 0.0, 0.0, 0.0, 0.0);
		}
		if (now < state.nextAegis) {
			return;
		}
		state.nextAegis = now + GluttonyConfig.AEGIS_EVERY;
		for (LivingEntity target : PurgatorySkills.around(world, player, player.getPos(), GluttonyConfig.AEGIS_RADIUS)) {
			target.timeUntilRegen = 0;
			if (strike(world, player, stack, target, 0.0F, GluttonyConfig.AEGIS_DAMAGE) && target.isAlive()) {
				Vec3d away = target.getPos().subtract(player.getPos());
				Strikes.knockback(world, player, stack, target, 0.25, away.x, away.z);
				world.spawnParticles(ParticleTypes.CRIT, target.getX(), target.getBodyY(0.6), target.getZ(), 3, 0.2, 0.3, 0.2, 0.1);
			}
		}
	}

	/** 스킬 2: 육식 만찬의 일제 사격. 남은 식기를 모두 앞의 적에게 연달아 꽂는다. */
	private static boolean barrage(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		int sent = spend(player, GluttonyConfig.UTENSILS);
		if (sent == 0) {
			player.sendMessage(Text.translatable("message.fryingpan.gluttony_empty").formatted(Formatting.GRAY), true);
			return false;
		}
		int now = world.getServer().getTicks();
		state.busyUntil = now + sent * 2 + 4;
		List<LivingEntity> targets = sight(world, player, GluttonyConfig.BARRAGE_RANGE, 28.0);
		Vec3d dir = player.getRotationVector();
		for (int i = 0; i < sent; i++) {
			int index = i;
			DELAYED.add(new Delayed(now + 1 + i * 2, () -> {
				if (!usable(player) || player.getWorld() != world) {
					return;
				}
				Vec3d hand = player.getEyePos().add(dir.multiply(0.6)).add(Math.cos(index * 1.1) * 0.7, -0.3 + Math.sin(index * 1.1) * 0.4,
						Math.sin(index * 1.1) * 0.7);
				Vec3d end = player.getEyePos().add(dir.multiply(GluttonyConfig.BARRAGE_RANGE));
				if (!targets.isEmpty()) {
					LivingEntity target = targets.get(index % targets.size());
					if (target.isAlive()) {
						end = target.getBoundingBox().getCenter();
						if (strike(world, player, stack, target, GluttonyConfig.BARRAGE_DAMAGE, GluttonyConfig.BARRAGE_PIERCE) && target.isAlive()) {
							addBleed(world, player, stack, target, GluttonyConfig.BARRAGE_BLEED / 3 + 1);
							world.spawnParticles(ParticleTypes.CRIT, end.x, end.y, end.z, 6, 0.2, 0.3, 0.2, 0.2);
							world.spawnParticles(ParticleTypes.DAMAGE_INDICATOR, end.x, end.y, end.z, 2, 0.2, 0.3, 0.2, 0.0);
						}
					}
				}
				streak(world, hand, end);
				ShearSkills.play(world, hand, SoundEvents.ITEM_TRIDENT_THROW, 0.7F, 1.2F + index * 0.08F);
			}));
		}
		LegendFx.crescent(world, player.getEyePos().add(dir.multiply(1.0)), dir, 1.8, -75.0, 75.0, 0.0, 18, ParticleTypes.END_ROD, ParticleTypes.WITCH);
		LegendFx.burst(world, player.getEyePos().add(dir.multiply(1.2)), 20, 0.4, ParticleTypes.END_ROD);
		send(player, GluttonyAnim.BARRAGE);
		player.sendMessage(Text.translatable("message.fryingpan.gluttony_barrage").formatted(Formatting.GRAY, Formatting.BOLD), true);
		return true;
	}

	/** 스킬 3: 폭식의 회전 소용돌이. 앞쪽에 식기를 소용돌이로 돌려 적을 끌어당겨 갈아낸다. */
	private static boolean vortex(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		int now = world.getServer().getTicks();
		state.busyUntil = now + 8;
		Vortex vortex = new Vortex();
		vortex.owner = player;
		vortex.world = world;
		vortex.stack = stack;
		vortex.center = player.getPos().add(Vec3d.fromPolar(0.0F, player.getYaw()).multiply(GluttonyConfig.VORTEX_DISTANCE));
		vortex.endAt = now + GluttonyConfig.VORTEX_TICKS;
		vortex.nextHit = now + GluttonyConfig.VORTEX_EVERY;
		VORTEXES.add(vortex);
		LegendFx.shockwave(world, vortex.center, GluttonyConfig.VORTEX_RADIUS, 5, 0.2, ParticleTypes.WITCH, ParticleTypes.END_ROD);
		LegendFx.pillar(world, vortex.center, 5.0, 0.5, ParticleTypes.END_ROD, ParticleTypes.WITCH);
		HitFeel.shake(player, 0.8F);
		send(player, GluttonyAnim.VORTEX);
		ShearSkills.play(world, vortex.center, SoundEvents.ENTITY_EVOKER_CAST_SPELL, 1.4F, 0.6F);
		ShearSkills.play(world, vortex.center, SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, 1.2F, 0.5F);
		return true;
	}

	private static void vortexTick(Vortex vortex, int now) {
		ServerWorld world = vortex.world;
		PlayerEntity owner = vortex.owner;
		Vec3d c = vortex.center;
		double spin = now * 0.45;
		for (int i = 0; i < 10; i++) { // 위로 갈수록 좁아지는 식기의 소용돌이
			double t = i / 10.0;
			double a = spin + t * Math.PI * 3.0;
			double r = GluttonyConfig.VORTEX_RADIUS * (1.0 - t * 0.7) * 0.55;
			world.spawnParticles(ParticleTypes.END_ROD, c.x + Math.cos(a) * r, c.y + 0.2 + t * 2.6, c.z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
			if (i % 3 == 0) {
				world.spawnParticles(ParticleTypes.WITCH, c.x + Math.cos(a + 3.0) * r, c.y + 0.4 + t * 2.4, c.z + Math.sin(a + 3.0) * r, 1, 0.0, 0.0, 0.0, 0.0);
			}
		}
		boolean pulse = now >= vortex.nextHit;
		if (pulse) {
			vortex.nextHit = now + GluttonyConfig.VORTEX_EVERY;
		}
		int fed = 0;
		for (LivingEntity target : PurgatorySkills.around(world, owner, c, GluttonyConfig.VORTEX_RADIUS)) {
			Vec3d pull = c.subtract(target.getPos());
			double flat = Math.hypot(pull.x, pull.z);
			if (flat > 0.6) { // 중앙으로 끌려 든다.
				Vec3d v = target.getVelocity();
				double speed = Math.min(0.55, flat * 0.25);
				target.setVelocity(v.x * 0.4 + pull.x / flat * speed, Math.max(v.y, 0.0), v.z * 0.4 + pull.z / flat * speed);
				target.velocityModified = true;
			}
			if (pulse) {
				target.timeUntilRegen = 0;
				if (strike(world, owner, vortex.stack, target, 0.0F, GluttonyConfig.VORTEX_DAMAGE) && target.isAlive()) {
					addBleed(world, owner, vortex.stack, target, 1);
					fed++;
				}
			}
		}
		if (fed > 0) {
			addStacks(owner, Math.min(4, fed * 2)); // 다단 절단으로 포식 스택을 한꺼번에 삼킨다.
			ShearSkills.play(world, c, SoundEvents.BLOCK_CHAIN_BREAK, 0.8F, 0.8F);
		}
	}

	/** 스킬 4: 연회장의 사형 선고. 적 머리 위에 거대한 칼날과 스푼을 소환해 내리꽂는다. */
	private static boolean guillotine(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		int now = world.getServer().getTicks();
		state.busyUntil = now + GluttonyConfig.GUILLOTINE_DELAY + 4;
		List<LivingEntity> targets = sight(world, player, GluttonyConfig.GUILLOTINE_RANGE, 32.0);
		Vec3d at = targets.isEmpty() ? player.getPos().add(Vec3d.fromPolar(0.0F, player.getYaw()).multiply(8.0)) : targets.get(0).getPos();
		Vec3d spot = new Vec3d(at.x, at.y, at.z);
		send(player, GluttonyAnim.GUILLOTINE);
		ShearSkills.play(world, spot, SoundEvents.ENTITY_EVOKER_PREPARE_ATTACK, 1.4F, 0.6F);
		for (int i = 0; i < GluttonyConfig.GUILLOTINE_DELAY; i++) { // 머리 위에서 칼날이 내려오는 예고
			int step = i;
			DELAYED.add(new Delayed(now + i, () -> {
				double drop = 7.0 * (1.0 - step / (double) GluttonyConfig.GUILLOTINE_DELAY);
				for (int k = 0; k < 14; k++) {
					double a = Math.PI * 2.0 * k / 14.0;
					world.spawnParticles(ParticleTypes.END_ROD, spot.x + Math.cos(a) * GluttonyConfig.GUILLOTINE_RADIUS, spot.y + 0.1, spot.z + Math.sin(a) * GluttonyConfig.GUILLOTINE_RADIUS, 1, 0.0, 0.0, 0.0, 0.0);
				}
				for (double dy = 0.0; dy < 3.0; dy += 0.6) {
					world.spawnParticles(ParticleTypes.END_ROD, spot.x, spot.y + drop + dy, spot.z, 1, 0.05, 0.0, 0.05, 0.0);
				}
				world.spawnParticles(ParticleTypes.WITCH, spot.x, spot.y + drop + 0.5, spot.z, 2, 0.3, 0.1, 0.3, 0.0);
			}));
		}
		DELAYED.add(new Delayed(now + GluttonyConfig.GUILLOTINE_DELAY, () -> {
			if (!player.isAlive() || player.getWorld() != world) {
				return;
			}
			float damage = GluttonyConfig.GUILLOTINE_DAMAGE + GluttonyConfig.HOST_BONUS * KitchenEnchants.level(stack, KitchenEnchants.BANQUET_HOST) / 3.0F;
			for (LivingEntity target : PurgatorySkills.around(world, player, spot, GluttonyConfig.GUILLOTINE_RADIUS)) {
				Stuns.free(target);
				if (strike(world, player, stack, target, damage * 0.6F, damage * 0.4F) && target.isAlive()) {
					Stuns.stun(world, target, GluttonyConfig.GUILLOTINE_STUN);
					addBleed(world, player, stack, target, 2);
				}
			}
			LegendFx.pillar(world, spot, 10.0, 0.9, ParticleTypes.END_ROD, ParticleTypes.WITCH);
			LegendFx.shockwave(world, spot, GluttonyConfig.GUILLOTINE_RADIUS * 1.8, 6, 0.2, ParticleTypes.END_ROD, ParticleTypes.CRIT);
			LegendFx.burst(world, spot.add(0.0, 0.8, 0.0), 50, 0.5, ParticleTypes.END_ROD);
			LegendFx.slam(world, spot, 1.1F);
			world.spawnParticles(ParticleTypes.EXPLOSION, spot.x, spot.y + 0.3, spot.z, 2, 0.8, 0.1, 0.8, 0.0);
			world.spawnParticles(ParticleTypes.CRIT, spot.x, spot.y + 0.5, spot.z, 30, 1.2, 0.5, 1.2, 0.4);
			world.spawnParticles(ParticleTypes.WITCH, spot.x, spot.y + 0.5, spot.z, 20, 1.4, 0.4, 1.4, 0.2);
			ShearSkills.play(world, spot, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.0F, 1.4F);
			ShearSkills.play(world, spot, SoundEvents.BLOCK_ANVIL_LAND, 1.4F, 0.6F);
			ShearSkills.play(world, spot, SoundEvents.ENTITY_EVOKER_FANGS_ATTACK, 1.2F, 0.8F);
			HitFeel.shake(player, 1.4F);
		}));
		return true;
	}

	/** 스킬 5: 식기 회수와 영혼 탐식. 길 위의 적을 되감아 끌어당기고 쌓인 포식 스택을 체력으로 바꾼다. */
	private static boolean devour(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		int now = world.getServer().getTicks();
		state.busyUntil = now + 8;
		Vec3d from = player.getPos();
		Vec3d dir = Vec3d.fromPolar(0.0F, player.getYaw());
		int spent = Math.min(state.stacks, GluttonyConfig.DEVOUR_STACKS);
		int caught = 0;
		for (LivingEntity target : PurgatorySkills.lane(world, player, from, dir, GluttonyConfig.DEVOUR_RANGE, GluttonyConfig.DEVOUR_WIDTH)) {
			target.timeUntilRegen = 0;
			if (strike(world, player, stack, target, GluttonyConfig.DEVOUR_DAMAGE * 0.5F, GluttonyConfig.DEVOUR_DAMAGE * 0.5F) && target.isAlive()) {
				Vec3d back = from.subtract(target.getPos());
				double flat = Math.max(Math.hypot(back.x, back.z), 0.01);
				target.setVelocity(back.x / flat * 1.1, 0.25, back.z / flat * 1.1);
				target.velocityModified = true;
				addBleed(world, player, stack, target, 2);
				caught++;
			}
		}
		spent = Math.min(spent, stacks(player));
		addStacks(player, -spent);
		float heal = GluttonyConfig.DEVOUR_HEAL + spent * GluttonyConfig.DEVOUR_HEAL_PER_STACK;
		player.heal(heal);
		refill(player);
		for (double d = 0.5; d <= GluttonyConfig.DEVOUR_RANGE; d += 0.7) { // 끌려오는 식기의 궤적
			Vec3d at = from.add(dir.multiply(d));
			world.spawnParticles(ParticleTypes.END_ROD, at.x, at.y + 1.0, at.z, 1, 0.3, 0.4, 0.3, 0.02);
			if (spent > 0) {
				world.spawnParticles(ParticleTypes.WITCH, at.x, at.y + 1.0, at.z, 1, 0.3, 0.4, 0.3, 0.0);
			}
		}
		world.spawnParticles(ParticleTypes.HEART, player.getX(), player.getBodyY(1.1), player.getZ(), Math.min(6, 1 + spent), 0.4, 0.4, 0.4, 0.0);
		LegendFx.spiral(world, from, 1.4, 3.2, 3.0, ParticleTypes.WITCH);
		LegendFx.shockwave(world, from, 3.5, 4, 0.2, ParticleTypes.WITCH, ParticleTypes.END_ROD);
		ShearSkills.play(world, from, SoundEvents.ITEM_TRIDENT_RETURN, 1.2F, 0.8F);
		ShearSkills.play(world, from, SoundEvents.ENTITY_PLAYER_BURP, 0.8F, 0.7F);
		send(player, GluttonyAnim.DEVOUR);
		if (caught > 0) {
			HitFeel.shake(player, 0.9F);
		}
		return true;
	}

	// ------------------------------------------------------------ 시험과 정리

	public static String zones() {
		return BLEEDS.size() + " bleeds " + VORTEXES.size() + " vortexes " + DELAYED.size() + " delayed";
	}

	static void clear() {
		BLEEDS.clear();
		VORTEXES.clear();
		DELAYED.clear();
		STATES.values().forEach(state -> {
			state.hitAt = -1;
			state.busyUntil = 0;
			state.aegisUntil = 0;
			state.stacks = 0;
			state.flying.clear();
			state.dirty = true;
			java.util.Arrays.fill(state.ready, 0);
		});
	}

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

	public static boolean aegisOn(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player && now(player) < state.aegisUntil;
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
		for (Vortex vortex : List.copyOf(VORTEXES)) {
			if (now >= vortex.endAt || vortex.owner.isRemoved() || vortex.owner.getWorld() != vortex.world) {
				VORTEXES.remove(vortex);
			} else {
				vortexTick(vortex, now);
			}
		}
		for (State state : List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
				STATES.remove(player.getUuid(), state);
				toSelf(player, new GluttonyStatePayload(0, GluttonyConfig.UTENSILS, 0, List.of(0, 0, 0, 0, 0, 0)));
				continue;
			}
			if (state.stacks > 0 && now >= state.holdUntil && now >= state.nextDecay) { // 천천히 줄어든다.
				state.nextDecay = now + GluttonyConfig.STACK_DECAY;
				state.stacks--;
				state.dirty = true;
				refresh(player);
			}
			if (state.flying.removeIf(back -> now >= back)) { // 돌아온 은식기
				state.dirty = true;
			}
			boolean held = usable(player);
			if (held && !state.wasHeld) {
				state.dirty = true;
			}
			state.wasHeld = held;
			if (state.hitAt >= 0 && now >= state.hitAt) {
				state.hitAt = -1;
				if (held && player.getMainHandStack() == state.swingStack) {
					throwKnife(world, state);
				}
			}
			if (now < state.aegisUntil) {
				aegisTick(world, state, now);
			} else if (state.aegisUntil > 0) {
				state.aegisUntil = 0;
				state.dirty = true;
			}
			if (held && now % 3 == 0 && now >= state.aegisUntil) { // 곁에 떠 있는 은식기: 남은 수만큼 보인다.
				int ready = GluttonyConfig.UTENSILS - state.flying.size();
				for (int i = 0; i < ready; i++) {
					double a = now * 0.12 + Math.PI * 2.0 * i / GluttonyConfig.UTENSILS;
					world.spawnParticles(state.stacks >= 4 && i % 2 == 0 ? ParticleTypes.WITCH : ParticleTypes.END_ROD,
							player.getX() + Math.cos(a) * 1.25, player.getBodyY(0.75) + 0.18 * Math.sin(a * 2.0 + now * 0.1),
							player.getZ() + Math.sin(a) * 1.25, 1, 0.0, 0.0, 0.0, 0.0);
				}
			}
			if (state.dirty && held) {
				state.dirty = false;
				List<Integer> cooldowns = new ArrayList<>();
				for (int i = 0; i < 5; i++) {
					cooldowns.add(Math.max(0, state.ready[i] - now));
				}
				cooldowns.add(SkillCooldowns.remaining(player, FryingPanMod.GLUTTONY_SILVERWARE));
				toSelf(player, new GluttonyStatePayload(state.stacks, GluttonyConfig.UTENSILS - state.flying.size(),
						Math.max(0, state.aegisUntil - now), cooldowns));
			}
		}
		for (Bleed bleed : List.copyOf(BLEEDS.values())) {
			LivingEntity target = bleed.target;
			if (target.isRemoved() || !target.isAlive() || now >= bleed.endAt || !(target.getWorld() instanceof ServerWorld world)) {
				BLEEDS.remove(target.getUuid(), bleed);
				continue;
			}
			if (now >= bleed.nextAt) {
				bleed.nextAt = now + GluttonyConfig.BLEED_EVERY;
				Strikes.weapon = bleed.stack;
				ShearSkills.pierce(world, bleed.owner, target, DEVOUR_DAMAGE, bleed.stacks * GluttonyConfig.BLEED_DAMAGE);
				Strikes.weapon = null;
				world.spawnParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getBodyY(0.7), target.getZ(), 1, 0.2, 0.3, 0.2, 0.0);
			}
		}
	}

	static void send(PlayerEntity player, int anim) {
		CustomPayload payload = new GluttonyAnimPayload(player.getId(), anim);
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

	static void markDirty(PlayerEntity player) {
		state(player).dirty = true;
	}

	/** 만찬에서 쓰려고: 스택을 모두 쓴다. */
	static int spendAllStacks(PlayerEntity player) {
		int stacks = stacks(player);
		addStacks(player, -stacks);
		return stacks;
	}

	static void refillAll(PlayerEntity player) {
		refill(player);
	}

	static void busy(PlayerEntity player, int ticks) {
		State state = state(player);
		state.busyUntil = Math.max(state.busyUntil, now(player) + ticks);
	}
}
