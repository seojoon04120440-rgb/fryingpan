package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** F: 블레이드 레인. 조준한 곳 하늘에 식칼을 원형으로 펼친 뒤 폭우처럼 쏟아붓는다. */
public final class KnifeRain {
	private static final class Blade {
		DisplayEntity.ItemDisplayEntity prop;
		Vec3d pos;
		double ground;
		int stuck;
	}

	private static final class Rain {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		Vec3d center;
		double height;
		int age;
		int hits;
		final List<Blade> blades = new ArrayList<>();
	}

	private static final Map<UUID, Rain> RAINS = new HashMap<>();

	private KnifeRain() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(KnifeRain::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			RAINS.values().forEach(KnifeRain::clear);
			RAINS.clear();
		});
	}

	/** 지금 쏟아지는 곳의 중심. 없으면 null */
	static Vec3d center(PlayerEntity player) {
		Rain rain = RAINS.get(player.getUuid());
		return rain == null || rain.owner != player ? null : rain.center;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !KnifeSkills.usable(player)
				|| RAINS.containsKey(player.getUuid())) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.KNIFE_BLOCK);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.knife_rain_wait", (left + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		SkillCooldowns.start(player, FryingPanMod.KNIFE_BLOCK, KnifeConfig.RAIN_COOLDOWN
				- KnifeConfig.STORM_COOLDOWN * KitchenEnchants.level(stack, KitchenEnchants.BLADE_STORM));
		Rain rain = new Rain();
		rain.owner = player;
		rain.world = world;
		rain.stack = stack;
		rain.center = aim(world, player);
		// 천장이 낮으면 그 아래에서 떨어진다.
		Vec3d low = rain.center.add(0.0, 0.5, 0.0);
		BlockHitResult ceiling = ray(world, player, low, low.add(0.0, KnifeConfig.RAIN_HEIGHT, 0.0));
		rain.height = ceiling.getType() == HitResult.Type.MISS ? KnifeConfig.RAIN_HEIGHT
				: Math.max(2.0, ceiling.getPos().y - rain.center.y - 0.5);
		RAINS.put(player.getUuid(), rain);
		KnifeSkills.send(player, KnifeAnim.RAIN);
		player.sendMessage(Text.translatable("message.fryingpan.knife_rain").formatted(Formatting.GOLD,
				Formatting.BOLD), true);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_RETURN, 1.2F, 0.7F);
		ShearSkills.play(world, rain.center, SoundEvents.BLOCK_ANVIL_PLACE, 0.6F, 1.8F);
	}

	private static BlockHitResult ray(ServerWorld world, PlayerEntity player, Vec3d from, Vec3d to) {
		return world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE, player));
	}

	/** 조준선의 적 발밑, 없으면 조준한 블록 앞의 바닥 */
	private static Vec3d aim(ServerWorld world, PlayerEntity player) {
		Vec3d eye = player.getEyePos();
		Vec3d far = eye.add(player.getRotationVector().multiply(KnifeConfig.RAIN_AIM));
		BlockHitResult block = ray(world, player, eye, far);
		Vec3d end = block.getType() == HitResult.Type.MISS ? far : block.getPos();
		Vec3d best = null;
		double nearest = Double.MAX_VALUE;
		for (LivingEntity target : Targets.find(world, player, new Box(eye, end).expand(1.0), true)) {
			var hit = target.getBoundingBox().expand(0.4).raycast(eye, end);
			if (hit.isPresent() && hit.get().squaredDistanceTo(eye) < nearest) {
				nearest = hit.get().squaredDistanceTo(eye);
				best = target.getPos();
			}
		}
		if (best != null) {
			return best;
		}
		Vec3d point = block.getType() == HitResult.Type.MISS ? end
				: end.add(player.getRotationVector().multiply(-0.3));
		BlockHitResult down = ray(world, player, point, point.add(0.0, -16.0, 0.0));
		return down.getType() == HitResult.Type.MISS ? point : down.getPos();
	}

	private static void tick(MinecraftServer server) {
		RAINS.values().removeIf(rain -> {
			PlayerEntity owner = rain.owner;
			if (owner.isRemoved() || !owner.isAlive() || owner.getWorld() != rain.world || !update(rain)) {
				clear(rain);
				return true;
			}
			return false;
		});
	}

	private static void clear(Rain rain) {
		rain.blades.forEach(blade -> {
			if (blade.prop != null) {
				GiantPins.remove(blade.prop);
				blade.prop = null;
			}
		});
	}

	private static boolean update(Rain rain) {
		int age = ++rain.age;
		ServerWorld world = rain.world;
		// 1. 하늘에 원형으로 펼치기
		int deployed = Math.min(KnifeConfig.RAIN_KNIVES,
				age * KnifeConfig.RAIN_KNIVES / KnifeConfig.RAIN_DEPLOY);
		while (rain.blades.size() < deployed) {
			deploy(rain, rain.blades.size());
		}
		// 2. 한 자루씩(틱마다 하나) 떨어뜨리기
		for (int i = 0; i < rain.blades.size(); i++) {
			Blade blade = rain.blades.get(i);
			int order = i * 17 % KnifeConfig.RAIN_KNIVES; // 여기저기 흩어져 떨어지게
			if (blade.prop == null || age < KnifeConfig.RAIN_START + order) {
				continue;
			}
			if (blade.stuck > 0) {
				if (--blade.stuck == 0) {
					GiantPins.remove(blade.prop);
					blade.prop = null;
				}
				continue;
			}
			double y = Math.max(blade.ground + 0.35, blade.pos.y - KnifeConfig.RAIN_FALL);
			blade.pos = new Vec3d(blade.pos.x, y, blade.pos.z);
			blade.prop.setPosition(blade.pos.x, blade.pos.y, blade.pos.z);
			if (y <= blade.ground + 0.35) {
				blade.stuck = KnifeConfig.STUCK_TICKS;
				world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, blade.pos.x, blade.ground + 0.1, blade.pos.z,
						4, 0.1, 0.05, 0.1, 0.35);
				if (order % 2 == 0) {
					ShearSkills.play(world, blade.pos, SoundEvents.ITEM_TRIDENT_HIT_GROUND, 0.7F,
							1.3F + (order % 5) * 0.1F);
				}
			}
		}
		// 3. 구역 안의 적에게 여러 번 피해
		if (age >= KnifeConfig.RAIN_FIRST_HIT && rain.hits < KnifeConfig.RAIN_HITS
				&& (age - KnifeConfig.RAIN_FIRST_HIT) % KnifeConfig.RAIN_HIT_INTERVAL == 0) {
			strike(rain, rain.hits++);
		}
		return rain.hits < KnifeConfig.RAIN_HITS || rain.blades.stream().anyMatch(blade -> blade.prop != null);
	}

	/** index 번째 칼의 자리: 안쪽 6, 가운데 12, 바깥 18 자루의 동심원 */
	private static void deploy(Rain rain, int index) {
		int ring = index < 6 ? 0 : index < 18 ? 1 : 2;
		int first = ring == 0 ? 0 : ring == 1 ? 6 : 18;
		int count = ring == 0 ? 6 : ring == 1 ? 12 : 18;
		double radius = KnifeConfig.RAIN_RADIUS * (ring == 0 ? 0.28 : ring == 1 ? 0.62 : 0.95);
		double angle = Math.PI * 2.0 * (index - first) / count + ring * 0.4;
		Blade blade = new Blade();
		blade.pos = rain.center.add(Math.cos(angle) * radius, rain.height, Math.sin(angle) * radius);
		Vec3d below = new Vec3d(blade.pos.x, rain.center.y - 6.0, blade.pos.z);
		BlockHitResult ground = ray(rain.world, rain.owner, blade.pos, below);
		blade.ground = ground.getType() == HitResult.Type.MISS ? rain.center.y : ground.getPos().y;
		int[] shapes = {KnifeBlockItem.CHEF_KNIFE, KnifeBlockItem.BREAD_KNIFE, KnifeBlockItem.PARING_KNIFE};
		blade.prop = GiantPins.spawnProp(rain.world, blade.pos, 0.0F, KnifeBlockItem.knife(shapes[index % 3]), 1.0F);
		GiantPins.pose(blade.prop, KnifeSkills.point(new Vec3d(0.0, -1.0, 0.001)), 1.0F);
		rain.blades.add(blade);
		if (index % 3 == 0) {
			rain.world.spawnParticles(ParticleTypes.END_ROD, blade.pos.x, blade.pos.y, blade.pos.z, 1, 0.0, 0.0, 0.0, 0.01);
		}
	}

	private static void strike(Rain rain, int hit) {
		ServerWorld world = rain.world;
		PlayerEntity owner = rain.owner;
		double radius = KnifeConfig.RAIN_RADIUS;
		Vec3d center = rain.center;
		float damage = KnifeConfig.RAIN_PIERCE
				+ KnifeConfig.STORM_PIERCE * KitchenEnchants.level(rain.stack, KitchenEnchants.BLADE_STORM);
		Box area = new Box(center, center).expand(radius + 1.0, 0.0, radius + 1.0)
				.stretch(0.0, rain.height, 0.0).stretch(0.0, -2.0, 0.0);
		for (LivingEntity target : Targets.find(world, owner, area, false)) {
			Vec3d at = target.getBoundingBox().getCenter();
			// 지붕 아래에 있으면 칼이 닿지 않는다.
			if (!ShearSkills.mayHit(owner, target)
					|| Math.hypot(at.x - center.x, at.z - center.z) > radius + target.getWidth() / 2.0
					|| ray(world, owner, new Vec3d(at.x, center.y + rain.height, at.z), at).getType() != HitResult.Type.MISS) {
				continue;
			}
			Strikes.weapon = rain.stack;
			boolean damaged = ShearSkills.pierce(world, owner, target, KnifeSkills.PIERCE, damage);
			Strikes.weapon = null;
			if (!damaged || !target.isAlive()) {
				continue;
			}
			CleaverBleed.add(world, owner, new CleaverBleed.ItemStackLevel(0), target, 1);
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, KnifeConfig.RAIN_SLOW, 2));
			if (hit == 0) {
				Stuns.stunOnLanding(world, target, 1, KnifeConfig.RAIN_STUN);
			}
			world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 4, 0.2, 0.3, 0.2, 0.0);
		}
		HitFeel.shake(owner, 0.3F);
	}
}
