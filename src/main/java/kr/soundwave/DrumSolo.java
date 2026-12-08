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
 * 드럼 궁극기 썬더 비트 (7.5초, 리듬 그 자체가 공격). 서 있으면 먼저 그 자리에 세트를 펼치고 앉는다.
 * 카운트인 1-2-3-4: 박마다 세트에서 점점 큰 고리가 퍼지고, 닿은 적에게 박자 표식(공명) + 둔화.
 * 4비트 그루브: 매 박 킥이 땅을 타고 바깥으로 퍼지는 충격파(지나가는 적을 띄움), 2·4박 스네어에 표식 달린 적 위에서 음파 구슬이 터지고,
 * 마디 첫 박(32·64틱) 크래시. 스네어 롤 크레셴도: 안으로 좁혀 드는 고리가 적을 끌어당긴다. 124틱 드롭: 모두 날려 보낸다.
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
		/** 박마다 퍼지는 킥 충격파: {시작 틱} 과 이미 맞은 적 */
		final List<Wave> waves = new ArrayList<>();

		Show(ServerWorld world, PlayerEntity player, int start, boolean performance) {
			this.world = world;
			this.player = player;
			this.start = start;
			this.performance = performance;
		}
	}

	private record Wave(int start, Set<LivingEntity> struck) {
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
		boolean beat = t % DrumConfig.SOLO_BEAT == 0;
		if (beat && t < DrumConfig.SOLO_ROLL_END && (t / DrumConfig.SOLO_BEAT) % 2 == 0) {
			Instruments.heal(world, player, DrumConfig.HEAL_SOLO_BAR, true);
		} else if (t == DrumConfig.SOLO_FINALE) {
			Instruments.heal(world, player, DrumConfig.HEAL_SOLO_FINALE, true);
		}
		waves(show, t);
		if (t < DrumConfig.SOLO_COUNT_END) {
			if (beat) { // 카운트인: 1, 2, 3, 4 박마다 더 큰 고리 + 머리 위 스틱 반짝임
				int n = t / DrumConfig.SOLO_BEAT + 1;
				double radius = 2.0 + n * 2.0;
				WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 1.0F, (float) radius * 2.0F, 8, new Quaternionf());
				Vec3d top = home.add(0.0, 2.6, 0.0);
				world.spawnParticles(ParticleTypes.END_ROD, top.x, top.y, top.z, 3 + n * 2, 0.15, 0.1, 0.15, 0.04);
				if (!show.performance) {
					for (LivingEntity target : GuitarSkills.targets(world, player, home.add(0.0, 0.8, 0.0), radius)) {
						if (DrumSkills.strike(world, player, target, DrumConfig.SOLO_COUNT_DAMAGE, 1)) {
							target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 1));
							Vec3d mark = target.getPos().add(0.0, target.getHeight() + 0.4, 0.0);
							world.spawnParticles(WaveFx.PALE, mark.x, mark.y, mark.z, 4, 0.1, 0.1, 0.1, 0.0);
						}
					}
				}
			}
		} else if (t < DrumConfig.SOLO_GROOVE_END) {
			if (t == 32 || t == 64) {
				crash(show, 1.0F);
			}
			if (beat) { // 매 박 킥: 땅을 타고 바깥으로 퍼지는 충격파
				show.waves.add(new Wave(t, new java.util.HashSet<>()));
				WaveFx.ring(world, home.add(0.0, 0.1, 0.0), 1.0F, (float) DrumConfig.SOLO_RANGE * 2.0F,
						DrumConfig.SOLO_WAVE_TICKS + 2, new Quaternionf());
			}
			if (t == 40 || t == 56 || t == 72) { // 2·4박 스네어: 표식 달린 적 위에서 음파 구슬이 터진다
				snare(show);
			}
			if (t >= 88 && t % 2 == 0) { // 마디 끝 탐 필: 세트 둘레를 한 바퀴 도는 작은 구슬
				double a = Math.toRadians(DrumSkills.flatYaw(player)) + (t - 88) * (Math.PI / 4.0);
				Vec3d at = home.add(-Math.sin(a) * 2.6, 1.0, Math.cos(a) * 2.6);
				if (show.performance) {
					world.spawnParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.02);
				} else {
					WaveFx.burst(world, at, 1.4, 2, false);
					hitAround(world, player, at, 2.0, DrumConfig.SOLO_COUNT_DAMAGE, 0.3F);
				}
			}
		} else if (t < DrumConfig.SOLO_ROLL_END) {
			if (t % 2 == 0) { // 스네어 롤 크레셴도: 바깥에서 세트로 좁혀 드는 고리, 적을 끌어당긴다
				float k = (t - DrumConfig.SOLO_GROOVE_END) / (float) (DrumConfig.SOLO_ROLL_END - DrumConfig.SOLO_GROOVE_END);
				if (t % 4 == 0) {
					WaveFx.ring(world, home.add(0.0, 0.15 + k * 1.5, 0.0), (float) DrumConfig.SOLO_RANGE * 2.0F, 1.5F, 5,
							new Quaternionf());
				}
				Vec3d up = home.add(0.0, 1.2 + k * 2.4, 0.0);
				world.spawnParticles(ParticleTypes.END_ROD, up.x, up.y, up.z, 2 + (int) (k * 6), 0.3, 0.1, 0.3, 0.03);
				if (!show.performance) {
					for (LivingEntity target : GuitarSkills.targets(world, player, home, DrumConfig.SOLO_RANGE)) {
						if (DrumSkills.strike(world, player, target, DrumConfig.SOLO_ROLL_DAMAGE, t % 8 == 0 ? 1 : 0)) {
							Vec3d pull = home.subtract(target.getPos());
							if (pull.lengthSquared() > 6.0) {
								target.addVelocity(pull.normalize().multiply(0.08 + k * 0.06));
								target.velocityModified = true;
							}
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
			WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 2.0F, (float) radius * 3.0F, 18, new Quaternionf());
			WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 1.0F, (float) radius * 2.0F, 12, new Quaternionf());
			WaveFx.ring(world, c, 1.0F, (float) radius * 2.2F, 14, new Quaternionf().rotationX((float) (Math.PI / 2)));
			if (show.performance) {
				WaveFx.sparkle(world, c, 3.5, 2);
				return;
			}
			WaveFx.burst(world, c, radius * 0.8, 8, true);
			world.spawnParticles(ParticleTypes.END_ROD, home.x, home.y + 0.3, home.z, 40, 3.0, 0.2, 3.0, 0.12);
			for (LivingEntity target : GuitarSkills.targets(world, player, c, radius)) {
				if (DrumSkills.strike(world, player, target, DrumConfig.SOLO_FINALE_DAMAGE, 2)) {
					GuitarSkills.push(target, home, 1.4F);
					target.addVelocity(0.0, 0.75, 0.0);
					target.velocityModified = true;
				}
			}
		}
	}

	/** 킥 충격파: 시작한 뒤 SOLO_WAVE_TICKS 동안 바깥으로 퍼지며, 파도 앞머리가 지나가는 적을 한 번씩 띄운다. */
	private static void waves(Show show, int t) {
		PlayerEntity player = show.player;
		Vec3d home = DrumSkills.floor(player);
		for (Wave wave : List.copyOf(show.waves)) {
			int age = t - wave.start();
			if (age > DrumConfig.SOLO_WAVE_TICKS) {
				show.waves.remove(wave);
				continue;
			}
			if (show.performance) {
				continue;
			}
			double front = 1.5 + age * (DrumConfig.SOLO_RANGE - 1.5) / DrumConfig.SOLO_WAVE_TICKS;
			for (LivingEntity target : GuitarSkills.targets(show.world, player, home.add(0.0, 0.6, 0.0), front)) {
				if (wave.struck().add(target)
						&& DrumSkills.strike(show.world, player, target, DrumConfig.SOLO_KICK_DAMAGE, 0)) {
					GuitarSkills.push(target, home, 0.35F);
					target.addVelocity(0.0, 0.32, 0.0);
					target.velocityModified = true;
					Vec3d at = target.getPos();
					show.world.spawnParticles(ParticleTypes.POOF, at.x, at.y + 0.1, at.z, 3, 0.3, 0.05, 0.3, 0.01);
				}
			}
		}
	}

	/** 스네어 백비트: 범위 안의 적마다 그 위에서 음파 구슬이 터진다 (공명 표식이 있으면 더 크게). */
	private static void snare(Show show) {
		ServerWorld world = show.world;
		PlayerEntity player = show.player;
		Vec3d home = DrumSkills.floor(player);
		WaveFx.ring(world, home.add(0.0, 1.0, 0.0), 0.8F, 7.0F, 6, new Quaternionf());
		if (show.performance) {
			WaveFx.sparkle(world, home.add(0.0, 1.4, 0.0), 2.0, 1);
			return;
		}
		for (LivingEntity target : GuitarSkills.targets(world, player, home, DrumConfig.SOLO_RANGE)) {
			boolean marked = Resonance.stacks(target) > 0;
			Vec3d at = target.getPos().add(0.0, target.getHeight() * 0.6, 0.0);
			WaveFx.burst(world, at, marked ? 1.6 : 1.1, 3, marked);
			if (DrumSkills.strike(world, player, target, DrumConfig.SOLO_SNARE_DAMAGE * (marked ? 1.3F : 1.0F), 1)) {
				target.addVelocity(0.0, 0.2, 0.0);
				target.velocityModified = true;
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
