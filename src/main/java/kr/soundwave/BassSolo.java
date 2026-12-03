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
 * 베이스 궁극기 딥 그루브: 심장 박동 공명. 약 7초 동안 슬랩·태핑 베이스 솔로가 울리고,
 * 반 마디마다 "쿵-쿵" 심장 박동에 맞춰 거대한 순백 음파 구슬이 연쇄로 터진다.
 * 태핑 런 동안 음파가 소용돌이치며 오르고, 마지막 초저음 피날레가 땅을 뒤흔든다.
 * 솔로 동안 연주자와 들은 파티원은 재생(지속 회복)과 넉백 면역(강인함)을 얻는다.
 */
public final class BassSolo {
	static final Identifier STEADY = SoundwaveMod.id("deep_groove_steady");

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

	private BassSolo() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(BassSolo::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> clear());
	}

	public static boolean playing(PlayerEntity player) {
		return SHOWS.stream().anyMatch(show -> show.player == player);
	}

	/** 솔로가 준 넉백 면역을 지금 갖고 있는가 */
	public static boolean steady(PlayerEntity player) {
		EntityAttributeInstance instance = player.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
		return instance != null && instance.hasModifier(STEADY);
	}

	public static boolean start(ServerWorld world, PlayerEntity player) {
		int now = GuitarSkills.now(world);
		if (!BassSkills.holding(player) || playing(player) || now < BassSkills.soloReady(player)) {
			return false;
		}
		Inspect.cancel(player);
		boolean performance = BassSkills.performing(player);
		Show show = new Show(world, player, now, performance);
		SHOWS.add(show);
		BassSkills.setSolo(player, now, now + (performance ? BassConfig.SOLO_TICKS : BassConfig.SOLO_COOLDOWN));
		BassSkills.play(world, player, BassSounds.SLAP_SOLO, 3.0F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.BASS_SOLO);
		float range = (float) BassConfig.SOLO_RANGE * 2.0F;
		show.rings.add(WaveFx.field(world, () -> player.getPos().add(0.0, 0.1, 0.0), range, BassConfig.SOLO_TICKS));
		WaveFx.ring(world, player.getPos().add(0.0, 0.2, 0.0), 1.0F, range, 12, new Quaternionf());
		buff(show);
		BassSkills.sync(player);
		return true;
	}

	private static void tick(MinecraftServer server) {
		for (Show show : List.copyOf(SHOWS)) {
			PlayerEntity player = show.player;
			int t = GuitarSkills.now(show.world) - show.start;
			if (!BassSkills.holding(player) || player.getWorld() != show.world) {
				stop(show, true);
				continue;
			}
			if (t >= BassConfig.SOLO_TICKS) {
				stop(show, false);
				continue;
			}
			step(show, t);
			if (t % 10 == 0) {
				buff(show);
				BassSkills.sync(player);
			}
		}
	}

	/** 연주자와 들은 파티원: 재생 + 넉백 면역 */
	private static void buff(Show show) {
		List<PlayerEntity> listeners = new ArrayList<>(Party.nearbyAllies(show.player, Instruments.HEAR_RANGE));
		listeners.add(show.player);
		for (PlayerEntity p : listeners) {
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 40, 0, true, true));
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
		Vec3d home = player.getPos();
		int p = t % BassConfig.SOLO_HALF_BAR;
		if (t > 0 && t < BassConfig.SOLO_GROOVE_END && p == 0) {
			Instruments.heal(world, player, BassConfig.HEAL_SOLO_BAR, true);
		} else if (t == BassConfig.SOLO_FINALE) {
			Instruments.heal(world, player, BassConfig.HEAL_SOLO_FINALE, true);
		}
		if (t < BassConfig.SOLO_GROOVE_END && (p == 0 || p == BassConfig.SOLO_DUB)) {
			// 심장 박동: 발밑에서 퍼지는 고리 (공연 모드도)
			WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 1.0F, p == 0 ? 9.0F : 6.0F, 8, new Quaternionf());
		}
		if (show.performance) {
			stage(show, t);
			return;
		}
		if (t < BassConfig.SOLO_GROOVE_END) {
			if (p == 0 || p == BassConfig.SOLO_DUB) {
				boolean lub = p == 0;
				double radius = lub ? 3.6 : 2.6;
				Vec3d at = beatSpot(world, player, t);
				WaveFx.burst(world, at, radius, lub ? 5 : 3, lub);
				hitAround(world, player, at, radius, lub ? BassConfig.SOLO_LUB_DAMAGE : BassConfig.SOLO_DUB_DAMAGE,
						lub ? 0.5F : 0.3F, lub);
			} else if (p == 12 || p == 14) {
				Vec3d at = beatSpot(world, player, t + 7);
				WaveFx.burst(world, at, 1.8, 2, false);
				hitAround(world, player, at, 1.8, BassConfig.SOLO_POP_DAMAGE, 0.15F, false);
			}
		} else if (t < BassConfig.SOLO_TAP_END) {
			if (t % 2 == 0) { // 태핑 런: 시전자 둘레를 돌며 솟아오르는 음파 구슬
				float k = (t - BassConfig.SOLO_GROOVE_END) / (float) (BassConfig.SOLO_TAP_END - BassConfig.SOLO_GROOVE_END);
				double a = t * 0.8;
				double r = 3.2 - k * 1.2;
				Vec3d at = home.add(Math.cos(a) * r, 0.4 + k * 3.0, Math.sin(a) * r);
				WaveFx.burst(world, at, 1.3, 2, false);
				hitAround(world, player, at, 1.8, BassConfig.SOLO_TAP_DAMAGE, 0.0F, false);
				for (LivingEntity target : GuitarSkills.targets(world, player, home, BassConfig.SOLO_RANGE)) {
					Vec3d pull = home.subtract(target.getPos());
					if (pull.lengthSquared() > 4.0) {
						target.addVelocity(pull.normalize().multiply(0.07));
						target.velocityModified = true;
					}
				}
			}
		} else if (t == BassConfig.SOLO_FINALE) {
			Vec3d c = home.add(0.0, 0.8, 0.0);
			double radius = BassConfig.SOLO_FINALE_RADIUS;
			WaveFx.burst(world, c, radius, 8, true);
			WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 2.0F, (float) radius * 3.2F, 18, new Quaternionf());
			WaveFx.ring(world, home.add(0.0, 1.0, 0.0), 1.0F, (float) radius * 2.2F, 14, new Quaternionf());
			world.spawnParticles(ParticleTypes.END_ROD, home.x, home.y + 0.3, home.z, 40, 3.0, 0.2, 3.0, 0.12);
			for (LivingEntity target : GuitarSkills.targets(world, player, c, radius)) {
				if (BassSkills.strike(world, player, target, BassConfig.SOLO_FINALE_DAMAGE, true)) {
					GuitarSkills.push(target, home, 1.4F);
					target.addVelocity(0.0, 0.7, 0.0);
					target.velocityModified = true;
				}
			}
		}
	}

	private static void hitAround(ServerWorld world, PlayerEntity player, Vec3d at, double radius, float damage,
			float knock, boolean strong) {
		for (LivingEntity target : GuitarSkills.targets(world, player, at, radius)) {
			if (BassSkills.strike(world, player, target, damage, strong) && knock > 0.0F) {
				GuitarSkills.push(target, at, knock);
			}
		}
	}

	/** 공연 모드: 박동에 맞춘 빛의 무대 (피해·끌어당김 없음) */
	private static void stage(Show show, int t) {
		ServerWorld world = show.world;
		Vec3d home = show.player.getPos();
		int p = t % BassConfig.SOLO_HALF_BAR;
		if (t < BassConfig.SOLO_GROOVE_END) {
			if (p == 0) {
				world.spawnParticles(ParticleTypes.NOTE, home.x, home.y + 2.4, home.z, 3, 0.8, 0.3, 0.8,
						world.random.nextDouble());
				WaveFx.sparkle(world, home.add(0.0, 1.0, 0.0), 2.0, 1);
			}
		} else if (t < BassConfig.SOLO_TAP_END && t % 2 == 0) {
			float k = (t - BassConfig.SOLO_GROOVE_END) / (float) (BassConfig.SOLO_TAP_END - BassConfig.SOLO_GROOVE_END);
			double a = t * 0.8;
			Vec3d at = home.add(Math.cos(a) * 2.5, 0.4 + k * 3.0, Math.sin(a) * 2.5);
			world.spawnParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.02);
		} else if (t == BassConfig.SOLO_FINALE) {
			Vec3d c = home.add(0.0, 1.0, 0.0);
			WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 1.0F, 16.0F, 18, new Quaternionf());
			WaveFx.ring(world, c, 1.0F, 10.0F, 16, new Quaternionf().rotationX((float) (Math.PI / 2)));
			WaveFx.sparkle(world, c, 3.5, 2);
		}
	}

	/** 박동마다 터질 자리: 범위 안의 적을 돌아가며 노리고, 없으면 시전자 둘레 곳곳 */
	private static Vec3d beatSpot(ServerWorld world, PlayerEntity player, int t) {
		List<LivingEntity> foes = GuitarSkills.targets(world, player, player.getPos(), BassConfig.SOLO_RANGE);
		if (!foes.isEmpty()) {
			LivingEntity target = foes.get((t / BassConfig.SOLO_DUB) % foes.size());
			return target.getPos().add(0.0, target.getHeight() * 0.5, 0.0);
		}
		double angle = t * 0.7 + world.random.nextDouble();
		double r = 3.0 + world.random.nextDouble() * (BassConfig.SOLO_RANGE - 4.0);
		return player.getPos().add(Math.cos(angle) * r, 0.6 + world.random.nextDouble() * 1.2, Math.sin(angle) * r);
	}

	static void shortenCooldown(ServerWorld world, PlayerEntity player) {
		int now = GuitarSkills.now(world);
		int ready = BassSkills.soloReady(player);
		int start = Math.max(BassSkills.soloStart(player), ready - BassConfig.SOLO_COOLDOWN);
		if (ready > now) {
			BassSkills.setSolo(player, BassSkills.soloStart(player), Math.min(ready, start + BassConfig.SOLO_TICKS));
		}
	}

	private static void stop(Show show, boolean early) {
		SHOWS.remove(show);
		show.rings.forEach(WaveFx.Fx::kill);
		unsteady(show);
		BassSkills.setSolo(show.player, -1, -1);
		if (early) {
			StopSoundS2CPacket packet = new StopSoundS2CPacket(BassSounds.SLAP_SOLO.id(), SoundCategory.PLAYERS);
			for (ServerPlayerEntity viewer : PlayerLookup.tracking(show.player)) {
				viewer.networkHandler.sendPacket(packet);
			}
			if (show.player instanceof ServerPlayerEntity self) {
				self.networkHandler.sendPacket(packet);
			}
		}
		BassSkills.sync(show.player);
	}

	private static void unsteady(Show show) {
		for (PlayerEntity p : show.steady) {
			if (SHOWS.stream().anyMatch(other -> other.steady.contains(p))) {
				continue; // 다른 베이스 솔로가 아직 지켜 주고 있다.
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
