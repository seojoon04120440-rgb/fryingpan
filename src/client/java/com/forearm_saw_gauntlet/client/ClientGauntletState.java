package com.forearm_saw_gauntlet.client;

import com.forearm_saw_gauntlet.GauntletConfig;
import com.forearm_saw_gauntlet.client.render.ArmPose.Anim;
import com.forearm_saw_gauntlet.item.ForearmSawGauntletItem;
import com.forearm_saw_gauntlet.item.GauntletPhase;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;

/** 화면에 보이는 플레이어마다 하나씩 두는 상태. 서버가 알려 준 단계와, 연출용 동작·히트스톱·전개 정도를 함께 다룬다. */
public final class ClientGauntletState {
	private static final Map<Integer, ClientGauntletState> STATES = new HashMap<>();
	private static int ticks;
	/** 이번 프레임의 시각. 프레임당 한 번만 정해서 모든 부위가 같은 순간을 그린다. */
	private static float frameTime;

	public GauntletPhase phase = GauntletPhase.RETRACTED;
	public int hold, dashCooldown, cooldown;

	private Anim anim = Anim.NONE;
	/** 앞장서는 팔이 왼팔인가. */
	private boolean leadLeft;
	private float start;
	private float freezeFrom, freezeLength;
	private float open, lastOpen;
	private float run, lastRun, runSpeed;
	private float drawn, lastDrawn;

	private ClientGauntletState() {
	}

	public static ClientGauntletState of(Entity player) {
		return byId(player.getId());
	}

	public static ClientGauntletState byId(int entityId) {
		return STATES.computeIfAbsent(entityId, id -> new ClientGauntletState());
	}

	public static void clear() {
		STATES.clear();
	}

	public static void beginFrame(float tickDelta) {
		frameTime = ticks + tickDelta;
	}

	/** 일시정지하면 멈추는 연출 시계 (틱 단위). */
	public static float now() {
		return frameTime;
	}

	public static void tickAll(ClientWorld world) {
		ticks++;
		frameTime = Math.max(frameTime, ticks);
		STATES.entrySet().removeIf(entry -> world.getEntityById(entry.getKey()) == null);
		for (Map.Entry<Integer, ClientGauntletState> entry : STATES.entrySet()) {
			if (world.getEntityById(entry.getKey()) instanceof PlayerEntity player) {
				entry.getValue().tick(player);
			}
		}
	}

	private void tick(PlayerEntity player) {
		hold = Math.max(0, hold - 1);
		dashCooldown = Math.max(0, dashCooldown - 1);
		cooldown = Math.max(0, cooldown - 1);
		boolean held = ForearmSawGauntletItem.isHeld(player);
		if (!held) {
			anim = Anim.NONE;
		}
		lastOpen = open;
		if (!frozen()) {
			open = MathHelper.clamp(open + (held && phase.open() ? 0.19f : -0.16f), 0f, 1f);
		}
		if (!held) {
			open = lastOpen = 0f;
		}
		lastDrawn = drawn;
		drawn = held ? Math.min(1f, drawn + 0.22f) : 0f;
		lastRun = run;
		float speed = open < 0.9f ? 0f : anim() == Anim.NONE ? 0.09f : 0.85f;
		runSpeed = frozen() ? 0f : MathHelper.lerp(0.4f, runSpeed, speed);
		run += runSpeed;
	}

	/** 날이 나온 정도 0~1. */
	public float open() {
		return MathHelper.lerp(delta(), lastOpen, open);
	}

	/** 아이템을 바꿔 든 뒤 팔이 올라온 정도 0~1. */
	public float drawn() {
		return MathHelper.lerp(delta(), lastDrawn, drawn);
	}

	/** 톱날 띠가 흐른 마디 수. */
	public float run() {
		return MathHelper.lerp(delta(), lastRun, run);
	}

	private static float delta() {
		return MathHelper.clamp(frameTime - ticks, 0f, 1f);
	}

	public void play(Anim next, boolean left) {
		anim = next;
		leadLeft = left;
		start = now();
		freezeLength = 0;
	}

	/** 히트스톱: 동작을 잠깐 멈췄다가 이어 간다. */
	public void freeze(float length) {
		if (anim == Anim.NONE || length <= 0) {
			return;
		}
		settle();
		freezeFrom = now();
		freezeLength = Math.max(freezeLength, length);
	}

	public boolean frozen() {
		return freezeLength > 0 && now() < freezeFrom + freezeLength;
	}

	private void settle() {
		if (freezeLength > 0) {
			float passed = MathHelper.clamp(now() - freezeFrom, 0f, freezeLength);
			start += passed;
			freezeLength -= passed;
			freezeFrom = Math.max(freezeFrom, now());
		}
	}

	public Anim anim() {
		if (anim != Anim.NONE && progress() >= 1f) {
			anim = Anim.NONE;
		}
		return anim;
	}

	/** 0~1. */
	public float progress() {
		if (anim == Anim.NONE) {
			return 1f;
		}
		settle();
		return MathHelper.clamp((now() - start) / anim.length, 0f, 1f);
	}

	public boolean leads(boolean left) {
		return leadLeft == left;
	}

	/** 게이지에 쓰는 전개 유지 잔량 0~1. */
	public float holdFraction() {
		return MathHelper.clamp(hold / (float) GauntletConfig.HOLD_TICKS, 0f, 1f);
	}
}
