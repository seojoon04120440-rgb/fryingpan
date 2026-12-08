package kr.soundwave;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import kr.soundwave.party.Party;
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
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/**
 * 드럼 궁극기 썬더러스 드럼 솔로 (7.5초). 서 있으면 먼저 그 자리에 세트를 펼치고 앉는다.
 * 탐 필인 → 더블 킥 폭풍(앞으로 연쇄하는 지면 구슬, 크래시 두 번) → 스네어 롤 크레셴도(솟아오르는 소용돌이) → 피날레.
 * 솔로 동안 연주자와 들은 파티원은 재생, 최대 공격 속도(성급함 III), 넉백 면역을 얻는다.
 */
public final class DrumSolo {
	static final Identifier STEADY = SoundwaveMod.id("thunder_solo_steady");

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

	private DrumSolo() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(DrumSolo::tick);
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
		if (!DrumSkills.holding(player) || playing(player) || player.isUsingItem()
				|| now < DrumSkills.soloReady(player, DrumSkills.performing(player))) {
			return false;
		}
		if (!DrumSkills.seated(player) && !DrumSkills.deploy(world, player)) {
			return false;
		}
		Inspect.cancel(player);
		boolean performance = DrumSkills.performing(player);
		Show show = new Show(world, player, now, performance);
		SHOWS.add(show);
		DrumSkills.startSolo(player, now, performance);
		DrumSkills.play(world, player, DrumSounds.SOLO, 3.0F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.DRUM_SOLO);
		float range = (float) DrumConfig.SOLO_RANGE * 2.0F;
		show.rings.add(WaveFx.field(world, () -> DrumSkills.floor(player).add(0.0, 0.1, 0.0), range, DrumConfig.SOLO_TICKS));
		crash(show, 1.0F);
		buff(show);
		DrumSkills.sync(player);
		return true;
	}

	private static void tick(MinecraftServer server) {
		for (Show show : List.copyOf(SHOWS)) {
			PlayerEntity player = show.player;
			int t = GuitarSkills.now(show.world) - show.start;
			if (!DrumSkills.holding(player) || !DrumSkills.seated(player) || player.getWorld() != show.world) {
				stop(show, true);
				continue;
			}
			if (t >= DrumConfig.SOLO_TICKS) {
				stop(show, false);
				continue;
			}
			if (t > 0) {
				step(show, t);
			}
			if (t % 10 == 0) {
				buff(show);
				DrumSkills.sync(player);
			}
		}
	}

	/** 연주자와 들은 파티원: 재생 + 최대 공격 속도 + 신속 + 넉백 면역 */
	private static void buff(Show show) {
		List<PlayerEntity> listeners = new ArrayList<>(Party.nearbyAllies(show.player, Instruments.HEAR_RANGE));
		listeners.add(show.player);
		for (PlayerEntity p : listeners) {
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 40, 0, true, true));
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, 40, 2, true, true));
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 40, 0, true, true));
			EntityAttributeInstance instance = p.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
			if (instance != null && !instance.hasModifier(STEADY)) {
				instance.addTemporaryModifier(new EntityAttributeModifier(STEADY, 1.0,
						EntityAttributeModifier.Operation.ADD_VALUE));
			}
			show.steady.add(p);
		}
	}

	private static void step(Show show, int t) {
		ServerWorld world = show.world;
		PlayerEntity player = show.player;
		Vec3d home = DrumSkills.floor(player);
		if (t % 16 == 0 && t < DrumConfig.SOLO_ROLL_END) {
			Instruments.heal(world, player, DrumConfig.HEAL_SOLO_BAR, true);
		} else if (t == DrumConfig.SOLO_FINALE) {
			Instruments.heal(world, player, DrumConfig.HEAL_SOLO_FINALE, true);
		}
		if (t == DrumConfig.SOLO_FILL_END || t == 64) {
			crash(show, 1.0F);
		}
		if (t < DrumConfig.SOLO_FILL_END) {
			if (t % 4 == 0) { // 탐 필인: 세트 둘레를 한 바퀴 도는 음파 구슬 (높은 탐 → 플로어 탐)
				double a = Math.toRadians(DrumSkills.flatYaw(player)) + (t / 4) * (Math.PI / 4.0);
				Vec3d at = home.add(-Math.sin(a) * 3.0, 0.9, Math.cos(a) * 3.0);
				if (show.performance) {
					world.spawnParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.02);
				} else {
					WaveFx.burst(world, at, 1.8, 3, false);
					hitAround(world, player, at, 2.2, DrumConfig.SOLO_TOM_DAMAGE, 0.4F);
				}
			}
		} else if (t < DrumConfig.SOLO_STORM_END) {
			if (t % 2 == 0) { // 더블 킥 폭풍: 앞으로 2~9블록을 거듭 휩쓰는 지면 구슬 연쇄
				Vec3d dir = DrumSkills.flatLook(player);
				Vec3d side = new Vec3d(dir.z, 0.0, -dir.x);
				int k = (t - DrumConfig.SOLO_FILL_END) / 2;
				double d = 2.0 + (k % 8);
				double s = ((k / 8) % 2 == 0 ? 1 : -1) * (k % 2 == 0 ? 0.8 : -0.8);
				Vec3d at = home.add(dir.multiply(d)).add(side.multiply(s));
				if (k % 8 == 0) {
					WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 0.6F, 5.0F, 7, new Quaternionf());
				}
				if (show.performance) {
					world.spawnParticles(ParticleTypes.END_ROD, at.x, at.y + 0.3, at.z, 2, 0.15, 0.05, 0.15, 0.02);
				} else {
					WaveFx.burst(world, at.add(0.0, 0.5, 0.0), 1.2, 2, false);
					for (LivingEntity target : GuitarSkills.targets(world, player, at.add(0.0, 0.6, 0.0), 1.6)) {
						if (DrumSkills.strike(world, player, target, DrumConfig.SOLO_KICK_DAMAGE, k % 4 == 0 ? 1 : 0)) {
							target.takeKnockback(0.25, -dir.x, -dir.z);
						}
					}
				}
			}
		} else if (t < DrumConfig.SOLO_ROLL_END) {
			if (t % 2 == 0) { // 스네어 롤 크레셴도: 세트 둘레를 돌며 솟아오르는 구슬, 적을 끌어당긴다
				float k = (t - DrumConfig.SOLO_STORM_END) / (float) (DrumConfig.SOLO_ROLL_END - DrumConfig.SOLO_STORM_END);
				double a = t * 0.9;
				double r = 3.4 - k * 1.4;
				Vec3d at = home.add(Math.cos(a) * r, 0.5 + k * 3.2, Math.sin(a) * r);
				if (show.performance) {
					world.spawnParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.02);
				} else {
					WaveFx.burst(world, at, 1.2 + k, 2, false);
					hitAround(world, player, at, 1.9, DrumConfig.SOLO_ROLL_DAMAGE, 0.0F);
					for (LivingEntity target : GuitarSkills.targets(world, player, home, DrumConfig.SOLO_RANGE)) {
						Vec3d pull = home.subtract(target.getPos());
						if (pull.lengthSquared() > 4.0) {
							target.addVelocity(pull.normalize().multiply(0.06));
							target.velocityModified = true;
						}
					}
				}
			}
		} else if (t == DrumConfig.SOLO_FINALE) {
			DrumSeatEntity seat = DrumSkills.seat(player);
			if (seat != null) {
				seat.hitCrash();
				seat.hitRide();
			}
			Vec3d c = home.add(0.0, 1.0, 0.0);
			double radius = DrumConfig.SOLO_FINALE_RADIUS;
			WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 2.0F, (float) radius * 3.2F, 18, new Quaternionf());
			WaveFx.ring(world, c, 1.0F, (float) radius * 2.2F, 14, new Quaternionf().rotationX((float) (Math.PI / 2)));
			if (show.performance) {
				WaveFx.sparkle(world, c, 3.5, 2);
				return;
			}
			WaveFx.burst(world, c, radius, 8, true);
			world.spawnParticles(ParticleTypes.END_ROD, home.x, home.y + 0.3, home.z, 40, 3.0, 0.2, 3.0, 0.12);
			for (LivingEntity target : GuitarSkills.targets(world, player, c, radius)) {
				if (DrumSkills.strike(world, player, target, DrumConfig.SOLO_FINALE_DAMAGE, 2)) {
					GuitarSkills.push(target, home, 1.4F);
					target.addVelocity(0.0, 0.7, 0.0);
					target.velocityModified = true;
				}
			}
		}
	}

	/** 크래시: 세트 둘레 사방으로 큰 고리 (공연 모드는 빛만) */
	private static void crash(Show show, float size) {
		ServerWorld world = show.world;
		PlayerEntity player = show.player;
		Vec3d home = DrumSkills.floor(player);
		DrumSeatEntity seat = DrumSkills.seat(player);
		if (seat != null) {
			seat.hitCrash();
		}
		WaveFx.ring(world, home.add(0.0, 0.15, 0.0), 1.0F, 12.0F * size, 12, new Quaternionf());
		if (show.performance) {
			WaveFx.sparkle(world, home.add(0.0, 1.6, 0.0), 2.5, 1);
			return;
		}
		WaveFx.burst(world, home.add(0.0, 1.2, 0.0), 3.5 * size, 5, true);
		hitAround(world, player, home.add(0.0, 1.0, 0.0), 5.0, DrumConfig.SOLO_CRASH_DAMAGE, 0.9F);
	}

	private static void hitAround(ServerWorld world, PlayerEntity player, Vec3d at, double radius, float damage,
			float knock) {
		for (LivingEntity target : GuitarSkills.targets(world, player, at, radius)) {
			if (DrumSkills.strike(world, player, target, damage, 1) && knock > 0.0F) {
				GuitarSkills.push(target, at, knock);
			}
		}
	}

	private static void stop(Show show, boolean early) {
		SHOWS.remove(show);
		show.rings.forEach(WaveFx.Fx::kill);
		unsteady(show);
		DrumSkills.endSolo(show.player);
		if (early) {
			StopSoundS2CPacket packet = new StopSoundS2CPacket(DrumSounds.SOLO.id(), SoundCategory.PLAYERS);
			for (ServerPlayerEntity viewer : PlayerLookup.tracking(show.player)) {
				viewer.networkHandler.sendPacket(packet);
			}
			if (show.player instanceof ServerPlayerEntity self) {
				self.networkHandler.sendPacket(packet);
			}
		}
		DrumSkills.sync(show.player);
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
