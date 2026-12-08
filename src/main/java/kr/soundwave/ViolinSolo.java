package kr.soundwave;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.StopSoundS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/**
 * 바이올린 궁극기 파가니니 카덴차 (7.5초): 초고속 솔로 연주.
 * 솟구치는 음계 런(4틱마다 유도 구슬) → 현을 건너뛰는 아르페지오(2틱마다 앞쪽 적을 쫓아가 터지고 옆 적에게 옮겨 붙는 구슬,
 * 반 마디마다 겹음 고리) → 트릴(둘레로 좁혀 드는 하얀 고리) → 최고음 E6(앞쪽 적 모두에게 구슬 + 큰 폭발).
 * 연주자와 들은 파티원: 계속 회복 + 재생 + 힘(공격력) + 넉백 면역, 그리고 둘레 적의 공명이 1초마다 한 겹씩 증폭된다.
 */
public final class ViolinSolo {
	static final Identifier STEADY = SoundwaveMod.id("violin_cadenza_steady");

	private static final class Show {
		final ServerWorld world;
		final PlayerEntity player;
		final int start;
		final boolean performance;
		final List<WaveFx.Fx> rings = new ArrayList<>();
		final Set<PlayerEntity> steady = new LinkedHashSet<>();

		Show(ServerWorld world, PlayerEntity player, int start, boolean performance) {
			this.world = world;
			this.player = player;
			this.start = start;
			this.performance = performance;
		}
	}

	private static final List<Show> SHOWS = new ArrayList<>();
	/** 아르페지오: 쏘는 방향 (현 G-D-A-E-A-D-A-E 를 따라 부채꼴 왼쪽→오른쪽, -1~1) */
	private static final float[] ARP = {-1.0F, -0.33F, 0.33F, 1.0F, 0.33F, -0.33F, 0.33F, 1.0F};

