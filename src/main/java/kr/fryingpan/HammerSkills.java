package kr.fryingpan;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ShieldItem;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.EntityTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** 육망치 2연타, 지진 스매시, 100톤 다짐 러시, 돼지에게서 나오는 생돈까스 */
public final class HammerSkills {
	static final RegistryKey<DamageType> TRUE_HIT = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("tenderize"));
	static final RegistryKey<DamageType> MINCE = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("mince"));
	private static final ParticleEffect RED = new DustParticleEffect(0xFF2A14, 1.2F);

	private static final class State {
		PlayerEntity player;
		int step;
		boolean pending;     // 휘두른 망치가 아직 맞지 않음
		int quakeAt = -1;
		int rushFrom = -1;
		int rushReadyAt;
		ItemStack weapon;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private HammerSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(HammerSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> STATES.clear());
		// 육망치를 들고 돼지를 잡으면 두드린 생돈까스가 더 나온다.
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity.getType() == EntityType.PIG && !entity.isBaby() && entity.getWorld() instanceof ServerWorld world
					&& source.getAttacker() instanceof PlayerEntity player
					&& player.getMainHandStack().isOf(FryingPanMod.MEAT_TENDERIZER)) {
				int looting = KitchenEnchants.level(player.getMainHandStack(), Enchantments.LOOTING);
				ItemStack cutlet = new ItemStack(FryingPanMod.RAW_PORK_CUTLET, 1 + world.random.nextInt(looting + 1));
				world.spawnEntity(new ItemEntity(world, entity.getX(), entity.getY() + 0.5, entity.getZ(), cutlet));
			}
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

	public static boolean isRushing(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player && state.rushFrom >= 0;
	}

	private static boolean usable(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && !Stuns.isStunned(player)
				&& player.getMainHandStack().isOf(FryingPanMod.MEAT_TENDERIZER);
	}

	/** 클라이언트가 망치를 휘둘렀다고 알려 왔다. 바로 뒤에 공격 패킷이 온다. */
	static void swing(PlayerEntity player, int step) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || isRushing(player)
				|| player.isUsingItem() || step < 0 || step > 1) {
			return;
		}
		State state = state(player);
		state.step = step;
		state.pending = true;
		send(player, HammerAnim.SMASH + step, false); // 본인 화면은 이미 재생 중
		play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.6F, step == 0 ? 0.6F : 0.8F);
	}

	/** 갑옷이나 방패를 가졌거나, 뼈·갑각을 가진 대상 */
	private static boolean crunchy(LivingEntity target) {
		EntityType<?> type = target.getType();
		return target.getArmor() > 0 || shield(target.getMainHandStack()) || shield(target.getOffHandStack())
				|| type.isIn(EntityTypeTags.SKELETONS) || type.isIn(EntityTypeTags.ARTHROPOD) || type == EntityType.IRON_GOLEM;
	}

	private static boolean shield(ItemStack stack) {
		return stack.getItem() instanceof ShieldItem || stack.isOf(FryingPanMod.FRYING_PAN);
	}

	private static boolean mayHit(PlayerEntity player, LivingEntity target) {
		return !player.isTeammate(target)
				&& (!(target instanceof PlayerEntity other) || player.shouldDamagePlayer(other));
	}

	private static boolean hurt(ServerWorld world, PlayerEntity player, LivingEntity target, RegistryKey<DamageType> type,
			float amount) {
		DamageSource source = new DamageSource(
				world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(type), player);
		target.timeUntilRegen = 0;
		return target.damage(world, source, amount);
	}

	private static float trueDamage(ItemStack stack) {
		return HammerConfig.TRUE_DAMAGE
				+ HammerConfig.MASTER_DAMAGE * KitchenEnchants.level(stack, KitchenEnchants.TENDER_MASTER);
	}

	private static int stackTicks(ItemStack stack) {
		return HammerConfig.STACK_TICKS
				+ HammerConfig.MASTER_TICKS * KitchenEnchants.level(stack, KitchenEnchants.TENDER_MASTER);
	}

	/** 방패를 올려 막는 상대에게도 고정 피해는 들어간다. (막히면 postHit 이 불리지 않는다) */
	public static void beforeAttack(PlayerEntity player, Entity target) {
		if (player.getWorld() instanceof ServerWorld world && player.getMainHandStack().isOf(FryingPanMod.MEAT_TENDERIZER)
				&& target instanceof LivingEntity living && living.isBlocking() && mayHit(player, living)) {
			hurt(world, player, living, TRUE_HIT, trueDamage(player.getMainHandStack()));
			living.timeUntilRegen = 0;
		}
	}

	static void onMeleeHit(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target) {
		State state = state(player);
		boolean second = state.pending && state.step == 1;
		state.pending = false;
		float heavy = HammerConfig.HEAVY_DAMAGE * KitchenEnchants.level(stack, KitchenEnchants.HEAVY_HEAD);
		if (target.isAlive() && heavy > 0.0F) {
			hurt(world, player, target, MINCE, heavy);
		}
		if (target.isAlive() && !target.isBlocking() && crunchy(target)) { // 방패 중이면 beforeAttack 에서 이미 줬다.
			hurt(world, player, target, TRUE_HIT, trueDamage(stack));
		}
		Tenderize.add(world, target, second ? 2 : 1, stackTicks(stack));
		Vec3d at = target.getBoundingBox().getCenter();
		ring(world, at, 0.8, 16);
		play(world, at, SoundEvents.BLOCK_MUD_BREAK, 1.5F, 0.6F);
		play(world, at, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 1.0F, 0.6F);
		if (second && target.isAlive()) { // 바닥으로 짓누르며 경직
			target.setVelocity(0.0, -0.8, 0.0);
			target.velocityModified = true;
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, HammerConfig.STAGGER_TICKS, 6));
			ring(world, target.getPos().add(0.0, 0.1, 0.0), 1.5, 28);
			debris(world, target.getPos(), 20);
			play(world, at, SoundEvents.BLOCK_ANVIL_LAND, 0.5F, 0.7F);
		}
	}

	static void chargeTick(ServerWorld world, PlayerEntity player, int elapsed) {
		if (elapsed < HammerConfig.CHARGE_TICKS) {
			return;
		}
		if (elapsed == HammerConfig.CHARGE_TICKS) {
			play(world, player.getPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 1.4F, 0.6F);
			play(world, player.getPos(), SoundEvents.BLOCK_ANVIL_PLACE, 0.5F, 1.4F);
		}
		if (elapsed % 3 == 0) {
			world.spawnParticles(RED, player.getX(), player.getY() + 2.5, player.getZ(), 5, 0.25, 0.2, 0.25, 0.0);
		}
	}

	static void quake(ServerWorld world, PlayerEntity player, ItemStack stack) {
		if (!usable(player) || TongsSkills.isHeld(player) || player.getItemCooldownManager().isCoolingDown(stack)) {
			return;
		}
		player.getItemCooldownManager().set(stack, HammerConfig.QUAKE_COOLDOWN);
		State state = state(player);
		state.quakeAt = world.getServer().getTicks() + HammerConfig.QUAKE_DELAY;
		state.weapon = stack;
		send(player, HammerAnim.QUAKE, true);
	}

	private static void impact(ServerWorld world, PlayerEntity player, ItemStack stack) {
		int quake = KitchenEnchants.level(stack, KitchenEnchants.EARTHQUAKE);
		double line = HammerConfig.QUAKE_LINE + HammerConfig.EARTHQUAKE_LINE * quake;
		double radius = HammerConfig.QUAKE_RADIUS + HammerConfig.EARTHQUAKE_RADIUS * quake;
		float damage = HammerConfig.QUAKE_DAMAGE
				+ HammerConfig.HEAVY_DAMAGE * KitchenEnchants.level(stack, KitchenEnchants.HEAVY_HEAD);
		Vec3d forward = Vec3d.fromPolar(0.0F, player.getYaw());
		Box area = player.getBoundingBox().expand(line + 1.0);
		for (LivingEntity target : Targets.find(world, player, area, true)) {
			Vec3d to = target.getPos().subtract(player.getPos());
			double along = to.x * forward.x + to.z * forward.z;
			double aside = Math.abs(to.x * forward.z - to.z * forward.x);
			double reach = target.getWidth() / 2.0;
			boolean inLine = along >= 0.0 && along <= line + reach && aside <= HammerConfig.QUAKE_HALF_WIDTH + reach;
			boolean inCircle = Math.sqrt(to.x * to.x + to.z * to.z) <= radius + reach;
			if (!mayHit(player, target) || (!inLine && !inCircle) || Math.abs(to.y) > 2.5) {
				continue;
			}
			if (target.isUsingItem()) { // 가드를 먼저 부순다.
				if (target instanceof PlayerEntity other) {
					other.getItemCooldownManager().set(target.getActiveItem(), HammerConfig.GUARD_BREAK_TICKS);
				}
				target.stopUsingItem();
				play(world, target.getPos(), SoundEvents.ITEM_SHIELD_BREAK, 0.9F, 0.9F);
			}
			target.timeUntilRegen = 0;
			if (Strikes.hit(world, player, stack, target, damage)) {
				target.setVelocity(0.0, HammerConfig.QUAKE_LAUNCH, 0.0);
				target.velocityModified = true;
				Tenderize.add(world, target, 1, stackTicks(stack));
			}
		}
		for (double d = 1.0; d <= line; d += 0.6) {
			debris(world, player.getPos().add(forward.multiply(d)), 18);
		}
		for (int i = 0; i < 16; i++) {
			double angle = Math.PI * i / 8.0;
			debris(world, player.getPos().add(Math.cos(angle) * radius, 0.0, Math.sin(angle) * radius), 8);
		}
		Vec3d front = player.getPos().add(forward.multiply(1.6)).add(0.0, 0.15, 0.0);
		ring(world, front, 1.5, 24);
		ring(world, player.getPos().add(0.0, 0.15, 0.0), radius, 48);
		world.spawnParticles(ParticleTypes.EXPLOSION, front.x, front.y + 0.3, front.z, 2, 0.4, 0.1, 0.4, 0.0);
		HitFeel.shake(player, 2.2F);
		play(world, front, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 0.9F, 0.7F);
		play(world, front, SoundEvents.BLOCK_ANVIL_LAND, 1.0F, 0.5F);
	}

	static void tryRush(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || isRushing(player)) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.rushReadyAt) {
			player.sendMessage(Text.translatable("message.fryingpan.mince_wait", (state.rushReadyAt - now + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		player.stopUsingItem();
		state.weapon = stack;
		state.rushFrom = now;
		state.quakeAt = -1;
		state.rushReadyAt = now + HammerConfig.RUSH_COOLDOWN
				- HammerConfig.MINCE_COOLDOWN * KitchenEnchants.level(stack, KitchenEnchants.MINCE_GOD);
		Vec3d forward = Vec3d.fromPolar(0.0F, player.getYaw());
		player.setVelocity(forward.x * 0.45, 0.32, forward.z * 0.45); // 짧게 도약
		player.velocityModified = true;
		send(player, HammerAnim.RUSH, true);
		play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.2F, 0.5F);
	}

	/** 러시의 한 순간. false 면 끝났다. */
	private static boolean rush(ServerWorld world, State state, int age) {
		PlayerEntity player = state.player;
		ItemStack stack = state.weapon;
		int hit = (age - HammerConfig.RUSH_START) / HammerConfig.RUSH_GAP;
		if (age >= HammerConfig.RUSH_START && (age - HammerConfig.RUSH_START) % HammerConfig.RUSH_GAP == 0
				&& hit < HammerConfig.RUSH_HITS) {
			float damage = HammerConfig.RUSH_DAMAGE
					+ HammerConfig.MINCE_DAMAGE * KitchenEnchants.level(stack, KitchenEnchants.MINCE_GOD);
			Box area = player.getBoundingBox().expand(HammerConfig.RUSH_RANGE + 1.0);
			for (LivingEntity target : Targets.find(world, player, area, true)) {
				if (!mayHit(player, target)
						|| !GloveRush.inCone(player, target, HammerConfig.RUSH_RANGE, HammerConfig.RUSH_ANGLE)
						|| !hurt(world, player, target, MINCE, damage)) {
					continue;
				}
				// 마지막 일격까지 제자리에 묶어 둔다.
				Stuns.stun(world, target, HammerConfig.RUSH_FINISH - age + 1);
				target.setVelocity(Vec3d.ZERO);
				target.velocityModified = true;
				if (hit % 3 == 0) {
					Tenderize.add(world, target, 1, stackTicks(stack));
				}
				Vec3d at = target.getBoundingBox().getCenter();
				world.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 10, 0.3, 0.4, 0.3, 0.6);
			}
			Vec3d front = player.getPos().add(Vec3d.fromPolar(0.0F, player.getYaw()).multiply(2.0)).add(0.0, 1.0, 0.0);
			Vec3d at = front.add((world.random.nextDouble() - 0.5) * 2.4, (world.random.nextDouble() - 0.5) * 1.2,
					(world.random.nextDouble() - 0.5) * 2.4);
			ring(world, at, 0.5, 10);
			debris(world, new Vec3d(at.x, player.getY(), at.z), 6);
			play(world, at, SoundEvents.BLOCK_MUD_BREAK, 1.4F, 0.7F + 0.04F * hit);
			play(world, at, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 0.8F, 0.8F);
			HitFeel.shake(player, 0.7F);
		}
		if (age < HammerConfig.RUSH_FINISH) {
			return true;
		}
		float damage = HammerConfig.FINISH_DAMAGE
				+ HammerConfig.HEAVY_DAMAGE * KitchenEnchants.level(stack, KitchenEnchants.HEAVY_HEAD);
		Box area = player.getBoundingBox().expand(HammerConfig.FINISH_RADIUS + 1.0);
		for (LivingEntity target : Targets.find(world, player, area, false)) {
			Vec3d to = target.getPos().subtract(player.getPos());
			if (!mayHit(player, target) || to.length() > HammerConfig.FINISH_RADIUS + target.getWidth() / 2.0) {
				continue;
			}
			Stuns.free(target);
			if (hurt(world, player, target, MINCE, damage)) {
				Vec3d away = new Vec3d(to.x, 0.0, to.z);
				away = away.lengthSquared() < 1.0E-4 ? Vec3d.fromPolar(0.0F, player.getYaw()) : away.normalize();
				target.setVelocity(away.x * 1.5, 0.75, away.z * 1.5);
				target.velocityModified = true;
			}
		}
		for (double radius = 1.5; radius <= HammerConfig.FINISH_RADIUS; radius += 1.5) {
			ring(world, player.getPos().add(0.0, 0.2, 0.0), radius, (int) (radius * 14));
		}
		for (int i = 0; i < 24; i++) {
			double angle = Math.PI * i / 12.0;
			Vec3d at = player.getPos().add(Math.cos(angle) * 3.5, 0.0, Math.sin(angle) * 3.5);
			debris(world, at, 14);
			if (i % 4 == 0) {
				world.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 1, 0.0, 0.0, 0.0, 0.0);
			}
		}
		HitFeel.shake(player, 3.0F);
		play(world, player.getPos(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.4F, 0.6F);
		play(world, player.getPos(), SoundEvents.BLOCK_ANVIL_LAND, 1.2F, 0.4F);
		return false;
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		for (State state : List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
				STATES.remove(player.getUuid(), state);
				continue;
			}
			boolean holding = state.weapon != null && player.getMainHandStack() == state.weapon;
			if (state.quakeAt >= 0 && now >= state.quakeAt) {
				state.quakeAt = -1;
				if (holding) {
					impact(world, player, state.weapon);
				}
			}
			if (state.rushFrom >= 0 && (!holding || !rush(world, state, now - state.rushFrom))) {
				state.rushFrom = -1;
			}
		}
	}

	/** 발밑 블록의 파편 */
	private static void debris(ServerWorld world, Vec3d at, int count) {
		BlockState ground = world.getBlockState(BlockPos.ofFloored(at.x, at.y - 0.2, at.z));
		if (ground.isAir()) {
			ground = Blocks.DIRT.getDefaultState();
		}
		world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, ground), at.x, at.y + 0.15, at.z,
				count, 0.3, 0.15, 0.3, 0.25);
	}

	/** 충격파 고리 */
	private static void ring(ServerWorld world, Vec3d center, double radius, int count) {
		for (int i = 0; i < count; i++) {
			double angle = Math.PI * 2.0 * i / count;
			world.spawnParticles(ParticleTypes.CLOUD, center.x + Math.cos(angle) * radius, center.y,
					center.z + Math.sin(angle) * radius, 0, Math.cos(angle), 0.0, Math.sin(angle), 0.12);
		}
	}

	private static void send(PlayerEntity player, int anim, boolean includeSelf) {
		HammerAnimPayload payload = new HammerAnimPayload(player.getId(), anim);
		for (ServerPlayerEntity other : PlayerLookup.tracking(player)) {
			if (other != player && ServerPlayNetworking.canSend(other, HammerAnimPayload.ID)) {
				ServerPlayNetworking.send(other, payload);
			}
		}
		if (includeSelf && player instanceof ServerPlayerEntity self && self.networkHandler != null
				&& ServerPlayNetworking.canSend(self, HammerAnimPayload.ID)) {
			ServerPlayNetworking.send(self, payload);
		}
	}

	private static void play(ServerWorld world, Vec3d at, SoundEvent sound, float volume, float pitch) {
		world.playSound(null, at.x, at.y, at.z, sound, SoundCategory.PLAYERS, volume, pitch);
	}
}
