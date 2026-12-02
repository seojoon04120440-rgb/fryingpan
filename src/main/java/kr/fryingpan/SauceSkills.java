package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Quaternionf;

/** 소스 탄환, 표식 조합 폭발, 소스 대홍수와 장판 */
public final class SauceSkills {
	static final RegistryKey<DamageType> SHOT = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("sauce"));
	static final RegistryKey<DamageType> BURST = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("sauce_burst"));
	private static final ParticleEffect RED = new DustParticleEffect(0xD51F12, 1.4F);
	private static final ParticleEffect YELLOW = new DustParticleEffect(0xF2C312, 1.1F);

	private static final class State {
		PlayerEntity player;
		int ketchupReadyAt;
		int floodUntil;
		int floodReadyAt;
		ItemStack floodStack;
	}

	private static final class Bullet {
		ServerWorld world;
		PlayerEntity owner;
		ItemStack stack;
		boolean ketchup;
		float damage;
		Vec3d pos;
		Vec3d velocity;
		Vec3d muzzle; // 손에서 나가는 것처럼 보이게 하는 처음 위치 차이
		double left;
		double traveled;
		DisplayEntity.ItemDisplayEntity prop;
	}

	private static final class Mark {
		LivingEntity target;
		int ketchupUntil;
		int mustardUntil;
		int burstReadyAt;
	}

	private static final class Puddle {
		ServerWorld world;
		PlayerEntity owner;
		ItemStack stack;
		Vec3d center;
		int start;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final List<Bullet> BULLETS = new ArrayList<>();
	private static final Map<UUID, Mark> MARKS = new HashMap<>();
	private static final List<Puddle> PUDDLES = new ArrayList<>();

	private SauceSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(SauceSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			BULLETS.forEach(bullet -> GiantPins.remove(bullet.prop));
			BULLETS.clear();
			STATES.clear();
			MARKS.clear();
			PUDDLES.clear();
		});
	}

	private static State state(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state == null || state.player != player) {
			state = new State();
			state.player = player;
			state.floodReadyAt = SkillCooldowns.readyAt(player, FryingPanMod.SAUCE_BOTTLES);
			STATES.put(player.getUuid(), state);
		}
		return state;
	}

	private static boolean usable(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && !Stuns.isStunned(player)
				&& player.getMainHandStack().isOf(FryingPanMod.SAUCE_BOTTLES);
	}

	/** 케첩 발사 간격 (클라이언트와 서버 공통) */
	public static int ketchupInterval(ItemStack stack) {
		return SauceConfig.KETCHUP_INTERVAL
				- SauceConfig.SQUEEZE_INTERVAL * KitchenEnchants.level(stack, KitchenEnchants.SQUEEZE_MASTER);
	}

	static void ketchup(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.ketchupReadyAt || now < state.floodUntil) {
			return;
		}
		ItemStack stack = player.getMainHandStack();
		state.ketchupReadyAt = now + ketchupInterval(stack) - 2; // 통신 지연을 조금 봐준다.
		float damage = SauceConfig.KETCHUP_DAMAGE
				+ SauceConfig.THICK_KETCHUP * KitchenEnchants.level(stack, KitchenEnchants.THICK_SAUCE);
		shoot(world, player, stack, true, damage, player.getRotationVector(), SauceConfig.KETCHUP_SPEED,
				SauceConfig.KETCHUP_RANGE);
		send(player, SauceAnim.KETCHUP);
		HitFeel.shake(player, 0.35F);
		play(world, player.getPos(), SoundEvents.ENTITY_LLAMA_SPIT, 1.0F, 0.8F);
		play(world, player.getPos(), SoundEvents.ENTITY_SLIME_SQUISH_SMALL, 1.0F, 0.7F);
	}

	static void mustard(ServerWorld world, PlayerEntity player, ItemStack stack) {
		if (!usable(player) || world.getServer().getTicks() < state(player).floodUntil) {
			return;
		}
		float damage = SauceConfig.MUSTARD_DAMAGE
				+ SauceConfig.THICK_MUSTARD * KitchenEnchants.level(stack, KitchenEnchants.THICK_SAUCE);
		shoot(world, player, stack, false, damage, spread(world, player, SauceConfig.MUSTARD_SPREAD,
				SauceConfig.MUSTARD_SPREAD), SauceConfig.MUSTARD_SPEED, SauceConfig.MUSTARD_RANGE);
		send(player, SauceAnim.MUSTARD);
		play(world, player.getPos(), SoundEvents.ENTITY_LLAMA_SPIT, 0.5F, 1.7F);
	}

	private static Vec3d spread(ServerWorld world, PlayerEntity player, double yaw, double pitch) {
		return Vec3d.fromPolar(
				(float) (player.getPitch() + (world.random.nextDouble() * 2.0 - 1.0) * pitch),
				(float) (player.getYaw() + (world.random.nextDouble() * 2.0 - 1.0) * yaw));
	}

	private static ItemStack blob(boolean ketchup) {
		ItemStack stack = new ItemStack(FryingPanMod.SAUCE_BOTTLES);
		stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
				new CustomModelDataComponent(List.of(ketchup ? 2.0F : 3.0F), List.of(), List.of(), List.of()));
		return stack;
	}

	private static void shoot(ServerWorld world, PlayerEntity player, ItemStack stack, boolean ketchup, float damage,
			Vec3d direction, double speed, double range) {
		Bullet bullet = new Bullet();
		bullet.world = world;
		bullet.owner = player;
		bullet.stack = stack;
		bullet.ketchup = ketchup;
		bullet.damage = damage;
		bullet.pos = player.getEyePos();
		bullet.velocity = direction.normalize().multiply(speed);
		Vec3d right = Vec3d.fromPolar(0.0F, player.getYaw() + 90.0F);
		bullet.muzzle = right.multiply(ketchup ? -0.4 : 0.4).add(0.0, -0.45, 0.0)
				.add(direction.normalize().multiply(1.4));
		bullet.left = range;
		bullet.prop = GiantPins.spawnProp(world, bullet.pos.add(bullet.muzzle), player.getYaw(), blob(ketchup), 1.0F);
		GiantPins.pose(bullet.prop, new Quaternionf().rotationTo(0.0F, 1.0F, 0.0F, (float) direction.x,
				(float) direction.y, (float) direction.z), ketchup ? 0.5F : 0.35F);
		BULLETS.add(bullet);
	}

	/** 한 틱만큼 날린다. false 면 사라진다. */
	private static boolean fly(Bullet bullet) {
		ServerWorld world = bullet.world;
		PlayerEntity owner = bullet.owner;
		if (owner.isRemoved() || bullet.prop.isRemoved()) {
			return false;
		}
		double step = Math.min(bullet.velocity.length(), bullet.left);
		Vec3d from = bullet.pos;
		Vec3d to = from.add(bullet.velocity.normalize().multiply(step));
		BlockHitResult block = world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE, owner));
		if (block.getType() != HitResult.Type.MISS) {
			to = block.getPos();
		}
		LivingEntity hit = null;
		Vec3d point = to;
		for (LivingEntity target : Targets.find(world, owner, new Box(from, to).expand(1.0), false)) {
			if (target instanceof PlayerEntity other && !owner.shouldDamagePlayer(other)) {
				continue;
			}
			Box box = target.getBoundingBox().expand(0.25);
			Vec3d at = box.contains(from) ? from : box.raycast(from, to).orElse(null);
			if (at != null && (hit == null || from.squaredDistanceTo(at) < from.squaredDistanceTo(point))) {
				hit = target;
				point = at;
			}
		}
		// 지나간 자리에 소스 방울을 남긴다.
		double length = from.distanceTo(point);
		for (double d = 0.6; d < length; d += 0.6) {
			double fade = Math.max(0.0, 1.0 - (bullet.traveled + d) / 5.0);
			Vec3d at = from.lerp(point, d / length).add(bullet.muzzle.multiply(fade));
			if (bullet.traveled + d > 1.2) {
				world.spawnParticles(bullet.ketchup ? RED : YELLOW, at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0.0);
			}
		}
		if (hit != null) {
			strike(bullet, hit);
			return false;
		}
		bullet.pos = to;
		bullet.traveled += step;
		bullet.left -= step;
		if (block.getType() != HitResult.Type.MISS || bullet.left <= 0.01) {
			splat(world, to, bullet.ketchup, 14);
			return false;
		}
		Vec3d shown = to.add(bullet.muzzle.multiply(Math.max(0.0, 1.0 - bullet.traveled / 5.0)));
		bullet.prop.setPosition(shown.x, shown.y, shown.z);
		return true;
	}

	private static boolean hurt(ServerWorld world, PlayerEntity owner, LivingEntity target, RegistryKey<DamageType> type,
			float amount) {
		DamageSource source = new DamageSource(
				world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(type), owner);
		target.timeUntilRegen = 0;
		return target.damage(world, source, amount);
	}

	private static void strike(Bullet bullet, LivingEntity target) {
		ServerWorld world = bullet.world;
		PlayerEntity owner = bullet.owner;
		Vec3d at = target.getBoundingBox().getCenter();
		splat(world, at, bullet.ketchup, bullet.ketchup ? 28 : 8);
		if (!hurt(world, owner, target, SHOT, bullet.damage)) {
			return;
		}
		play(world, owner.getPos(), SoundEvents.ENTITY_ARROW_HIT_PLAYER, 0.4F, bullet.ketchup ? 0.7F : 1.5F);
		if (bullet.ketchup) {
			int knock = enchantmentLevel(bullet.stack);
			target.takeKnockback(SauceConfig.KETCHUP_KNOCKBACK + 0.4 * knock, -bullet.velocity.x, -bullet.velocity.z);
			target.velocityModified = true;
			HitFeel.shake(owner, 0.7F);
		}
		int now = world.getServer().getTicks();
		Mark mark = MARKS.get(target.getUuid());
		if (mark == null || mark.target != target) {
			mark = new Mark();
			mark.target = target;
			MARKS.put(target.getUuid(), mark);
		}
		int duration = SauceConfig.MARK_TICKS
				+ SauceConfig.STICKY_TICKS * KitchenEnchants.level(bullet.stack, KitchenEnchants.STICKY_SAUCE);
		boolean react;
		if (bullet.ketchup) {
			react = mark.mustardUntil > now;
			if (react) {
				mark.mustardUntil = 0;
			}
			mark.ketchupUntil = now + duration;
			if (target.isAlive()) {
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, duration, 1));
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, duration, 0));
			}
		} else {
			// 케첩 표식이 남아 있는 동안은 연달아 터진다.
			react = mark.ketchupUntil > now && now >= mark.burstReadyAt;
			mark.mustardUntil = now + duration;
		}
		if (react) {
			mark.burstReadyAt = now + SauceConfig.BURST_GAP;
			burst(world, owner, bullet.stack, at);
		}
	}

	private static int enchantmentLevel(ItemStack stack) {
		return KitchenEnchants.level(stack, Enchantments.KNOCKBACK);
	}

	/** 스위트 머스타드 폭발 */
	private static void burst(ServerWorld world, PlayerEntity owner, ItemStack stack, Vec3d at) {
		int sweet = KitchenEnchants.level(stack, KitchenEnchants.SWEET_BURST);
		double radius = SauceConfig.BURST_RADIUS + SauceConfig.SWEET_RADIUS * sweet;
		float damage = SauceConfig.BURST_DAMAGE + SauceConfig.SWEET_DAMAGE * sweet;
		int slow = SauceConfig.BURST_SLOW_TICKS
				+ SauceConfig.STICKY_TICKS * KitchenEnchants.level(stack, KitchenEnchants.STICKY_SAUCE);
		for (LivingEntity target : Targets.find(world, owner, new Box(at, at).expand(radius + 1.0), false)) {
			if (target.getBoundingBox().getCenter().distanceTo(at) > radius + target.getWidth() / 2.0
					|| (target instanceof PlayerEntity other && !owner.shouldDamagePlayer(other))) {
				continue;
			}
			if (hurt(world, owner, target, BURST, damage) && target.isAlive()) {
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, slow, 3));
			}
		}
		world.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		world.spawnParticles(RED, at.x, at.y, at.z, 30, radius * 0.4, 0.5, radius * 0.4, 0.0);
		world.spawnParticles(YELLOW, at.x, at.y, at.z, 30, radius * 0.4, 0.5, radius * 0.4, 0.0);
		HitFeel.shake(owner, 1.0F);
		play(world, at, SoundEvents.ENTITY_SLIME_SQUISH, 1.5F, 0.6F);
		play(world, at, SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 1.0F, 0.8F);
	}

	private static void splat(ServerWorld world, Vec3d at, boolean ketchup, int count) {
		world.spawnParticles(ketchup ? RED : YELLOW, at.x, at.y, at.z, count, 0.25, 0.2, 0.25, 0.0);
	}

	static void tryFlood(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player)) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.floodUntil) {
			return;
		}
		if (now < state.floodReadyAt) {
			player.sendMessage(Text.translatable("message.fryingpan.flood_wait", (state.floodReadyAt - now + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		state.floodStack = stack;
		state.floodUntil = now + SauceConfig.FLOOD_TICKS;
		state.floodReadyAt = now + SauceConfig.FLOOD_COOLDOWN
				- SauceConfig.SQUEEZE_COOLDOWN * KitchenEnchants.level(stack, KitchenEnchants.SQUEEZE_MASTER);
		SkillCooldowns.start(player, FryingPanMod.SAUCE_BOTTLES, state.floodReadyAt - now);
		Puddle puddle = new Puddle();
		puddle.world = world;
		puddle.owner = player;
		puddle.stack = stack;
		puddle.center = ground(world, player);
		puddle.start = now + SauceConfig.PUDDLE_DELAY;
		PUDDLES.add(puddle);
		send(player, SauceAnim.FLOOD);
		play(world, player.getPos(), SoundEvents.ENTITY_SLIME_SQUISH, 1.6F, 0.5F);
	}

	/** 조준한 곳(12블록 이내)의 바닥 */
	private static Vec3d ground(ServerWorld world, PlayerEntity player) {
		Vec3d eye = player.getEyePos();
		BlockHitResult aim = world.raycast(new RaycastContext(eye, eye.add(player.getRotationVector().multiply(12.0)),
				RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
		Vec3d point = aim.getType() != HitResult.Type.MISS
				? aim.getPos().subtract(player.getRotationVector().multiply(0.1))
				: player.getPos().add(Vec3d.fromPolar(0.0F, player.getYaw()).multiply(7.0)).add(0.0, 1.0, 0.0);
		for (int i = 0; i < 8; i++) {
			BlockPos below = BlockPos.ofFloored(point.x, point.y - i, point.z);
			if (!world.getBlockState(below).getCollisionShape(world, below).isEmpty()) {
				return new Vec3d(point.x, below.getY() + 1.0, point.z);
			}
		}
		return new Vec3d(point.x, player.getY(), point.z);
	}

	/** 장판. false 면 끝났다. */
	private static boolean soak(Puddle puddle, int now) {
		int age = now - puddle.start;
		PlayerEntity owner = puddle.owner;
		if (owner.isRemoved() || !owner.isAlive() || owner.getWorld() != puddle.world || age > SauceConfig.PUDDLE_TICKS) {
			return false;
		}
		if (age < 0) {
			return true;
		}
		ServerWorld world = puddle.world;
		Vec3d center = puddle.center;
		double radius = SauceConfig.PUDDLE_RADIUS;
		if (age % 4 == 0) {
			for (int i = 0; i < 28; i++) {
				double angle = world.random.nextDouble() * Math.PI * 2.0;
				double r = Math.sqrt(world.random.nextDouble()) * radius;
				world.spawnParticles(i % 2 == 0 ? RED : YELLOW, center.x + Math.cos(angle) * r, center.y + 0.08,
						center.z + Math.sin(angle) * r, 3, 0.35, 0.0, 0.35, 0.0);
			}
		}
		if (age % 5 != 0) {
			return true;
		}
		boolean bang = age > 0 && age % 20 == 0;
		for (LivingEntity target : Targets.find(world, owner, new Box(center, center).expand(radius + 1.0), false)) {
			double dx = target.getX() - center.x;
			double dz = target.getZ() - center.z;
			if (Math.sqrt(dx * dx + dz * dz) > radius + target.getWidth() / 2.0 || Math.abs(target.getY() - center.y) > 2.5
					|| (target instanceof PlayerEntity other && !owner.shouldDamagePlayer(other))) {
				continue;
			}
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 15, 2));
			if (bang) {
				float damage = SauceConfig.PUDDLE_DAMAGE
						+ SauceConfig.SWEET_DAMAGE * KitchenEnchants.level(puddle.stack, KitchenEnchants.SWEET_BURST) * 0.5F;
				hurt(world, owner, target, BURST, damage);
				Vec3d at = target.getBoundingBox().getCenter();
				world.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
				splat(world, at, true, 12);
				splat(world, at, false, 12);
				play(world, at, SoundEvents.ENTITY_SLIME_SQUISH, 1.0F, 0.9F);
			}
		}
		return true;
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		for (State state : STATES.values()) {
			if (now < state.floodUntil && now % 2 == 0 && state.player.getWorld() instanceof ServerWorld world
					&& usable(state.player) && state.player.getMainHandStack() == state.floodStack) {
				for (boolean ketchup : new boolean[] {true, false}) {
					shoot(world, state.player, state.floodStack, ketchup, SauceConfig.FLOOD_DAMAGE,
							spread(world, state.player, SauceConfig.FLOOD_SPREAD, 8.0), 1.8, 18.0);
				}
				if (now % 4 == 0) {
					play(world, state.player.getPos(), SoundEvents.ENTITY_LLAMA_SPIT, 0.8F, 1.2F);
					HitFeel.shake(state.player, 0.5F);
				}
			}
		}
		STATES.values().removeIf(state -> state.player.isRemoved() || !state.player.isAlive());
		for (Bullet bullet : List.copyOf(BULLETS)) {
			if (!fly(bullet)) {
				GiantPins.remove(bullet.prop);
				BULLETS.remove(bullet);
			}
		}
		PUDDLES.removeIf(puddle -> !soak(puddle, now));
		MARKS.values().removeIf(mark -> {
			LivingEntity target = mark.target;
			if (target.isRemoved() || !target.isAlive() || now >= Math.max(mark.ketchupUntil, mark.mustardUntil)) {
				return true;
			}
			if (now % 6 == 0 && target.getWorld() instanceof ServerWorld world) {
				if (now < mark.ketchupUntil) {
					world.spawnParticles(RED, target.getX(), target.getBodyY(0.9), target.getZ(), 2, 0.25, 0.15, 0.25, 0.0);
				}
				if (now < mark.mustardUntil) {
					world.spawnParticles(YELLOW, target.getX(), target.getBodyY(0.6), target.getZ(), 2, 0.25, 0.15, 0.25, 0.0);
				}
			}
			return false;
		});
	}

	private static void send(PlayerEntity player, int anim) {
		SauceAnimPayload payload = new SauceAnimPayload(player.getId(), anim);
		for (ServerPlayerEntity other : PlayerLookup.tracking(player)) {
			if (other != player && ServerPlayNetworking.canSend(other, SauceAnimPayload.ID)) {
				ServerPlayNetworking.send(other, payload);
			}
		}
		if (player instanceof ServerPlayerEntity self && self.networkHandler != null
				&& ServerPlayNetworking.canSend(self, SauceAnimPayload.ID)) {
			ServerPlayNetworking.send(self, payload);
		}
	}

	private static void play(ServerWorld world, Vec3d at, SoundEvent sound, float volume, float pitch) {
		world.playSound(null, at.x, at.y, at.z, sound, SoundCategory.PLAYERS, volume, pitch);
	}
}
