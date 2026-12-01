package kr.fryingpan;

import java.util.ArrayList;
import java.util.Comparator;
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
import org.joml.Quaternionf;

/** F: 은박지를 넣고, 경고음이 세 번 울린 뒤 불안정한 플라즈마 구체를 쏜다. 닿으면 번개 폭풍과 대폭발. */
public final class MicrowaveFinale {
	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		int age;
		DisplayEntity.ItemDisplayEntity foil;
	}

	private static final class Orb {
		ServerWorld world;
		PlayerEntity owner;
		ItemStack stack;
		Vec3d pos;
		Vec3d velocity;
		int age;
		DisplayEntity.ItemDisplayEntity prop;
	}

	/** 폭발 뒤에 이어지는 번개 폭풍 (보이는 효과만) */
	private static final class Storm {
		ServerWorld world;
		Vec3d center;
		int age;
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();
	private static final Map<UUID, Integer> READY = new HashMap<>();
	private static final List<Orb> ORBS = new ArrayList<>();
	private static final List<Storm> STORMS = new ArrayList<>();

	private MicrowaveFinale() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(MicrowaveFinale::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			CASTS.values().forEach(MicrowaveFinale::drop);
			ORBS.forEach(orb -> GiantPins.remove(orb.prop));
			CASTS.clear();
			ORBS.clear();
			STORMS.clear();
			READY.clear();
		});
	}

	static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !MicrowaveSkills.usable(player)
				|| CASTS.containsKey(player.getUuid())) {
			return;
		}
		int now = world.getServer().getTicks();
		int ready = READY.getOrDefault(player.getUuid(), 0);
		// 서버를 다시 열면 틱이 0 부터라서, 터무니없이 먼 시각은 무시한다.
		if (now < ready && ready - now <= MicrowaveConfig.FOIL_COOLDOWN) {
			player.sendMessage(Text.translatable("message.fryingpan.foil_wait", (ready - now + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		int cooldown = MicrowaveConfig.FOIL_COOLDOWN
				- MicrowaveConfig.DEFROST_COOLDOWN * KitchenEnchants.level(stack, KitchenEnchants.QUICK_DEFROST);
		READY.put(player.getUuid(), now + cooldown);
		SkillCooldowns.start(player, FryingPanMod.MICROWAVE_CANNON, cooldown, true);
		player.stopUsingItem();
		MicrowaveSkills.stopBeam(player);

		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		cast.foil = GiantPins.spawnProp(world, hand(player, 0.0), player.getYaw(),
				MicrowaveSkills.prop(MicrowaveSkills.PROP_FOIL), 0.4F);
		CASTS.put(player.getUuid(), cast);
		MicrowaveSkills.heat(world, stack, MicrowaveConfig.CAST_END);
		MicrowaveSkills.send(player, MicrowaveAnim.FOIL);
		player.sendMessage(Text.translatable("message.fryingpan.foil").formatted(Formatting.GOLD), true);
		MicrowaveSkills.play(world, player.getPos(), SoundEvents.ITEM_ARMOR_EQUIP_CHAIN, 1.2F, 1.6F); // 부스럭
	}

	/** 왼손에서 포구 안으로. t 는 0(손) ~ 1(안) */
	private static Vec3d hand(PlayerEntity player, double t) {
		Vec3d left = Vec3d.fromPolar(0.0F, player.getYaw() - 90.0F);
		Vec3d from = player.getEyePos().add(player.getRotationVector().multiply(0.7)).add(left.multiply(0.55))
				.add(0.0, -0.45, 0.0);
		return from.lerp(MicrowaveSkills.muzzle(player), t).add(0.0, Math.sin(t * Math.PI) * 0.15, 0.0);
	}

	private static void drop(Cast cast) {
		if (cast.foil != null) {
			GiantPins.remove(cast.foil);
			cast.foil = null;
		}
	}

	/** 시전 진행. false 면 끝났다. */
	private static boolean update(Cast cast) {
		int age = ++cast.age;
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		if (cast.foil != null) {
			if (age < MicrowaveConfig.FOIL_TICKS) {
				double t = age / (double) MicrowaveConfig.FOIL_TICKS;
				Vec3d at = hand(owner, t * t);
				cast.foil.setPosition(at.x, at.y, at.z);
				GiantPins.pose(cast.foil, new Quaternionf().rotationXYZ(age * 0.3F, age * 0.5F, 0.0F), 0.4F);
			} else {
				drop(cast);
				MicrowaveSkills.play(world, owner.getPos(), SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE, 1.0F, 1.2F);
			}
		}
		for (int i = 0; i < MicrowaveConfig.BEEPS.length; i++) {
			if (age == MicrowaveConfig.BEEPS[i]) { // 삐- 삐- 삐-!!
				boolean last = i == MicrowaveConfig.BEEPS.length - 1;
				MicrowaveSkills.play(world, owner.getPos(), SoundEvents.BLOCK_NOTE_BLOCK_PLING, last ? 2.0F : 1.4F,
						last ? 2.0F : 1.7F);
				HitFeel.shake(owner, last ? 0.8F : 0.4F);
			}
		}
		if (age >= MicrowaveConfig.FOIL_TICKS && age < MicrowaveConfig.LAUNCH_TICK) {
			Vec3d at = MicrowaveSkills.muzzle(owner);
			world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 4 + (age - 14) / 2,
					0.15, 0.15, 0.15, 0.3);
		}
		if (age == MicrowaveConfig.LAUNCH_TICK) {
			launch(cast);
		}
		return age < MicrowaveConfig.CAST_END;
	}

	private static void launch(Cast cast) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		Orb orb = new Orb();
		orb.world = world;
		orb.owner = owner;
		orb.stack = cast.stack;
		orb.pos = owner.getEyePos();
		orb.velocity = owner.getRotationVector().multiply(MicrowaveConfig.ORB_SPEED);
		Vec3d shown = orb.pos.add(orb.velocity.normalize().multiply(1.6)).add(0.0, -0.3, 0.0);
		orb.prop = GiantPins.spawnProp(world, shown, owner.getYaw(), MicrowaveSkills.prop(MicrowaveSkills.PROP_ORB), 1.5F);
		ORBS.add(orb);
		MicrowaveSkills.ring(world, owner, cast.stack, false, owner.getEyePos(),
				owner.getRotationVector().multiply(1.0), 6.0, 0.8F, 0.5F, 3.0F);
		HitFeel.shake(owner, 1.4F);
		MicrowaveSkills.play(world, owner.getPos(), SoundEvents.ENTITY_BLAZE_SHOOT, 1.4F, 0.6F);
		MicrowaveSkills.play(world, owner.getPos(), SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, 1.0F, 0.8F);
	}

	/** 구체를 한 틱 날린다. false 면 터졌거나 사라졌다. */
	private static boolean fly(Orb orb) {
		ServerWorld world = orb.world;
		PlayerEntity owner = orb.owner;
		if (owner.isRemoved() || owner.getWorld() != world || orb.prop.isRemoved()) {
			return false;
		}
		orb.age++;
		Vec3d from = orb.pos;
		Vec3d to = from.add(orb.velocity);
		BlockHitResult block = world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE, owner));
		if (block.getType() != HitResult.Type.MISS) {
			to = block.getPos();
		}
		Vec3d point = null;
		for (LivingEntity target : Targets.find(world, owner, new Box(from, to).expand(1.5), false)) {
			Box box = target.getBoundingBox().expand(MicrowaveConfig.ORB_TOUCH);
			Vec3d at = box.contains(from) ? from : box.raycast(from, to).orElse(null);
			if (at != null && MicrowaveSkills.mayHit(owner, target)
					&& (point == null || from.squaredDistanceTo(at) < from.squaredDistanceTo(point))) {
				point = at;
			}
		}
		if (point == null && (block.getType() != HitResult.Type.MISS || orb.age >= MicrowaveConfig.ORB_LIFE)) {
			point = to.subtract(orb.velocity.normalize().multiply(0.25));
		}
		if (point != null) {
			blast(orb, point);
			return false;
		}
		orb.pos = to;
		// 불안정하게 부풀었다 줄었다 하며 구른다.
		float size = 1.5F + (float) Math.sin(orb.age * 1.7) * 0.3F;
		orb.prop.setPosition(to.x, to.y - 0.3, to.z);
		GiantPins.pose(orb.prop, new Quaternionf().rotationXYZ(orb.age * 0.45F, orb.age * 0.7F, orb.age * 0.2F), size);
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, to.x, to.y, to.z, 10, 0.5, 0.5, 0.5, 0.4);
		world.spawnParticles(MicrowaveSkills.ORANGE, to.x, to.y, to.z, 5, 0.4, 0.4, 0.4, 0.0);
		if (orb.age % 4 == 0) {
			MicrowaveSkills.play(world, to, SoundEvents.BLOCK_BEACON_AMBIENT, 1.2F, 2.0F);
		}
		return true;
	}

	private static void blast(Orb orb, Vec3d at) {
		ServerWorld world = orb.world;
		PlayerEntity owner = orb.owner;
		double radius = MicrowaveConfig.BLAST_RADIUS;
		float damage = MicrowaveConfig.BLAST_DAMAGE
				+ MicrowaveConfig.MAGNETRON_BLAST * KitchenEnchants.level(orb.stack, KitchenEnchants.MAGNETRON);
		List<LivingEntity> caught = Targets.find(world, owner, new Box(at, at).expand(radius + 1.5), false).stream()
				.filter(target -> {
					Box box = target.getBoundingBox();
					Vec3d closest = new Vec3d(Math.max(box.minX, Math.min(at.x, box.maxX)),
							Math.max(box.minY, Math.min(at.y, box.maxY)), Math.max(box.minZ, Math.min(at.z, box.maxZ)));
					return closest.distanceTo(at) <= radius && MicrowaveSkills.mayHit(owner, target);
				})
				.sorted(Comparator.comparingDouble(target -> target.squaredDistanceTo(at)))
				.toList();
		int index = 0;
		for (LivingEntity target : caught) {
			if (!MicrowaveSkills.damage(world, owner, target, MicrowaveSkills.MICROWAVE, damage) || !target.isAlive()) {
				continue;
			}
			target.setOnFireFor(4);
			Stuns.stun(world, target, MicrowaveConfig.BLAST_STUN);
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, MicrowaveConfig.BLAST_SLOW, 2));
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, MicrowaveConfig.BLAST_BLIND, 0));
			// 가까운 적부터 차례로 과열 폭발
			Overheat.burst(world, owner, orb.stack, target,
					MicrowaveConfig.CHAIN_DELAY + MicrowaveConfig.CHAIN_GAP * index++, false);
		}
		Storm storm = new Storm();
		storm.world = world;
		storm.center = at;
		STORMS.add(storm);
		world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 2, 0.8, 0.3, 0.8, 0.0);
		world.spawnParticles(ParticleTypes.FLASH, at.x, at.y + 0.5, at.z, 3, 0.5, 0.3, 0.5, 0.0);
		world.spawnParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 120, 1.2, 0.6, 1.2, 0.28);
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 150, 1.5, 1.0, 1.5, 1.2);
		MicrowaveSkills.play(world, at, SoundEvents.ENTITY_GENERIC_EXPLODE, 2.0F, 0.6F);
		MicrowaveSkills.play(world, at, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1.2F, 1.4F);
		HitFeel.shake(owner, 2.0F);
	}

	/** 번개 폭풍과 연쇄 폭발. false 면 끝났다. */
	private static boolean rage(Storm storm) {
		int age = ++storm.age;
		ServerWorld world = storm.world;
		if (age % 2 == 0) {
			for (int bolt = 0; bolt < 3; bolt++) {
				double angle = world.random.nextDouble() * Math.PI * 2.0;
				double reach = Math.sqrt(world.random.nextDouble()) * MicrowaveConfig.BLAST_RADIUS;
				double x = storm.center.x + Math.cos(angle) * reach;
				double z = storm.center.z + Math.sin(angle) * reach;
				// 지그재그로 내리치는 번개
				for (double y = 0.0; y < 4.0; y += 0.25) {
					x += (world.random.nextDouble() - 0.5) * 0.22;
					z += (world.random.nextDouble() - 0.5) * 0.22;
					world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, x, storm.center.y - 0.5 + y, z, 2,
							0.02, 0.05, 0.02, 0.0);
				}
			}
		}
		if (age % 6 == 0) {
			double angle = age * 1.9;
			Vec3d at = storm.center.add(Math.cos(angle) * 3.5, 0.2, Math.sin(angle) * 3.5);
			world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
			world.spawnParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 30, 0.5, 0.4, 0.5, 0.1);
			MicrowaveSkills.play(world, at, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.0F, 1.0F + age * 0.02F);
			MicrowaveSkills.play(world, at, SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, 0.8F, 1.5F);
		}
		return age < MicrowaveConfig.STORM_TICKS;
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			// 넣는 중에 바꿔 들거나 기절하면 취소된다.
			if (owner.isRemoved() || owner.getWorld() != cast.world || !MicrowaveSkills.usable(owner)
					|| owner.getMainHandStack() != cast.stack || !update(cast)) {
				drop(cast);
				CASTS.remove(owner.getUuid(), cast);
			}
		}
		for (Orb orb : List.copyOf(ORBS)) {
			if (!fly(orb)) {
				GiantPins.remove(orb.prop);
				ORBS.remove(orb);
			}
		}
		STORMS.removeIf(storm -> !rage(storm));
	}
}
