package kr.relic.blade;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import kr.relic.dialogue.DialogueManager;
import kr.relic.dialogue.DialogueTrigger;
import kr.relic.net.RelicNet;
import kr.relic.registry.RelicItems;
import kr.relic.registry.RelicSounds;
import kr.relic.util.Freeze;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.MathHelper;

/**
 * 진화 연출 (게이지 100% 에서 웅크리고 우클릭). 길이 {@link BladeConfig#EVOLVE_LENGTH} 틱.
 *
 * <p>검을 치켜들고(모션 EVOLVE) 붉은 데이터 입자가 빨려 들어가다가, {@link BladeConfig#EVOLVE_SWAP} 틱에
 * 단계가 바뀌며 모델이 교체되고(아이템 컴포넌트가 바뀌면 클라이언트 BladeModels 가 새 모델을 고름) 폭발한다.
 * 끝나면 새 단계의 대사 풀로 첫 대사(evolve_done)를 말한다.
 */
public final class EvolutionSequence {
	private static final Map<UUID, Session> SESSIONS = new HashMap<>();

	private static final class Session {
		final int slot;
		int tick;

		Session(int slot) {
			this.slot = slot;
		}
	}

	private EvolutionSequence() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(EvolutionSequence::tick);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !SESSIONS.containsKey(entity.getUuid()));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			if (SESSIONS.remove(handler.player.getUuid()) != null) {
				Freeze.release(handler.player);
			}
		});
	}

	public static boolean isActive(ServerPlayerEntity player) {
		return SESSIONS.containsKey(player.getUuid());
	}

	public static boolean start(ServerPlayerEntity player, ItemStack stack) {
		BladeData data = BladeProgress.get(stack);
		if (SESSIONS.containsKey(player.getUuid()) || !data.evolutionReady() || player.getMainHandStack() != stack) {
			return false;
		}
		player.stopUsingItem();
		SESSIONS.put(player.getUuid(), new Session(player.getInventory().selectedSlot));
		Freeze.apply(player, 1.0);
		ServerWorld world = player.getServerWorld();
		world.playSound(null, player.getX(), player.getY() + 1, player.getZ(), RelicSounds.EVOLVE_CHARGE, SoundCategory.PLAYERS,
				1.0F, 1.0F);
		RelicNet.sendToSelfAndTracking(player, new RelicNet.MotionPayload(player.getId(), Motion.EVOLVE.ordinal(), false));
		RelicNet.send(player, new RelicNet.CutscenePayload(RelicNet.CutscenePayload.EVOLVE, player.getX(), player.getY(),
				player.getZ(), player.getYaw()));
		DialogueManager.say(player, data, DialogueTrigger.EVOLVE_START);
		int color = kr.relic.skill.DashSlash.colorOf(data, 0xFF3030);
		kr.relic.fx.Fx.circle(world, kr.relic.fx.Phantoms.Kind.RUNE, player.getPos(), color, 4.5F, BladeConfig.EVOLVE_LENGTH, 1.5F);
		kr.relic.fx.Fx.screen(player, RelicNet.ScreenFxPayload.VIGNETTE, 0x90000000 | (color & 0xFFFFFF), BladeConfig.EVOLVE_SWAP);
		return true;
	}

	private static void tick(MinecraftServer server) {
		if (SESSIONS.isEmpty()) {
			return;
		}
		Iterator<Map.Entry<UUID, Session>> it = SESSIONS.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, Session> entry = it.next();
			ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
			Session s = entry.getValue();
			if (player == null) {
				it.remove();
				continue;
			}
			ItemStack stack = player.getInventory().getStack(s.slot);
			boolean swapped = s.tick >= BladeConfig.EVOLVE_SWAP;
			if (player.isDead() || player.getInventory().selectedSlot != s.slot || !stack.isOf(RelicItems.RELIC_BLADE)
					|| (!swapped && !BladeProgress.get(stack).evolutionReady())) {
				// 중간에 바꿔 들거나 쓰러지면 취소 (게이지는 그대로)
				it.remove();
				Freeze.release(player);
				RelicNet.send(player, new RelicNet.CutscenePayload(RelicNet.CutscenePayload.STOP, 0, 0, 0, 0));
				continue;
			}
			s.tick++;
			step(player, stack, s.tick);
			if (s.tick >= BladeConfig.EVOLVE_LENGTH) {
				it.remove();
				Freeze.release(player);
				DialogueManager.script(player, BladeProgress.get(stack), DialogueTrigger.EVOLVE_DONE, 2);
			}
		}
	}

	private static void step(ServerPlayerEntity player, ItemStack stack, int t) {
		ServerWorld world = player.getServerWorld();
		double cx = player.getX();
		double cy = player.getY() + 2.3;
		double cz = player.getZ();
		if (t < BladeConfig.EVOLVE_SWAP) {
			// 데이터 입자가 나선으로 빨려 들어간다
			float k = t / (float) BladeConfig.EVOLVE_SWAP;
			double radius = 2.4 * (1.0 - k) + 0.3;
			for (int i = 0; i < 3; i++) {
				double a = (t * 0.45 + i * MathHelper.TAU / 3);
				double x = cx + Math.cos(a) * radius;
				double z = cz + Math.sin(a) * radius;
				double y = player.getY() + 0.2 + k * 2.0 + i * 0.15;
				world.spawnParticles(new DustParticleEffect(i == 0 ? 0xFF2020 : 0x6A0000, 1.1F), x, y, z, 1, 0, 0, 0, 0);
			}
			if (t % 5 == 0) {
				world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, cx, cy, cz, 4 + t / 6, 0.2, 0.3, 0.2, 0.2);
				RelicNet.send(player, new RelicNet.ShakePayload(0.08F + k * 0.25F, 5));
			}
		} else if (t == BladeConfig.EVOLVE_SWAP) {
			BladeData before = BladeProgress.get(stack);
			BladeData after = BladeProgress.evolve(before);
			BladeProgress.set(stack, after);
			world.playSound(null, cx, cy, cz, RelicSounds.EVOLVE_BURST, SoundCategory.PLAYERS, 1.2F, 1.0F);
			world.spawnParticles(ParticleTypes.EXPLOSION, cx, cy, cz, 1, 0, 0, 0, 0);
			world.spawnParticles(new DustParticleEffect(0xFF3A3A, 1.6F), cx, cy, cz, 60, 1.2, 1.0, 1.2, 0.0);
			world.spawnParticles(ParticleTypes.END_ROD, cx, cy, cz, 30, 0.2, 0.2, 0.2, 0.35);
			world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, cx, cy, cz, 40, 0.6, 0.6, 0.6, 0.5);
			RelicNet.send(player, new RelicNet.ShakePayload(1.0F, 18));
			int newColor = kr.relic.skill.DashSlash.colorOf(after, 0xFF5040);
			kr.relic.fx.Fx.glow(world, new net.minecraft.util.math.Vec3d(cx, cy, cz), newColor, 6.0F, 12);
			kr.relic.fx.Fx.shockwave(world, player.getPos(), newColor, 1.0F, 14.0F, 14);
			kr.relic.fx.Fx.blade(world, new net.minecraft.util.math.Vec3d(cx, cy + 1.5, cz), new net.minecraft.util.math.Vec3d(0, 1, 0),
					newColor, 5.0F, 20);
			kr.relic.fx.Fx.screen(player, RelicNet.ScreenFxPayload.FLASH, 0xE0FFFFFF, 10);
			BladeCombat.bond(player, stack, Bond.EVOLVE);
			BladeStage stage = after.stage();
			DialogueManager.system(player, stage.level, "system.relicblade.unlocked", RelicBladeItem.nameKey(after));
		} else if (t % 3 == 0) {
			world.spawnParticles(new DustParticleEffect(0xFF5050, 0.8F), cx, cy - 0.4, cz, 3, 0.3, 0.6, 0.3, 0.0);
		}
	}
}
