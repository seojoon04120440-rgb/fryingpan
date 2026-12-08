package kr.soundwave;

import java.util.ArrayList;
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
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/**
 * 신디사이저 궁극기 오버드라이브 신스 피날레 (7.5초). 들고 다니면 먼저 그 자리에 건반을 펼친다.
 * 솟아오르는 아르페지오(건반 둘레를 돌며 오르는 구슬) → 16분음표 아르페지오(음 높이를 따라 부채꼴로 쏘는 구슬탄)와
 * 반 마디마다 화음 스탭(둘레 폭발 + 큰 구슬탄 부채꼴) → 라이저(좁혀 드는 고리, 둔화) → 드롭(둘레 폭발 + 앞으로 연쇄 폭발).
 * 연주자와 들은 파티원: 재생 + 힘(공격력) + 넉백 면역.
 */
public final class SynthSolo {
	static final Identifier STEADY = SoundwaveMod.id("synth_finale_steady");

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
	/** 16분음표 아르페지오: 부채꼴 안에서 쏘는 방향 (-1~1) */
	private static final float[] ARP = {-1.0F, -0.33F, 0.33F, 1.0F, 0.33F, -0.33F, 0.33F, 1.0F};

	private SynthSolo() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(SynthSolo::tick);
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
		if (!SynthSkills.holding(player) || playing(player) || player.isUsingItem()
				|| now < SynthSkills.soloReady(player, SynthSkills.performing(player))) {
			return false;
		}
		if (!SynthSkills.standing(player) && !SynthSkills.deploy(world, player)) {
			return false;
		}
		Inspect.cancel(player);
		boolean performance = SynthSkills.performing(player);
		Show show = new Show(world, player, now, performance);
		SHOWS.add(show);
		SynthSkills.startSolo(player, now, performance);
		SynthSkills.play(world, player, SynthSounds.SOLO, 3.0F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.SYNTH_SOLO);
		float range = (float) SynthConfig.SOLO_RANGE * 2.0F;
		show.rings.add(WaveFx.field(world, () -> SynthSkills.floor(player).add(0.0, 0.1, 0.0), range, SynthConfig.SOLO_TICKS));
		buff(show);
		SynthSkills.sync(player);
		return true;
	}

	private static void tick(MinecraftServer server) {
		for (Show show : List.copyOf(SHOWS)) {
			PlayerEntity player = show.player;
			int t = GuitarSkills.now(show.world) - show.start;
			if (!SynthSkills.holding(player) || !SynthSkills.standing(player) || player.getWorld() != show.world) {
				stop(show, true);
				continue;
			}
			if (t >= SynthConfig.SOLO_TICKS) {
				stop(show, false);
				continue;
			}
			if (t > 0) {
				step(show, t);
			}
			if (t % 10 == 0) {
				buff(show);
				SynthSkills.sync(player);
			}
		}
	}

	/** 연주자와 들은 파티원: 재생 + 힘 II + 넉백 면역 */
	private static void buff(Show show) {
		for (PlayerEntity p : SynthSkills.listeners(show.player)) {
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 40, 0, true, true));
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 40, 1, true, true));
			EntityAttributeInstance instance = p.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
			if (instance != null && !instance.hasModifier(STEADY)) {
				instance.addTemporaryModifier(new EntityAttributeModifier(STEADY, 1.0, EntityAttributeModifier.Operation.ADD_VALUE));
			}
			show.steady.add(p);
		}
	}

	private static void step(Show show, int t) {
		ServerWorld world = show.world;
		PlayerEntity player = show.player;
		Vec3d home = SynthSkills.floor(player);
		if (t % 16 == 0 && t < SynthConfig.SOLO_RISER_END) {
			Instruments.heal(world, player, SynthConfig.HEAL_SOLO_BAR, true);
		} else if (t == SynthConfig.SOLO_FINALE) {
			Instruments.heal(world, player, SynthConfig.HEAL_SOLO_FINALE, true);
		}
		if (t < SynthConfig.SOLO_RISE_END) {
			if (t % 2 == 0) { // 솟아오르는 아르페지오: 건반 둘레를 돌며 오르는 구슬
				float k = t / (float) SynthConfig.SOLO_RISE_END;
				double a = t * 0.55;
				Vec3d at = home.add(Math.cos(a) * 2.8, 0.6 + k * 2.6, Math.sin(a) * 2.8);
				if (show.performance) {
					world.spawnParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.02);
				} else {
					WaveFx.burst(world, at, 1.1, 2, false);
					hitAround(world, player, at, 2.0, SynthConfig.SOLO_RISE_DAMAGE);
				}
			}
		} else if (t < SynthConfig.SOLO_ARP_END) {
			int k = (t - SynthConfig.SOLO_RISE_END) % 16;
			if (k == 0) { // 반 마디마다 화음 스탭
				WaveFx.ring(world, home.add(0.0, 1.0, 0.0), 1.0F, 12.0F, 10, new Quaternionf());
				if (show.performance) {
					WaveFx.sparkle(world, home.add(0.0, 1.5, 0.0), 2.5, 1);
				} else {
					WaveFx.burst(world, home.add(0.0, 1.2, 0.0), 2.6, 4, true);
					hitAround(world, player, home.add(0.0, 1.0, 0.0), 4.5, SynthConfig.SOLO_STAB_DAMAGE);
					SynthSkills.fan(world, player, 5, 14.0F, 2.0, SynthConfig.SOLO_STAB_DAMAGE, true);
				}
			} else if (t % 2 == 0) { // 16분음표 아르페지오: 음 높이를 따라 부채꼴 안에서 쏜다
				float a = ARP[(k / 2) % ARP.length] * 30.0F;
				if (show.performance) {
					Vec3d at = player.getEyePos().add(Vec3d.fromPolar(0.0F, player.getYaw() + a).multiply(2.0));
					world.spawnParticles(ParticleTypes.NOTE, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, (k % 8) / 8.0);
				} else {
					SynthSkills.shoot(world, player, Vec3d.fromPolar(Math.max(-15.0F, Math.min(15.0F, player.getPitch())),
							player.getYaw() + a), 1.8, 7, 1.4, SynthConfig.SOLO_ARP_DAMAGE, k % 4 == 0 ? 1 : 0, false);
				}
			}
		} else if (t < SynthConfig.SOLO_RISER_END) {
			if (t % 4 == 0) { // 라이저: 바깥에서 좁혀 드는 고리, 둔화
				float k = (t - SynthConfig.SOLO_ARP_END) / (float) (SynthConfig.SOLO_RISER_END - SynthConfig.SOLO_ARP_END);
				WaveFx.ring(world, home.add(0.0, 0.2 + k * 2.0, 0.0), (float) SynthConfig.SOLO_RANGE * 2.0F, 1.5F, 6,
						new Quaternionf());
				Vec3d up = home.add(0.0, 1.5 + k * 2.0, 0.0);
				world.spawnParticles(ParticleTypes.END_ROD, up.x, up.y, up.z, 3 + (int) (k * 8), 0.4, 0.2, 0.4, 0.04);
				if (!show.performance) {
					for (LivingEntity target : GuitarSkills.targets(world, player, home, SynthConfig.SOLO_RANGE)) {
						if (SynthSkills.strike(world, player, target, SynthConfig.SOLO_RISER_DAMAGE, t % 8 == 0 ? 1 : 0)) {
							target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 2));
						}
					}
				}
			}
		} else if (t >= SynthConfig.SOLO_FINALE && t <= SynthConfig.SOLO_FINALE + 10 && (t - SynthConfig.SOLO_FINALE) % 2 == 0) {
			int n = (t - SynthConfig.SOLO_FINALE) / 2;            // 0~5: 앞으로 연쇄 폭발
			Vec3d dir = Vec3d.fromPolar(0.0F, player.getYaw());
			if (n == 0) {
				Vec3d c = home.add(0.0, 1.0, 0.0);
				WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 2.0F, (float) SynthConfig.SOLO_FINALE_RADIUS * 3.0F, 18,
						new Quaternionf());
				WaveFx.ring(world, c, 1.0F, (float) SynthConfig.SOLO_FINALE_RADIUS * 2.2F, 14,
						new Quaternionf().rotationX((float) (Math.PI / 2)));
				if (show.performance) {
					WaveFx.sparkle(world, c, 3.5, 2);
				} else {
					WaveFx.burst(world, c, SynthConfig.SOLO_FINALE_RADIUS * 0.7, 7, true);
					for (LivingEntity target : GuitarSkills.targets(world, player, c, SynthConfig.SOLO_FINALE_RADIUS)) {
						if (SynthSkills.strike(world, player, target, SynthConfig.SOLO_FINALE_DAMAGE, 2)) {
							GuitarSkills.push(target, home, 1.2F);
							target.addVelocity(0.0, 0.5, 0.0);
							target.velocityModified = true;
						}
					}
				}
			}
			Vec3d at = home.add(dir.multiply(2.5 + n * 2.2)).add(0.0, 1.0, 0.0);
			if (show.performance) {
				world.spawnParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 8, 0.4, 0.4, 0.4, 0.05);
			} else {
				WaveFx.burst(world, at, 2.6, 4, true);
				for (LivingEntity target : GuitarSkills.targets(world, player, at, 3.0)) {
					if (SynthSkills.strike(world, player, target, SynthConfig.SOLO_CHAIN_DAMAGE, 1)) {
						GuitarSkills.push(target, at, 0.8F);
						target.addVelocity(0.0, 0.4, 0.0);
						target.velocityModified = true;
					}
				}
			}
		}
	}

	private static void hitAround(ServerWorld world, PlayerEntity player, Vec3d at, double radius, float damage) {
		for (LivingEntity target : GuitarSkills.targets(world, player, at, radius)) {
			SynthSkills.strike(world, player, target, damage, 1);
		}
	}

	private static void stop(Show show, boolean early) {
		SHOWS.remove(show);
		show.rings.forEach(WaveFx.Fx::kill);
		unsteady(show);
		SynthSkills.endSolo(show.player);
		if (early) {
			StopSoundS2CPacket packet = new StopSoundS2CPacket(SynthSounds.SOLO.id(), SoundCategory.PLAYERS);
			for (ServerPlayerEntity viewer : PlayerLookup.tracking(show.player)) {
				viewer.networkHandler.sendPacket(packet);
			}
			if (show.player instanceof ServerPlayerEntity self) {
				self.networkHandler.sendPacket(packet);
			}
		}
		SynthSkills.sync(show.player);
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
