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

	private Instruments() {
	}

	static void register() {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(server -> LAST_HEAL.clear());
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register(
				(handler, server) -> LAST_HEAL.remove(handler.player.getUuid()));
	}

	/** 이 모드의 악기인가 (기타, 베이스, 드럼, 신디사이저, 바이올린) */
	public static boolean isInstrument(ItemStack stack) {
		return stack.isOf(SoundwaveMod.DISTORTION_GUITAR) || stack.isOf(SoundwaveMod.HEAVY_BASS)
				|| stack.isOf(SoundwaveMod.FULL_DRUM_KIT) || stack.isOf(SoundwaveMod.STAGE_SYNTH)
				|| stack.isOf(SoundwaveMod.CONCERT_VIOLIN);
	}

	/** 손에 든 악기로 연주할 수 있는가 */
	public static boolean holdingAny(PlayerEntity player) {
		return GuitarSkills.holding(player) || BassSkills.holding(player) || DrumSkills.holding(player)
				|| SynthSkills.holding(player) || ViolinSkills.holding(player);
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
