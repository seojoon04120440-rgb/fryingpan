package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** F: 주방장의 만칼 난무. 환영 중식도 16자루가 돌다가 조준 지점에 꽂히고, 마지막에 거대 칼날이 떨어진다. */
public final class CleaverStorm {
	private static final class Storm {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack cleaver;
		int age;
		Vec3d aim;
		float power;
		final List<DisplayEntity.ItemDisplayEntity> blades = new ArrayList<>();
		final List<Vec3d> from = new ArrayList<>();
		final List<Vec3d> to = new ArrayList<>();
		DisplayEntity.ItemDisplayEntity giant;
	}

	private static final Map<UUID, Storm> STORMS = new HashMap<>();
	private static final Map<UUID, Integer> READY = new HashMap<>();

	private CleaverStorm() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(CleaverStorm::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			STORMS.values().forEach(CleaverStorm::cleanUp);
			STORMS.clear();
			READY.clear();
		});
	}

	public static boolean isActive(PlayerEntity player) {
		return STORMS.containsKey(player.getUuid());
	}

	private static ItemStack phantom() {
		ItemStack stack = new ItemStack(Items.IRON_INGOT);
		stack.set(DataComponentTypes.ITEM_MODEL, FryingPanMod.id("cleaver_phantom"));
		return stack;
	}

	static void tryStart(PlayerEntity player) {
		ItemStack cleaver = player.getMainHandStack();
		if (!(player.getWorld() instanceof ServerWorld world) || !player.isAlive() || player.isSpectator()
				|| !cleaver.isOf(FryingPanMod.CHINESE_CLEAVER) || isActive(player)) {
			return;
		}
		int now = world.getServer().getTicks();
		int ready = READY.getOrDefault(player.getUuid(), 0);
		// 서버를 다시 열면 틱이 0 부터라서, 터무니없이 먼 시각은 무시한다.
		if (now < ready && ready - now <= CleaverConfig.STORM_COOLDOWN) {
			player.sendMessage(Text.translatable("message.fryingpan.storm_wait", (ready - now + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		int enchant = KitchenEnchants.level(cleaver, KitchenEnchants.THOUSAND_BLADES);
		int cooldown = CleaverConfig.STORM_COOLDOWN - CleaverConfig.THOUSAND_TICKS * enchant;
		READY.put(player.getUuid(), now + cooldown);
		SkillCooldowns.start(player, FryingPanMod.CHINESE_CLEAVER, cooldown, true);
		player.stopUsingItem();

		Storm storm = new Storm();
		storm.owner = player;
		storm.world = world;
		storm.cleaver = cleaver;
		storm.power = 1.0F + CleaverConfig.THOUSAND_DAMAGE * enchant;
		storm.aim = aim(player);
		Vec3d forward = Vec3d.fromPolar(0.0F, player.getYaw());
		Vec3d right = Vec3d.fromPolar(0.0F, player.getYaw() + 90.0F);
		int count = CleaverConfig.STORM_BLADES;
		for (int i = 0; i < count; i++) {
			double angle = Math.toRadians(-115.0 + 230.0 * i / (count - 1));
			double radius = i % 2 == 0 ? 2.6 : 1.9;
			Vec3d pos = player.getPos().add(right.multiply(Math.sin(angle) * radius))
					.add(0.0, 1.5 + Math.cos(angle) * radius * 0.75, 0.0).subtract(forward.multiply(0.5));
			double around = Math.PI * 2.0 * i / count;
			double spread = i % 2 == 0 ? 1.8 : 0.8;
			storm.from.add(pos);
			storm.to.add(storm.aim.add(Math.cos(around) * spread, 0.35, Math.sin(around) * spread));
			DisplayEntity.ItemDisplayEntity blade = GiantPins.spawnProp(world, pos, 0.0F, phantom(), 0.9F);
			GiantPins.pose(blade, point(storm.to.get(i).subtract(pos)), 0.9F);
			storm.blades.add(blade);
		}
		STORMS.put(player.getUuid(), storm);
		CleaverFx.send(player, CleaverAnim.STORM, true);
		player.sendMessage(Text.translatable("message.fryingpan.storm").formatted(Formatting.RED), true);
		CleaverFx.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_RETURN, 1.4F, 0.8F);
	}

	/** 바라보는 곳(적 또는 블록). 허공이면 최대 거리 아래의 바닥 */
	private static Vec3d aim(PlayerEntity player) {
		Vec3d eye = player.getEyePos();
		Vec3d look = player.getRotationVector();
		HitResult block = player.raycast(CleaverConfig.STORM_AIM, 1.0F, false);
		double limit = block.getType() == HitResult.Type.MISS ? CleaverConfig.STORM_AIM : block.getPos().distanceTo(eye);
		Vec3d end = eye.add(look.multiply(limit));
		Vec3d best = null;
		double nearest = limit;
		for (LivingEntity target : Targets.find((ServerWorld) player.getWorld(), player,
				new Box(eye, end).expand(1.0), true)) {
			var hit = target.getBoundingBox().expand(0.4).raycast(eye, end);
			if (hit.isPresent() && hit.get().distanceTo(eye) < nearest) {
				nearest = hit.get().distanceTo(eye);
				best = target.getPos();
			}
		}
		if (best != null) {
			return best;
		}
		Vec3d point = block.getType() == HitResult.Type.MISS ? end : eye.add(look.multiply(Math.max(0.0, limit - 0.3)));
		for (int i = 0; i < 24 && !GiantPins.isSolid((ServerWorld) player.getWorld(), point.x, point.y - 0.2, point.z); i++) {
			point = point.add(0.0, -0.5, 0.0);
		}
		return point;
	}

	/** 칼끝(+Z)이 direction 을 향하는 회전 */
	private static Quaternionf point(Vec3d direction) {
		Vec3d d = direction.normalize();
		return new Quaternionf().rotationTo(new Vector3f(0.0F, 0.0F, 1.0F),
				new Vector3f((float) d.x, (float) d.y, (float) d.z));
	}

	private static void tick(MinecraftServer server) {
		STORMS.values().removeIf(storm -> {
			PlayerEntity owner = storm.owner;
			if (owner.isRemoved() || !owner.isAlive() || owner.getWorld() != storm.world) {
				cleanUp(storm);
				return true;
			}
			return !update(storm);
		});
	}

	private static boolean update(Storm storm) {
		int age = ++storm.age;
		ServerWorld world = storm.world;
		int launch = CleaverConfig.STORM_HOVER;
		int arrive = launch + CleaverConfig.STORM_FLIGHT;
		for (int i = 0; i < storm.blades.size(); i++) {
			DisplayEntity.ItemDisplayEntity blade = storm.blades.get(i);
			Vec3d from = storm.from.get(i);
			Vec3d to = storm.to.get(i);
			if (age <= launch) { // 제자리에서 빙글빙글
				float spin = (float) (age * Math.PI / 2.0 + i * 0.4);
				GiantPins.pose(blade, point(to.subtract(from)).rotateX(age == launch ? 0.0F : spin), 0.9F);
			} else if (age <= arrive) {
				Vec3d at = from.lerp(to, (age - launch) / (double) CleaverConfig.STORM_FLIGHT);
				blade.refreshPositionAndAngles(at.x, at.y, at.z, 0.0F, 0.0F);
				GiantPins.pose(blade, point(to.subtract(from)), 0.9F);
				world.spawnParticles(CleaverFx.SILVER, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
			}
		}
		int sinceArrive = age - arrive;
		if (sinceArrive >= 0 && sinceArrive % 2 == 0 && sinceArrive / 2 < CleaverConfig.STORM_HITS) {
			strike(storm, CleaverConfig.STORM_HIT_DAMAGE, CleaverConfig.STORM_RADIUS, false);
		}
		if (age == CleaverConfig.STORM_DROP_START) {
			Vec3d top = storm.aim.add(0.0, 9.0, 0.0);
			storm.giant = GiantPins.spawnProp(world, top, 0.0F, phantom(), 5.0F);
			GiantPins.pose(storm.giant, point(new Vec3d(0.0, -1.0, 0.001)), 5.0F);
			CleaverFx.play(world, storm.aim, SoundEvents.ITEM_TRIDENT_THUNDER, 0.8F, 1.3F);
		}
		if (storm.giant != null && age > CleaverConfig.STORM_DROP_START && age <= CleaverConfig.STORM_IMPACT) {
			double t = (age - CleaverConfig.STORM_DROP_START)
					/ (double) (CleaverConfig.STORM_IMPACT - CleaverConfig.STORM_DROP_START);
			storm.giant.refreshPositionAndAngles(storm.aim.x, storm.aim.y + 9.0 - 7.2 * t * t, storm.aim.z, 0.0F, 0.0F);
		}
		if (age == CleaverConfig.STORM_IMPACT) {
			strike(storm, CleaverConfig.STORM_FINAL_DAMAGE, CleaverConfig.STORM_FINAL_RADIUS, true);
			world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, storm.aim.x, storm.aim.y + 0.5, storm.aim.z, 1, 0.0, 0.0, 0.0, 0.0);
			for (int i = 0; i < 8; i++) {
				CleaverFx.crack(world, storm.aim, Vec3d.fromPolar(0.0F, i * 45.0F), CleaverConfig.STORM_FINAL_RADIUS);
			}
			CleaverFx.play(world, storm.aim, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.2F, 0.8F);
			CleaverFx.play(world, storm.aim, SoundEvents.BLOCK_ANVIL_LAND, 1.0F, 0.6F);
		}
		if (age >= CleaverConfig.STORM_END) {
			cleanUp(storm);
			return false;
		}
		return true;
	}

	private static void strike(Storm storm, float base, double radius, boolean launch) {
		ServerWorld world = storm.world;
		Box area = new Box(storm.aim, storm.aim).expand(radius + 1.0, 3.0, radius + 1.0);
		for (LivingEntity target : Targets.find(world, storm.owner, area, false)) {
			double dx = target.getX() - storm.aim.x;
			double dz = target.getZ() - storm.aim.z;
			if (Math.sqrt(dx * dx + dz * dz) > radius + target.getWidth() / 2.0
					|| (target instanceof PlayerEntity other && !storm.owner.shouldDamagePlayer(other))) {
				continue;
			}
			target.timeUntilRegen = 0;
			if (Strikes.hit(world, storm.owner, storm.cleaver, target, base * storm.power)) {
				CleaverBleed.add(world, storm.owner, CleaverSkills.level(storm.cleaver), target, CleaverConfig.BLEED_MAX);
				if (launch) {
					target.addVelocity(0.0, 0.6, 0.0);
				} else { // 연타 중에는 밀려나지 않게
					target.setVelocity(0.0, Math.min(target.getVelocity().y, 0.0), 0.0);
				}
				target.velocityModified = true;
			}
		}
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, storm.aim.x, storm.aim.y + 0.8, storm.aim.z, 4, 1.2, 0.5, 1.2, 0.0);
		CleaverFx.play(world, storm.aim, SoundEvents.ITEM_TRIDENT_HIT_GROUND, 0.8F, 1.2F);
	}

	private static void cleanUp(Storm storm) {
		storm.blades.forEach(GiantPins::remove);
		storm.blades.clear();
		if (storm.giant != null) {
			GiantPins.remove(storm.giant);
			storm.giant = null;
		}
	}
}
