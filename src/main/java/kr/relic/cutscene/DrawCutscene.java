package kr.relic.cutscene;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import kr.relic.blade.BladeProgress;
import kr.relic.blade.Motion;
import kr.relic.dialogue.DialogueManager;
import kr.relic.dialogue.DialogueTrigger;
import kr.relic.net.RelicNet;
import kr.relic.registry.RelicAttachments;
import kr.relic.registry.RelicItems;
import kr.relic.registry.RelicSounds;
import kr.relic.spawn.EmbeddedBladeEntity;
import kr.relic.util.Freeze;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * 발도 컷신 (서버 쪽 진행). 시간표는 {@link DrawScript}.
 *
 * <p>서버가 하는 일: 플레이어를 검 앞에 세우고 묶어 두기(걷기·점프 금지, 무적), 소리와 파티클(주변 친구도 봄),
 * 검 엔티티 상태 바꾸기, 모션 재생 신호, 아이템 지급, 부팅 대사.
 * 카메라·화면 흔들림·글리치 화면은 클라이언트(DrawCutsceneClient)가 같은 시간표로 그린다.
 */
public final class DrawCutscene {
	private static final Map<UUID, Session> SESSIONS = new HashMap<>();

	private static final class Session {
		final EmbeddedBladeEntity blade;
		int tick;

		Session(EmbeddedBladeEntity blade) {
			this.blade = blade;
		}
	}