	private ViolinSolo() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(ViolinSolo::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> clear());
	}

	public static boolean playing(PlayerEntity player) {
		return SHOWS.stream().anyMatch(show -> show.player == player);
	}

	public static boolean steady(PlayerEntity player) {
		EntityAttributeInstance instance = player.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
		return instance != null && instance.hasModifier(STEADY);
	}

	public static boolean start(ServerWorld world, PlayerEntity player) {
		int now = GuitarSkills.now(world);
		if (!ViolinSkills.holding(player) || playing(player) || player.isUsingItem()
				|| now < ViolinSkills.soloReady(player, ViolinSkills.performing(player))) {
			return false;
		}
		Inspect.cancel(player);
		boolean performance = ViolinSkills.performing(player);
		Show show = new Show(world, player, now, performance);
		SHOWS.add(show);
		ViolinSkills.startSolo(player, now, performance);
		ViolinSkills.play(world, player, ViolinSounds.SOLO, 3.0F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.VIOLIN_SOLO);
		show.rings.add(WaveFx.field(world, () -> player.getPos().add(0.0, 0.1, 0.0), (float) ViolinConfig.SOLO_RANGE,
				ViolinConfig.SOLO_TICKS));
		buff(show);
		ViolinSkills.sync(player);
		return true;
	}

	private static void tick(MinecraftServer server) {
		for (Show show : List.copyOf(SHOWS)) {
			PlayerEntity player = show.player;
			int t = GuitarSkills.now(show.world) - show.start;
			if (!ViolinSkills.holding(player) || player.getWorld() != show.world) {
				stop(show, true);
				continue;
			}
			if (t >= ViolinConfig.SOLO_TICKS) {
				stop(show, false);
				continue;
			}
			if (t > 0) {
				step(show, t);
			}
			if (t % 10 == 0) {
				buff(show);
				ViolinSkills.sync(player);
			}
			if (t % 20 == 10 && !show.performance) {
				amplify(show);
			}
		}
	}

	/** 연주자와 들은 파티원: 재생 + 힘 + 넉백 면역 */
	private static void buff(Show show) {
		for (PlayerEntity p : ViolinSkills.listeners(show.player)) {
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 40, 0, true, true));
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 40, 1, true, true));
			EntityAttributeInstance instance = p.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
			if (instance != null && !instance.hasModifier(STEADY)) {
				instance.addTemporaryModifier(new EntityAttributeModifier(STEADY, 1.0, EntityAttributeModifier.Operation.ADD_VALUE));
			}
			show.steady.add(p);
		}
	}

	/** 공명 증폭: 둘레에서 이미 공명이 걸린 적은 한 겹 더 (일렉기타·베이스가 더 세게 터뜨린다) */
	private static void amplify(Show show) {
		for (LivingEntity target : GuitarSkills.targets(show.world, show.player, show.player.getPos(), ViolinConfig.SOLO_RANGE)) {
			if (Resonance.stacks(target) > 0) {
				Resonance.add(target, 1);
				Vec3d c = target.getBoundingBox().getCenter();
				show.world.spawnParticles(WaveFx.PALE, c.x, c.y + 0.6, c.z, 4, 0.2, 0.2, 0.2, 0.0);
			}
		}
	}

	private static void step(Show show, int t) {
		ServerWorld world = show.world;
		PlayerEntity player = show.player;
		Vec3d home = player.getPos();
		Vec3d bow = ViolinSkills.bowPoint(player);
		// 회복: 솔로 내내 4틱마다 조금씩 (트릴은 2틱마다), 반 마디마다 크게, 최고음에서 가장 크게
		if (t == ViolinConfig.SOLO_FINALE) {
			Instruments.heal(world, player, ViolinConfig.HEAL_SOLO_FINALE, true);
		} else if (t % 16 == 0 && t < ViolinConfig.SOLO_TRILL_END) {
			Instruments.heal(world, player, ViolinConfig.HEAL_SOLO_BAR, true);
		} else if (t % (t >= ViolinConfig.SOLO_ARP_END && t < ViolinConfig.SOLO_TRILL_END ? 2 : 4) == 0) {
			Instruments.heal(world, player, ViolinConfig.HEAL_SOLO_TRILL, true);
		}
		if (t < ViolinConfig.SOLO_RUN_END) {
			// 솟구치는 음계 런: 활 둘레를 감아 오르는 빛, 4틱마다 앞쪽 적을 쫓는 구슬
			double a = t * 0.8;
			float k = t / (float) ViolinConfig.SOLO_RUN_END;
			Vec3d at = bow.add(Math.cos(a) * 0.9, k * 1.6, Math.sin(a) * 0.9);
			world.spawnParticles(WaveFx.PALE, at.x, at.y, at.z, 2, 0.04, 0.04, 0.04, 0.0);
			if (t % 4 == 0) {
				orb(show, (t / 4 % 2 == 0 ? -1 : 1) * 25.0F, 1.6, ViolinConfig.SOLO_ORB_DAMAGE, 1);
			}
		} else if (t < ViolinConfig.SOLO_ARP_END) {
			int k = (t - ViolinConfig.SOLO_RUN_END) % 16;
			if (k == 0) { // 반 마디마다 겹음: 앞으로 퍼지는 큰 고리 두 겹
				Vec3d look = Vec3d.fromPolar(0.0F, player.getYaw());
				WaveFx.ring(world, bow, 0.6F, 6.0F, 9, ViolinSkills.facing(look));
				WaveFx.ring(world, home.add(0.0, 0.15, 0.0), 1.0F, 10.0F, 10, new Quaternionf());
				if (show.performance) {
					WaveFx.sparkle(world, bow, 1.6, 1);
				}
			}
			if (t % 2 == 0) {
				orb(show, ARP[(k / 2) % ARP.length] * 35.0F, 1.7, ViolinConfig.SOLO_ORB_DAMAGE, k == 0 ? 2 : 1);
			}
		} else if (t < ViolinConfig.SOLO_TRILL_END) {
			if (t % 3 == 0) { // 트릴: 바깥에서 좁혀 드는 하얀 고리, 활 둘레 반짝임
				float k = (t - ViolinConfig.SOLO_ARP_END) / (float) (ViolinConfig.SOLO_TRILL_END - ViolinConfig.SOLO_ARP_END);
				WaveFx.ring(world, home.add(0.0, 0.2 + k * 1.8, 0.0), (float) ViolinConfig.SOLO_RANGE * 1.4F, 1.2F, 6,
						new Quaternionf());
				world.spawnParticles(ParticleTypes.END_ROD, bow.x, bow.y, bow.z, 2 + (int) (k * 6), 0.3, 0.3, 0.3, 0.03);
			}
		} else if (t == ViolinConfig.SOLO_FINALE) {
			// 최고음 E6: 앞쪽(부채꼴 120도) 적 하나하나에게 구슬, 활 앞에서 큰 폭발
			Vec3d look = Vec3d.fromPolar(0.0F, player.getYaw());
			WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 2.0F, (float) ViolinConfig.SOLO_RANGE * 1.8F, 18, new Quaternionf());
			WaveFx.ring(world, bow, 1.0F, 12.0F, 14, ViolinSkills.facing(look));
			if (show.performance) {
				WaveFx.sparkle(world, bow, 3.0, 2);
				return;
			}
			Vec3d front = bow.add(look.multiply(2.5));
			WaveFx.burst(world, front, 3.0, 5, true);
			for (LivingEntity target : GuitarSkills.targets(world, player, front, 3.5)) {
				ViolinSkills.strike(world, player, target, ViolinConfig.SOLO_FINALE_DAMAGE, 2);
			}
			List<LivingEntity> ahead = GuitarSkills.targets(world, player, home, ViolinConfig.SOLO_RANGE).stream()
					.filter(e -> e.getPos().subtract(home).normalize().dotProduct(look) > 0.5)
					.sorted(Comparator.comparingDouble(e -> e.squaredDistanceTo(home))).limit(12).toList();
			for (int i = 0; i < ahead.size(); i++) {
				ViolinSkills.Orb orb = ViolinSkills.launch(world, player, bow, ahead.get(i).getBoundingBox().getCenter()
						.subtract(bow).normalize().multiply(1.6), 20, 2.0, ViolinConfig.SOLO_FINALE_DAMAGE, 2, true);
				if (orb != null) {
					orb.homing = ahead.get(i);
					orb.turn = 0.5F;
					orb.chain = 1;
				}
			}
		}
	}

	/**
	 * 앞쪽으로 구슬 하나: 시선에서 spread 도 옆으로 출발해 가장 가까운 앞쪽 적을 쫓아간다 (없으면 곧게).
	 * 터지면 옆 적에게 작은 구슬이 옮겨 붙는다 (연쇄 폭발). 공연 모드는 음표만.
	 */
	private static void orb(Show show, float spread, double speed, float damage, int stacks) {
		PlayerEntity player = show.player;
		Vec3d bow = ViolinSkills.bowPoint(player);
		Vec3d dir = Vec3d.fromPolar(MathHelper.clamp(player.getPitch(), -20.0F, 20.0F), player.getYaw() + spread);
		if (show.performance) {
			Vec3d at = bow.add(dir.multiply(1.5));
			show.world.spawnParticles(ParticleTypes.NOTE, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, show.world.random.nextDouble());
			return;
		}
		Vec3d look = player.getRotationVec(1.0F);
		LivingEntity target = GuitarSkills.targets(show.world, player, player.getEyePos(), ViolinConfig.SOLO_RANGE).stream()
				.filter(e -> e.getEyePos().subtract(player.getEyePos()).normalize().dotProduct(look) > 0.3)
				.min(Comparator.comparingDouble(e -> e.squaredDistanceTo(player))).orElse(null);
		ViolinSkills.Orb orb = ViolinSkills.launch(show.world, player, bow, dir.multiply(speed), 22, 1.6, damage, stacks, false);
		if (orb != null) {
			orb.homing = target;
			orb.chain = ViolinConfig.SOLO_CHAIN_JUMPS;
		}
	}

	private static void stop(Show show, boolean early) {
		SHOWS.remove(show);
		show.rings.forEach(WaveFx.Fx::kill);
		unsteady(show);
		ViolinSkills.endSolo(show.player);
		if (early) {
			StopSoundS2CPacket packet = new StopSoundS2CPacket(ViolinSounds.SOLO.id(), SoundCategory.PLAYERS);
			for (ServerPlayerEntity viewer : PlayerLookup.tracking(show.player)) {
				viewer.networkHandler.sendPacket(packet);
			}
			if (show.player instanceof ServerPlayerEntity self) {
				self.networkHandler.sendPacket(packet);
			}
		}
		ViolinSkills.sync(show.player);
	}

	private static void unsteady(Show show) {
		for (PlayerEntity p : show.steady) {
			if (SHOWS.stream().anyMatch(other -> other.steady.contains(p))) {
				continue;
			}
			EntityAttributeInstance instance = p.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
			if (instance != null) {
				instance.removeModifier(STEADY);
			}
		}
		show.steady.clear();
	}

	public static void clear() {
		for (Show show : List.copyOf(SHOWS)) {
			SHOWS.remove(show);
			unsteady(show);
		}
	}
}
