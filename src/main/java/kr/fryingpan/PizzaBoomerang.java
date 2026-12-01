package kr.fryingpan;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/** F: 부메랑 메가 커터. 거대한 톱날이 날아갔다가 휘어 돌아오며 길 위의 적을 두 번 벤다. */
public final class PizzaBoomerang {
	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		int age;
		boolean returning;
		int leg;
		Vec3d start;
		Vec3d forward;
		Vec3d right;
		Vec3d apex;
		Vec3d pos;
		DisplayEntity.ItemDisplayEntity blade;
		final Set<UUID> struck = new HashSet<>();
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();

	private PizzaBoomerang() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(PizzaBoomerang::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			CASTS.values().forEach(PizzaBoomerang::clear);
			CASTS.clear();
		});
	}

	public static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	/** 이 아이템의 날이 지금 날아가 있는지 */
	static boolean isThrown(PlayerEntity player, ItemStack stack) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player && cast.stack == stack && cast.blade != null;
	}

	/** 날아가는 날의 위치. 날지 않으면 null */
	static Vec3d bladePos(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast == null || cast.owner != player || cast.blade == null ? null : cast.pos;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !PizzaSkills.usable(player) || isActive(player)) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.PIZZA_CUTTER);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.pizza_finale_wait", (left + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		SkillCooldowns.start(player, FryingPanMod.PIZZA_CUTTER, PizzaConfig.FINALE_COOLDOWN
				- PizzaConfig.MEGA_COOLDOWN * KitchenEnchants.level(stack, KitchenEnchants.MEGA_CUTTER));
		PizzaSkills.cancel(player);
		player.stopUsingItem();
		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		CASTS.put(player.getUuid(), cast);
		PizzaSkills.send(player, PizzaAnim.THROW);
		player.sendMessage(Text.translatable("message.fryingpan.pizza_finale").formatted(Formatting.GOLD,
				Formatting.BOLD), true);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_GRINDSTONE_USE, 1.4F, 0.7F);
	}

	private static void launch(Cast cast) {
		PlayerEntity owner = cast.owner;
		cast.forward = Vec3d.fromPolar(MathHelper.clamp(owner.getPitch(), -35.0F, 35.0F), owner.getYaw());
		cast.right = Vec3d.fromPolar(0.0F, owner.getYaw() + 90.0F);
		cast.start = owner.getPos().add(0.0, 1.1, 0.0);
		cast.pos = cast.start.add(cast.forward);
		cast.blade = GiantPins.spawnProp(cast.world, cast.pos, 0.0F, PizzaCutterItem.shape(PizzaCutterItem.WHEEL),
				PizzaConfig.BLADE_SIZE);
		spin(cast);
		PizzaCutterItem.setLook(cast.stack, PizzaCutterItem.HANDLE);
		ShearSkills.play(cast.world, cast.pos, SoundEvents.ITEM_TRIDENT_THROW, 1.2F, 0.7F);
		HitFeel.shake(owner, 1.0F);
	}

	/** 눕힌 날을 세로축으로 빠르게 돌린다. */
	private static void spin(Cast cast) {
		GiantPins.pose(cast.blade, new Quaternionf().rotationY(cast.age * 1.1F).rotateZ(MathHelper.HALF_PI),
				PizzaConfig.BLADE_SIZE);
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			// 바꿔 들거나 죽거나 기절하면 날은 사라지고 토크는 못 받는다.
			if (owner.isRemoved() || owner.getWorld() != cast.world || !PizzaSkills.usable(owner)
					|| owner.getMainHandStack() != cast.stack || !update(cast)) {
				CASTS.remove(owner.getUuid(), cast);
				clear(cast);
			}
		}
	}

	private static void clear(Cast cast) {
		if (cast.blade != null) {
			GiantPins.remove(cast.blade);
			cast.blade = null;
		}
		PizzaCutterItem.setLook(cast.stack, PizzaCutterItem.NORMAL);
		PizzaSkills.refresh(cast.owner);
	}

	private static boolean update(Cast cast) {
		cast.age++;
		if (cast.blade == null) {
			if (cast.age >= PizzaConfig.THROW_DELAY) {
				launch(cast);
			}
			return true;
		}
		PlayerEntity owner = cast.owner;
		ServerWorld world = cast.world;
		Vec3d previous = cast.pos;
		cast.leg++;
		Vec3d next;
		if (!cast.returning) {
			double t = cast.leg / (double) PizzaConfig.OUT_TICKS;
			next = cast.start.add(cast.forward.multiply(1.0
					+ (PizzaConfig.FINALE_RANGE - 1.0) * Math.sin(t * Math.PI / 2.0)))
					.add(cast.right.multiply(PizzaConfig.OUT_CURVE * Math.sin(t * Math.PI)));
			// 벽에 부딪히면 거기서 바로 돌아온다.
			if (GiantPins.isSolid(world, next.x, next.y, next.z)) {
				turn(cast, previous);
				next = previous;
			} else if (cast.leg >= PizzaConfig.OUT_TICKS) {
				turn(cast, next);
				strike(cast, previous, next, false);
				move(cast, next);
				return true;
			}
		} else {
			double t = Math.min(1.0, cast.leg / (double) PizzaConfig.BACK_TICKS);
			Vec3d home = owner.getPos().add(0.0, 1.1, 0.0);
			next = cast.apex.lerp(home, t * t * (3.0 - 2.0 * t))
					.add(cast.right.multiply(-PizzaConfig.BACK_CURVE * Math.sin(t * Math.PI)));
		}
		strike(cast, previous, next, cast.returning && cast.leg > 0);
		move(cast, next);
		if (cast.returning && cast.leg >= PizzaConfig.BACK_TICKS) {
			PizzaSkills.charge(owner, PizzaConfig.RETURN_TORQUE);
			PizzaSkills.send(owner, PizzaAnim.CATCH);
			ShearSkills.play(world, owner.getPos(), SoundEvents.ITEM_TRIDENT_RETURN, 1.2F, 1.0F);
			ShearSkills.play(world, owner.getPos(), SoundEvents.BLOCK_ANVIL_PLACE, 0.6F, 1.6F);
			HitFeel.shake(owner, 1.1F);
			return false;
		}
		return true;
	}

	private static void turn(Cast cast, Vec3d apex) {
		cast.returning = true;
		cast.leg = 0;
		cast.apex = apex;
		cast.struck.clear(); // 돌아오는 길에 한 번 더 벤다.
		ShearSkills.play(cast.world, apex, SoundEvents.ITEM_TRIDENT_RIPTIDE_1, 0.6F, 1.7F);
	}

	private static void move(Cast cast, Vec3d next) {
		cast.pos = next;
		cast.blade.setPosition(next.x, next.y, next.z);
		spin(cast);
		cast.world.spawnParticles(ParticleTypes.SWEEP_ATTACK, next.x, next.y, next.z, 1, 0.3, 0.05, 0.3, 0.0);
		cast.world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, next.x, next.y, next.z, 4, 0.6, 0.05, 0.6, 0.3);
		if (cast.age % 3 == 0) {
			ShearSkills.play(cast.world, next, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.9F, 0.8F);
		}
	}

	/** from → to 로 지나간 자리의 적을 벤다. 한 방향에 한 번씩 */
	private static void strike(Cast cast, Vec3d from, Vec3d to, boolean back) {
		PlayerEntity owner = cast.owner;
		ServerWorld world = cast.world;
		double radius = PizzaConfig.BLADE_RADIUS;
		for (LivingEntity target : Targets.find(world, owner, new Box(from, to).expand(radius + 1.0), false)) {
			Box box = target.getBoundingBox().expand(radius, radius * 0.6, radius);
			if (cast.struck.contains(target.getUuid()) || !ShearSkills.mayHit(owner, target)
					|| !(box.contains(from) || box.contains(to) || box.raycast(from, to).isPresent())
					|| !visible(world, owner, to, target)) {
				continue;
			}
			cast.struck.add(target.getUuid());
			float pierce = PizzaConfig.FINALE_PIERCE
					+ PizzaConfig.MEGA_DAMAGE * KitchenEnchants.level(cast.stack, KitchenEnchants.MEGA_CUTTER);
			if (!PizzaSkills.cut(world, owner, cast.stack, target, PizzaConfig.FINALE_DAMAGE, pierce,
					PizzaConfig.KNOCKBACK, PizzaSkills.torque(owner))) {
				continue;
			}
			if (target.isAlive()) {
				PizzaSkills.bleed(world, owner, target, PizzaConfig.FINALE_BLEED);
				Stuns.stunOnLanding(world, target, 3, PizzaConfig.FINALE_STUN);
			}
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 14, 0.3, 0.35, 0.3, 0.5);
			ShearSkills.play(world, at, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1.2F, back ? 1.2F : 0.8F);
			HitFeel.shake(owner, 0.7F);
		}
	}

	/** 날과 대상 사이가 벽으로 막혀 있으면 베지 못한다. */
	private static boolean visible(ServerWorld world, PlayerEntity owner, Vec3d blade, LivingEntity target) {
		return world.raycast(new net.minecraft.world.RaycastContext(blade, target.getBoundingBox().getCenter(),
				net.minecraft.world.RaycastContext.ShapeType.COLLIDER,
				net.minecraft.world.RaycastContext.FluidHandling.NONE, owner))
				.getType() == net.minecraft.util.hit.HitResult.Type.MISS;
	}
}
