package kr.soundwave;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import kr.soundwave.party.Party;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;

/**
 * 모든 악기 무기가 함께 쓰는 연주: 소리를 내고, 그 소리를 들은 파티원(연주자 본인 제외)을 회복시킨다.
 * 앞으로 추가하는 악기도 소리는 반드시 play(...) 로 내면 저절로 회복이 붙는다.
 */
public final class Instruments {
	/** 이 거리 안의 파티원이 듣는다 */
	public static final double HEAR_RANGE = 24.0;
	/** 같은 사람은 이 틱 간격으로만 회복된다 (큰 회복은 예외) */
	public static final int HEAL_GAP = 8;

	private static final Map<UUID, Integer> LAST_HEAL = new HashMap<>();
	/** 우클릭을 누르고 있는 동안 울리는 긴 소리 (떼면 바로 끊는다) */
	private record Hum(PlayerEntity player, SoundEvent sound) {
	}

	private static final Map<UUID, Hum> HUMS = new HashMap<>();

	private Instruments() {
	}

	static void register() {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			LAST_HEAL.clear();
			HUMS.clear();
		});
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			LAST_HEAL.remove(handler.player.getUuid());
			HUMS.remove(handler.player.getUuid());
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (HUMS.isEmpty()) {
				return;
			}
			HUMS.values().removeIf(hum -> {
				if (hum.player.isUsingItem() && hum.player.isAlive() && !hum.player.isRemoved()) {
					return false;
				}
				stop(hum.player, hum.sound);
				return true;
			});
		});
	}

	/**
	 * 우클릭을 누르고 있는 동안의 소리 (레가토, 오버블로우, 글리산도, 빌드업, 하이노트, 스네어 롤): play 와 같지만, 우클릭을 떼거나 아이템을 바꾸면
	 * 남은 소리를 바로 끊는다 (1.7.1: 다 모으기 전에 떼면 소리가 끝까지 이어지던 것).
	 */
	public static void hum(ServerWorld world, PlayerEntity performer, SoundEvent sound, float volume, float pitch,
			float heal) {
		play(world, performer, sound, volume, pitch, heal);
		HUMS.put(performer.getUuid(), new Hum(performer, sound));
	}

	/** 지금 우클릭 소리가 울리고 있는가 (점검용) */
	public static boolean humming(PlayerEntity player) {
		return HUMS.containsKey(player.getUuid());
	}

	/** 연주자와 그 둘레에서 이 소리를 멈춘다 */
	public static void stop(PlayerEntity player, SoundEvent sound) {
		net.minecraft.network.packet.s2c.play.StopSoundS2CPacket packet =
				new net.minecraft.network.packet.s2c.play.StopSoundS2CPacket(sound.id(), SoundCategory.PLAYERS);
		for (net.minecraft.server.network.ServerPlayerEntity viewer
				: net.fabricmc.fabric.api.networking.v1.PlayerLookup.tracking(player)) {
			viewer.networkHandler.sendPacket(packet);
		}
		if (player instanceof net.minecraft.server.network.ServerPlayerEntity self) {
			self.networkHandler.sendPacket(packet);
		}
	}

	/** 이 모드의 악기인가 (기타, 베이스, 드럼, 신디사이저, 바이올린, 알토 색소폰, DJ, 보컬) */
	public static boolean isInstrument(ItemStack stack) {
		return stack.isOf(SoundwaveMod.DISTORTION_GUITAR) || stack.isOf(SoundwaveMod.HEAVY_BASS)
				|| stack.isOf(SoundwaveMod.FULL_DRUM_KIT) || stack.isOf(SoundwaveMod.STAGE_SYNTH)
				|| stack.isOf(SoundwaveMod.CONCERT_VIOLIN) || stack.isOf(SoundwaveMod.ALTO_SAXOPHONE)
				|| stack.isOf(SoundwaveMod.DJ_CONTROLLER) || stack.isOf(SoundwaveMod.VOCAL_MIC);
	}

	/** 손에 든 악기로 연주할 수 있는가 */
	public static boolean holdingAny(PlayerEntity player) {
		return GuitarSkills.holding(player) || BassSkills.holding(player) || DrumSkills.holding(player)
				|| SynthSkills.holding(player) || ViolinSkills.holding(player) || AltoSaxSkills.holding(player)
				|| DjSkills.holding(player) || VocalSkills.holding(player);
	}

	/** 연주자를 따라가는 소리 + 들은 파티원 회복 */
	public static void play(ServerWorld world, PlayerEntity performer, SoundEvent sound, float volume, float pitch,
			float heal) {
		world.playSoundFromEntity(null, performer, sound, SoundCategory.PLAYERS, volume, pitch);
		heal(world, performer, heal, false);
	}

	/**
	 * 연주를 들은 파티원 회복. big 이면 간격을 무시한다 (솔로 피날레 같은 큰 순간).
	 * @return 회복된 사람 수
	 */
	public static int heal(ServerWorld world, PlayerEntity performer, float amount, boolean big) {
		if (amount <= 0.0F) {
			return 0;
		}
		int now = world.getServer().getTicks();
		int healed = 0;
		for (PlayerEntity ally : Party.nearbyAllies(performer, HEAR_RANGE)) {
			Integer last = LAST_HEAL.get(ally.getUuid());
			if (!big && last != null && now - last < HEAL_GAP && now >= last) {
				continue;
			}
			LAST_HEAL.put(ally.getUuid(), now);
			if (ally.getHealth() < ally.getMaxHealth()) {
				ally.heal(amount);
				healed++;
				world.spawnParticles(ParticleTypes.HEART, ally.getX(), ally.getY() + ally.getHeight() + 0.3, ally.getZ(),
						big ? 3 : 1, 0.3, 0.1, 0.3, 0.0);
			}
			world.spawnParticles(ParticleTypes.NOTE, ally.getX(), ally.getY() + ally.getHeight() + 0.6, ally.getZ(), 1,
					0.3, 0.1, 0.3, world.random.nextDouble());
		}
		return healed;
	}
}
