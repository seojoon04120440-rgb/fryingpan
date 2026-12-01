package kr.fryingpan;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.FishingBobberEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.TridentEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/** 교차 2연속 가위질, 짧은 출혈, 마무리 손질, 싹둑 패링(투사체 절단과 카운터) */
public final class ShearSkills {
	static final RegistryKey<DamageType> SNIP =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("snip"));
	static final ParticleEffect SILVER = new DustParticleEffect(0xE8F4FF, 0.9F);
	static final ParticleEffect EDGE = new DustParticleEffect(0x7FE7FF, 0.7F);

	private static final class State {
		PlayerEntity player;
		int snipReadyAt;
		int secondAt = -1;
		ItemStack comboStack;
		int parryUntil;
		boolean countered;
		/** 이번 패링에서 이미 자른 투사체 (뒤따르는 폭발도 막는다) */
		final Set<UUID> sliced = new HashSet<>();
	}

	private static final class Bleed {
		LivingEntity target;
		PlayerEntity owner;
		int nextTick;
		int expires;
	}

	/** 잘려서 두 동강 난 투사체 조각 */
	private static final class Half {
		DisplayEntity.ItemDisplayEntity prop;
		Vec3d pos;
		Vec3d velocity;
		int age;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final Map<UUID, Bleed> BLEEDS = new HashMap<>();
	private static final List<Half> HALVES = new ArrayList<>();
	/** 피해 처리 도중에는 반격하지 않고 틱 끝에 실행한다. */
	private static final List<Runnable> PENDING = new ArrayList<>();

	private ShearSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(ShearSkills::tick);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(entity instanceof PlayerEntity player) || !parried(player, source));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			HALVES.forEach(half -> GiantPins.remove(half.prop));
			HALVES.clear();
			STATES.clear();
			BLEEDS.clear();
			PENDING.clear();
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
				&& player.getMainHandStack().isOf(FryingPanMod.KITCHEN_SHEARS);
	}

	/** 좌클릭 간격 (클라이언트와 서버 공통) */
	public static int snipInterval(ItemStack stack) {
		return ShearsConfig.SNIP_INTERVAL
				- ShearsConfig.QUICK_INTERVAL * KitchenEnchants.level(stack, KitchenEnchants.QUICK_SNIP);
	}

	public static boolean isBleeding(LivingEntity target) {
		Bleed bleed = BLEEDS.get(target.getUuid());
		return bleed != null && bleed.target == target;
	}

	// ------------------------------------------------------------ 좌클릭

	static void snip(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| player.isUsingItem() || ShearFinale.isActive(player)) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.snipReadyAt) {
			return;
		}
		ItemStack stack = player.getMainHandStack();
		state.snipReadyAt = now + snipInterval(stack) - 2; // 통신 지연을 조금 봐준다.
		state.secondAt = now + ShearsConfig.SECOND_DELAY;
		state.comboStack = stack;
		int open = ShearProps.OPEN;
		int shut = ShearProps.SHUT;
		ShearProps.frames(world, stack, open, open, shut, shut, open, shut, shut);
		send(player, ShearAnim.SNIP);
		slash(world, player, stack, 0);
	}

	/** 가위질 한 번: 앞쪽의 적을 모두 벤다. index 0 은 첫 번째, 1 은 반대 방향의 두 번째 */
	private static void slash(ServerWorld world, PlayerEntity player, ItemStack stack, int index) {
		float roll = index == 0 ? 38.0F : -38.0F;
		float pierce = ShearsConfig.SNIP_PIERCE
				+ ShearsConfig.EDGE_PIERCE * KitchenEnchants.level(stack, KitchenEnchants.RAZOR_EDGE);
		int hits = 0;
		for (LivingEntity target : front(world, player, ShearsConfig.SNIP_RANGE, ShearsConfig.SNIP_ANGLE)) {
			Vec3d before = target.getVelocity();
			if (!strike(world, player, stack, target, ShearsConfig.SNIP_DAMAGE, pierce)) {
				continue;
			}
			hits++;
			bleed(world, player, target);
			if (index == 0) { // 두 번째 가위질도 닿도록 첫 타에는 밀려나지 않는다.
				target.setVelocity(0.0, Math.min(before.y, 0.0), 0.0);
				target.velocityModified = true;
			}
		}
		ShearProps.flash(world, player, roll, 1.5F, 55.0F, 42.0F, 4.0F, -6.0F);
		Vec3d forward = Vec3d.fromPolar(player.getPitch() * 0.5F, player.getYaw());
		cross(world, player.getEyePos().add(0.0, -0.35, 0.0).add(forward.multiply(2.2)), player.getYaw(), 1.3,
				index == 0 ? 1 : -1);
		play(world, player.getPos(), SoundEvents.ENTITY_SHEEP_SHEAR, 1.0F, index == 0 ? 0.8F : 1.25F);
		play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.7F, index == 0 ? 1.2F : 1.6F);
		if (hits > 0) {
			play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_HIT, 0.5F, 1.9F);
			HitFeel.shake(player, 0.6F);
		}
	}

	/** 사선 검기. side 가 1 이면 '\', -1 이면 '/', 0 이면 X 자 */
	static void cross(ServerWorld world, Vec3d center, float yaw, double size, int side) {
		Vec3d right = Vec3d.fromPolar(0.0F, yaw + 90.0F);
		for (int line : side == 0 ? new int[] {1, -1} : new int[] {side}) {
			for (int i = -8; i <= 8; i++) {
				double t = i / 8.0 * size;
				Vec3d at = center.add(right.multiply(t * line)).add(0.0, -t * 0.75, 0.0);
				world.spawnParticles(SILVER, at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0.0);
				if (i % 4 == 0) {
					world.spawnParticles(EDGE, at.x, at.y + 0.12, at.z, 1, 0.02, 0.02, 0.02, 0.0);
				}
			}
		}
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, center.x, center.y, center.z, 1, 0.0, 0.0, 0.0, 0.0);
	}

	/** 정면 부채꼴 안에서 보이는 대상 */
	static List<LivingEntity> front(ServerWorld world, PlayerEntity player, double range, double angle) {
		Vec3d eye = player.getEyePos();
		Vec3d aim = eye.add(player.getRotationVector().multiply(range));
		Vec3d look = Vec3d.fromPolar(0.0F, player.getYaw());
		double cos = Math.cos(Math.toRadians(angle));
		return Targets.find(world, player, player.getBoundingBox().expand(range + 1.0), true).stream().filter(target -> {
			Box box = target.getBoundingBox();
			Vec3d closest = new Vec3d(MathHelper.clamp(eye.x, box.minX, box.maxX),
					MathHelper.clamp(eye.y, box.minY, box.maxY), MathHelper.clamp(eye.z, box.minZ, box.maxZ));
			if (!mayHit(player, target) || closest.distanceTo(eye) > range) {
				return false;
			}
			Vec3d flat = new Vec3d(target.getX() - player.getX(), 0.0, target.getZ() - player.getZ());
			return flat.length() < 1.0 || flat.normalize().dotProduct(look) >= cos
					|| box.expand(0.2).raycast(eye, aim).isPresent();
		}).toList();
	}

	static boolean mayHit(PlayerEntity player, LivingEntity target) {
		return !(target instanceof PlayerEntity other) || player.shouldDamagePlayer(other);
	}

	// ------------------------------------------------------------ 피해

	/** 체력이 40% 이하인 적에게는 마무리 손질 배율 */
	static float multiplier(ItemStack stack, LivingEntity target) {
		return target.getHealth() > target.getMaxHealth() * ShearsConfig.EXECUTE_BELOW ? 1.0F
				: ShearsConfig.EXECUTE_MULTIPLIER
						+ ShearsConfig.FINISH_MULTIPLIER * KitchenEnchants.level(stack, KitchenEnchants.CLEAN_FINISH);
	}

	/** base 는 방어구에 깎이는 피해, pierce 는 방어구를 무시하는 절단 피해. 하나라도 들어갔으면 true */
	private static boolean strike(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target,
			float base, float pierce) {
		float multiplier = multiplier(stack, target);
		if (base > 0.0F) {
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, player, stack, target, base * multiplier)) {
				return false; // 방패에 막히면 절단 피해도 막힌다.
			}
		}
		boolean pierced = target.isAlive() && pierce(world, player, target, SNIP, pierce * multiplier);
		if (base <= 0.0F && !pierced) {
			return false;
		}
		if (multiplier > 1.0F) {
			finishing(world, player, target);
		}
		return true;
	}

	static boolean pierce(ServerWorld world, PlayerEntity player, LivingEntity target, RegistryKey<DamageType> type,
			float amount) {
		DamageSource source = new DamageSource(
				world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(type), player);
		target.timeUntilRegen = 0;
		if (!target.damage(world, source, amount)) {
			return false;
		}
		player.onAttacking(target);
		return true;
	}

	static void finishing(ServerWorld world, PlayerEntity player, LivingEntity target) {
		Vec3d at = target.getBoundingBox().getCenter();
		world.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 18, 0.3, 0.4, 0.3, 0.4);
		world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 10, 0.25, 0.35, 0.25, 0.0);
		play(world, at, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1.0F, 1.3F);
		player.sendMessage(Text.translatable("message.fryingpan.finishing").formatted(Formatting.RED), true);
	}

	static void bleed(ServerWorld world, PlayerEntity owner, LivingEntity target) {
		if (!target.isAlive()) {
			return;
		}
		int now = world.getServer().getTicks();
		Bleed bleed = BLEEDS.get(target.getUuid());
		if (bleed == null || bleed.target != target) {
			bleed = new Bleed();
			bleed.target = target;
			bleed.nextTick = now + ShearsConfig.BLEED_INTERVAL;
			BLEEDS.put(target.getUuid(), bleed);
		}
		bleed.owner = owner;
		bleed.expires = now + ShearsConfig.BLEED_TICKS;
	}

	// ------------------------------------------------------------ 우클릭

	/** 우클릭: 0.4초 동안 투사체를 자르고 공격을 받아친다. */
	static boolean startParry(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || ShearFinale.isActive(player)) {
			return false;
		}
		ItemStack stack = player.getMainHandStack();
		State state = state(player);
		state.parryUntil = world.getServer().getTicks() + ShearsConfig.PARRY_TICKS;
		state.countered = false;
		state.secondAt = -1;
		state.sliced.clear();
		player.getItemCooldownManager().set(stack, ShearsConfig.PARRY_COOLDOWN
				- ShearsConfig.QUICK_PARRY * KitchenEnchants.level(stack, KitchenEnchants.QUICK_SNIP));
		int open = ShearProps.OPEN;
		int shut = ShearProps.SHUT;
		ShearProps.frames(world, stack, open, open, open, open, shut, shut, shut, shut);
		ShearProps.flash(world, player, 0.0F, 2.0F, 25.0F, 65.0F, 75.0F, 75.0F, -8.0F, -8.0F, -8.0F);
		send(player, ShearAnim.PARRY);
		play(world, player.getPos(), SoundEvents.ENTITY_SHEEP_SHEAR, 1.2F, 0.6F);
		play(world, player.getPos(), SoundEvents.ITEM_ARMOR_EQUIP_IRON, 1.0F, 1.5F);
		// 붙어 있는 적은 곧바로 벤다.
		front(world, player, ShearsConfig.COUNTER_RANGE, ShearsConfig.COUNTER_ANGLE).stream()
				.min(Comparator.comparingDouble(player::squaredDistanceTo))
				.ifPresent(target -> counter(world, player, stack, target, ShearsConfig.COUNTER_NEAR));
		scan(world, player, state);
		return true;
	}

	/** 방어구를 무시하는 반격 */
	private static void counter(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target,
			float damage) {
		if (!target.isAlive() || !mayHit(player, target)) {
			return;
		}
		float edge = ShearsConfig.EDGE_PIERCE * KitchenEnchants.level(stack, KitchenEnchants.RAZOR_EDGE);
		if (!strike(world, player, stack, target, 0.0F, damage + edge)) {
			return;
		}
		bleed(world, player, target);
		Strikes.knockback(world, player, stack, target, 1.1, target.getX() - player.getX(),
				target.getZ() - player.getZ());
		target.addVelocity(0.0, 0.3, 0.0);
		cross(world, target.getBoundingBox().getCenter(), player.getYaw(), 1.1, 0);
		play(world, target.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.2F, 0.7F);
		play(world, target.getPos(), SoundEvents.ENTITY_SHEEP_SHEAR, 1.0F, 1.4F);
		HitFeel.shake(player, 1.2F);
	}

	private static boolean cuttable(PlayerEntity player, ProjectileEntity projectile) {
		Entity owner = projectile.getOwner();
		return !(projectile instanceof FishingBobberEntity) && owner != player
				&& (owner == null || !player.isTeammate(owner))
				&& !(projectile instanceof TridentEntity trident && trident.isNoClip()); // 돌아가는 중인 삼지창
	}

	private static boolean inFront(PlayerEntity player, Vec3d point) {
		Vec3d flat = new Vec3d(point.x - player.getX(), 0.0, point.z - player.getZ());
		return flat.length() < 0.3 || flat.normalize().dotProduct(Vec3d.fromPolar(0.0F, player.getYaw())) > 0.2;
	}

	/** 앞에서 날아오는 투사체를 닿기 전에 자른다. */
	private static void scan(ServerWorld world, PlayerEntity player, State state) {
		Vec3d center = player.getBoundingBox().getCenter();
		for (ProjectileEntity projectile : world.getEntitiesByClass(ProjectileEntity.class,
				player.getBoundingBox().expand(6.0), found -> !found.isRemoved() && cuttable(player, found))) {
			Vec3d pos = projectile.getPos();
			Vec3d velocity = projectile.getVelocity();
			Vec3d to = center.subtract(pos);
			if (velocity.lengthSquared() < 0.01 || to.dotProduct(velocity) <= 0.0 || !inFront(player, pos)) {
				continue; // 박혀 있거나, 멀어지거나, 뒤에서 오는 것
			}
			double along = MathHelper.clamp(to.dotProduct(velocity) / velocity.lengthSquared(), 0.0, 1.0);
			if (pos.add(velocity.multiply(along)).distanceTo(center) <= ShearsConfig.PARRY_REACH) {
				slice(world, player, state, projectile);
			}
		}
	}

	/** 패링 중에 들어오는 피해. true 면 막았다. */
	private static boolean parried(PlayerEntity player, DamageSource source) {
		if (!(player.getWorld() instanceof ServerWorld world)) {
			return false;
		}
		State state = STATES.get(player.getUuid());
		if (state == null || state.player != player || world.getServer().getTicks() >= state.parryUntil
				|| !usable(player) || source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}
		Entity direct = source.getSource();
		if (direct instanceof ProjectileEntity projectile) {
			if (state.sliced.contains(projectile.getUuid())) {
				return true;
			}
			Vec3d velocity = projectile.getVelocity();
			Vec3d from = velocity.lengthSquared() > 0.001
					? player.getPos().subtract(velocity.normalize().multiply(2.0)) : projectile.getPos();
			if (!cuttable(player, projectile) || !inFront(player, from)) {
				return false;
			}
			slice(world, player, state, projectile);
			return true;
		}
		if (direct instanceof LivingEntity attacker && direct == source.getAttacker()
				&& !source.isIn(DamageTypeTags.IS_EXPLOSION) && !source.isIn(DamageTypeTags.BYPASSES_SHIELD)
				&& attacker.squaredDistanceTo(player) <= 36.0 && inFront(player, attacker.getPos())) {
			if (!state.countered) {
				state.countered = true;
				ItemStack stack = player.getMainHandStack();
				PENDING.add(() -> {
					if (usable(player) && player.getWorld() == world && attacker.getWorld() == world) {
						send(player, ShearAnim.COUNTER);
						player.sendMessage(Text.translatable("message.fryingpan.counter")
								.formatted(Formatting.AQUA, Formatting.BOLD), true);
						counter(world, player, stack, attacker, ShearsConfig.COUNTER_TIMED);
					}
				});
			}
			return true;
		}
		return false;
	}

	/** 투사체를 두 동강 내고 패링 대기 시간을 없앤다. */
	private static void slice(ServerWorld world, PlayerEntity player, State state, ProjectileEntity projectile) {
		state.sliced.add(projectile.getUuid());
		Vec3d at = projectile.getBoundingBox().getCenter();
		ItemStack piece = new ItemStack(Items.FIRE_CHARGE);
		if (projectile instanceof PersistentProjectileEntity arrow) {
			piece = new ItemStack(projectile instanceof TridentEntity ? Items.TRIDENT : Items.ARROW);
			// 주울 수 있는 삼지창은 없애지 않고 그 자리에 떨어뜨린다.
			if (arrow instanceof TridentEntity
					&& arrow.pickupType == PersistentProjectileEntity.PickupPermission.ALLOWED) {
				world.spawnEntity(new ItemEntity(world, at.x, at.y, at.z, arrow.getItemStack().copy()));
				piece = ItemStack.EMPTY;
			}
		}
		projectile.discard();
		if (!piece.isEmpty()) {
			Vec3d right = Vec3d.fromPolar(0.0F, player.getYaw() + 90.0F);
			for (int side : new int[] {-1, 1}) {
				Half half = new Half();
				half.pos = at;
				half.velocity = right.multiply(0.22 * side).add(0.0, 0.18, 0.0);
				half.prop = GiantPins.spawnProp(world, at, 0.0F, piece.copy(), 0.45F);
				HALVES.add(half);
			}
			world.spawnParticles(new ItemStackParticleEffect(ParticleTypes.ITEM, piece), at.x, at.y, at.z,
					8, 0.15, 0.15, 0.15, 0.1);
		}
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 25, 0.15, 0.15, 0.15, 0.6);
		cross(world, at, player.getYaw(), 0.8, 0);
		play(world, at, SoundEvents.BLOCK_ANVIL_PLACE, 0.5F, 2.0F);
		play(world, at, SoundEvents.ENTITY_SHEEP_SHEAR, 1.4F, 1.6F);
		play(world, at, SoundEvents.ITEM_SHIELD_BLOCK, 0.8F, 1.6F);
		player.getItemCooldownManager().remove(player.getItemCooldownManager().getGroup(player.getMainHandStack()));
		player.sendMessage(Text.translatable("message.fryingpan.sliced").formatted(Formatting.AQUA, Formatting.BOLD),
				true);
		HitFeel.shake(player, 0.9F);
	}

	// ------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		for (State state : List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
				STATES.remove(player.getUuid(), state);
				continue;
			}
			if (state.secondAt >= 0 && now >= state.secondAt) {
				state.secondAt = -1;
				if (usable(player) && player.getMainHandStack() == state.comboStack) {
					slash(world, player, state.comboStack, 1);
				}
			}
			if (now < state.parryUntil && usable(player)) {
				scan(world, player, state);
			}
		}
		if (!PENDING.isEmpty()) {
			List<Runnable> run = new ArrayList<>(PENDING);
			PENDING.clear();
			run.forEach(Runnable::run);
		}
		List<Bleed> due = new ArrayList<>();
		BLEEDS.values().removeIf(bleed -> {
			if (bleed.target.isRemoved() || !bleed.target.isAlive() || now > bleed.expires) {
				return true;
			}
			if (now >= bleed.nextTick) {
				bleed.nextTick = now + ShearsConfig.BLEED_INTERVAL;
				due.add(bleed);
			}
			return false;
		});
		// 피해를 주다가 다른 처리가 목록을 건드릴 수 있으므로 따로 돌린다.
		for (Bleed bleed : due) {
			if (bleed.target.getWorld() instanceof ServerWorld world) {
				CleaverBleed.damage(world, bleed.owner, bleed.target, ShearsConfig.BLEED_DAMAGE);
				Vec3d at = bleed.target.getBoundingBox().getCenter();
				world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 3, 0.2, 0.3, 0.2, 0.0);
			}
		}
		HALVES.removeIf(half -> {
			if (++half.age > 10 || half.prop.isRemoved()) {
				GiantPins.remove(half.prop);
				return true;
			}
			half.velocity = half.velocity.add(0.0, -0.05, 0.0);
			half.pos = half.pos.add(half.velocity);
			half.prop.setPosition(half.pos.x, half.pos.y, half.pos.z);
			GiantPins.pose(half.prop, new Quaternionf().rotationZ(half.age * 0.7F), 0.45F);
			return false;
		});
	}

	static void send(PlayerEntity player, int anim) {
		ShearAnimPayload payload = new ShearAnimPayload(player.getId(), anim);
		for (ServerPlayerEntity other : PlayerLookup.tracking(player)) {
			if (other != player && ServerPlayNetworking.canSend(other, ShearAnimPayload.ID)) {
				ServerPlayNetworking.send(other, payload);
			}
		}
		if (player instanceof ServerPlayerEntity self && self.networkHandler != null
				&& ServerPlayNetworking.canSend(self, ShearAnimPayload.ID)) {
			ServerPlayNetworking.send(self, payload);
		}
	}

	static void play(ServerWorld world, Vec3d at, RegistryEntry<SoundEvent> sound, float volume, float pitch) {
		play(world, at, sound.value(), volume, pitch);
	}

	static void play(ServerWorld world, Vec3d at, SoundEvent sound, float volume, float pitch) {
		world.playSound(null, at.x, at.y, at.z, sound, SoundCategory.PLAYERS, volume, pitch);
	}
}