	private DrawCutscene() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(DrawCutscene::tick);
		// 컷신 중에는 다치지 않는다
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !SESSIONS.containsKey(entity.getUuid()));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> abort(handler.player));
	}

	public static boolean isActive(ServerPlayerEntity player) {
		return SESSIONS.containsKey(player.getUuid());
	}

	/** 컷신 시작. 이미 진행 중이거나 검이 대기 상태가 아니면 false */
	public static boolean start(ServerPlayerEntity player, EmbeddedBladeEntity blade) {
		if (SESSIONS.containsKey(player.getUuid()) || blade.state() != EmbeddedBladeEntity.IDLE) {
			return false;
		}
		SESSIONS.put(player.getUuid(), new Session(blade));
		blade.setState(EmbeddedBladeEntity.DRAWING);

		// 검 앞(검이 보는 쪽)에 세우고 검을 바라보게
		float yaw = blade.getYaw();
		double rad = yaw * MathHelper.RADIANS_PER_DEGREE;
		double x = blade.getX() - MathHelper.sin((float) rad) * DrawScript.STAND_DISTANCE;
		double z = blade.getZ() + MathHelper.cos((float) rad) * DrawScript.STAND_DISTANCE;
		float faceYaw = MathHelper.wrapDegrees(yaw + 180.0F);
		player.networkHandler.requestTeleport(x, blade.getY(), z, faceYaw, 20.0F);
		player.setVelocity(Vec3d.ZERO);
		Freeze.apply(player, 1.0);

		RelicNet.send(player, new RelicNet.CutscenePayload(RelicNet.CutscenePayload.DRAW, blade.getX(), blade.getY(),
				blade.getZ(), yaw));
		RelicNet.sendToSelfAndTracking(player, new RelicNet.MotionPayload(player.getId(), Motion.DRAW.ordinal(), false));
		return true;
	}

	/** 중단 (나가기·죽음): 검을 다시 뽑을 수 있게 되돌린다 */
	public static void abort(ServerPlayerEntity player) {
		Session session = SESSIONS.remove(player.getUuid());
		if (session == null) {
			return;
		}
		Freeze.release(player);
		if (!session.blade.isRemoved() && session.blade.state() == EmbeddedBladeEntity.DRAWING) {
			session.blade.setState(EmbeddedBladeEntity.IDLE);
		}
		RelicNet.send(player, new RelicNet.CutscenePayload(RelicNet.CutscenePayload.STOP, 0, 0, 0, 0));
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
			if (player == null || player.isDead() || s.blade.isRemoved() || player.getWorld() != s.blade.getWorld()
					|| player.squaredDistanceTo(s.blade) > 36) {
				it.remove();
				if (player != null) {
					Freeze.release(player);
					RelicNet.send(player, new RelicNet.CutscenePayload(RelicNet.CutscenePayload.STOP, 0, 0, 0, 0));
				}
				if (!s.blade.isRemoved() && s.blade.state() == EmbeddedBladeEntity.DRAWING) {
					s.blade.setState(EmbeddedBladeEntity.IDLE);
				}
				continue;
			}
			s.tick++;
			step(player, s);
			if (s.tick >= DrawScript.LENGTH) {
				it.remove();
				finish(player);
			}
		}
	}

	private static void step(ServerPlayerEntity player, Session s) {
		ServerWorld world = player.getServerWorld();
		EmbeddedBladeEntity blade = s.blade;
		double bx = blade.getX();
		double by = blade.getY();
		double bz = blade.getZ();
		int t = s.tick;
		player.setVelocity(Vec3d.ZERO);

		if (t == DrawScript.GRIP) {
			world.playSound(null, bx, by + 1, bz, SoundEvents.BLOCK_STONE_HIT, SoundCategory.PLAYERS, 0.8F, 0.6F);
		}
		// 버티는 검: 바위 부스러기와 갈라지는 소리
		if (t > DrawScript.STRUGGLE && t < DrawScript.YANK) {
			if (t % 3 == 0) {
				world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.STONE.getDefaultState()), bx, by + 0.15,
						bz, 4, 0.25, 0.05, 0.25, 0.05);
				world.spawnParticles(new DustParticleEffect(0xFF2A1A, 0.7F), bx, by + 1.0, bz, 2, 0.1, 0.2, 0.1, 0.0);
			}
			if (t == DrawScript.STRUGGLE + 2 || t == DrawScript.STRUGGLE + 12) {
				world.playSound(null, bx, by, bz, RelicSounds.STONE_CRACK, SoundCategory.PLAYERS, 1.0F,
						t == DrawScript.STRUGGLE + 2 ? 0.9F : 1.1F);
				RelicNet.send(player, new RelicNet.ShakePayload(0.25F, 6));
			}
		}
		if (t == DrawScript.YANK) {
			world.playSound(null, bx, by + 1, bz, RelicSounds.DRAW_RIP, SoundCategory.PLAYERS, 1.2F, 1.0F);
			world.playSound(null, bx, by + 1, bz, RelicSounds.BOOT_UP, SoundCategory.PLAYERS, 1.0F, 1.0F);
			blade.setState(EmbeddedBladeEntity.DRAWN);
			world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.CRACKED_STONE_BRICKS.getDefaultState()),
					bx, by + 0.2, bz, 40, 0.5, 0.15, 0.5, 0.15);
			world.spawnParticles(ParticleTypes.EXPLOSION, bx, by + 0.4, bz, 1, 0, 0, 0, 0);
			RelicNet.send(player, new RelicNet.ShakePayload(1.0F, 16));
			kr.relic.fx.Fx.glow(world, new Vec3d(bx, by + 1.6, bz), 0xFF2A1A, 4.0F, 10);
			kr.relic.fx.Fx.shockwave(world, new Vec3d(bx, by, bz), 0xFF3020, 0.8F, 9.0F, 12);
		}
		// 뽑아 올린 검의 붉은 노이즈 (플레이어 머리 위)
		if (t >= DrawScript.YANK && t < DrawScript.LOWER) {
			Vec3d top = player.getPos().add(0, 2.4, 0);
			world.spawnParticles(new DustParticleEffect(t % 2 == 0 ? 0xFF1E1E : 0x4A0000, 1.0F), top.x, top.y, top.z, 6, 0.35,
					0.5, 0.35, 0.0);
			if (t % 4 == 0) {
				world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, top.x, top.y, top.z, 5, 0.3, 0.4, 0.3, 0.15);
			}
		}
		if (t == DrawScript.GIVE) {
			give(player);
		}
	}

	private static void give(ServerPlayerEntity player) {
		ItemStack blade = new ItemStack(RelicItems.RELIC_BLADE);
		BladeProgress.set(blade, BladeProgress.get(blade));
		// 손에 든 것은 검을 쥔 다음 가방의 빈칸으로 (가득 차면 바닥에).
		// 먼저 비우고 넣으면 비운 그 칸(손)으로 되돌아가 검에 덮여 사라지므로 순서가 중요하다.
		ItemStack held = player.getMainHandStack().copy();
		player.getInventory().setStack(player.getInventory().selectedSlot, blade);
		if (!held.isEmpty()) {
			player.getInventory().offerOrDrop(held);
		}
		RelicAttachments.setStory(player, new RelicAttachments.Story(true, true));
	}

	private static void finish(ServerPlayerEntity player) {
		Freeze.release(player);
		ItemStack held = player.getMainHandStack();
		DialogueManager.script(player, BladeProgress.get(held), DialogueTrigger.BOOT, 4);
	}
}
