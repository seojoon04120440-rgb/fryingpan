package com.kinetic_ripper.client;

import com.kinetic_ripper.RipperConfig;
import com.kinetic_ripper.item.KineticRipperItem;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;

/** 화면에 보이는 플레이어마다 하나씩 두는 연출용 상태. 톱날 회전각, 동작 진행도, 히트스톱을 계산한다. */
public final class ClientRipperState {
	public enum Anim {
		NONE(0), SLASH_RIGHT(9), SLASH_LEFT(9), SPIN(14), DIVE(12), HOOK(7), OVERDRIVE(RipperConfig.OVERDRIVE_TICKS);

		public final float length;

		Anim(float length) {
			this.length = length;
		}
	}

	private static final Map<Integer, ClientRipperState> STATES = new HashMap<>();
	private static int ticks;

	public float rpm;
	public int combo;
	public boolean hookActive;
	public int hookId = -1;
	public int overdrive;

	private Anim anim = Anim.NONE;
	private float animStart;
	private float animSpeed = 1f;
	private float freezeFrom;
	private float freezeLength;

	private float sawAngle, prevSawAngle, sawSpeed;
	private float spoolAngle, prevSpoolAngle;
	/** 잔상을 남길 남은 틱. */
	public int ghostTicks;
	/** 배기관에서 김이 나는 남은 틱. */
	public int steamTicks;

	private ClientRipperState() {
	}

	public static ClientRipperState of(Entity player) {
		return STATES.computeIfAbsent(player.getId(), id -> new ClientRipperState());
	}

	public static ClientRipperState byId(int entityId) {
		return STATES.computeIfAbsent(entityId, id -> new ClientRipperState());
	}

	public static void clear() {
		STATES.clear();
	}

	/** 일시정지하면 멈추는 연출 시계 (틱 단위). */
	public static float now() {
		MinecraftClient client = MinecraftClient.getInstance();
		return ticks + (client.isPaused() ? 0f : client.getTickDelta());
	}

	public static void tickAll(ClientWorld world) {
		ticks++;
		STATES.entrySet().removeIf(entry -> world.getEntityById(entry.getKey()) == null);
		for (Map.Entry<Integer, ClientRipperState> entry : STATES.entrySet()) {
			if (world.getEntityById(entry.getKey()) instanceof PlayerEntity player) {
				entry.getValue().tick(player);
			}
		}
	}

	private void tick(PlayerEntity player) {
		boolean held = KineticRipperItem.isHeld(player);
		if (!held) {
			anim = Anim.NONE;
			hookActive = false;
			overdrive = 0;
			rpm = 0;
		}
		overdrive = Math.max(0, overdrive - 1);
		ghostTicks = Math.max(0, ghostTicks - 1);
		steamTicks = Math.max(0, steamTicks - 1);
		float target = 5f + rpm * 0.75f + (overdrive > 0 ? 45f : 0f) + (anim() != Anim.NONE ? 28f : 0f);
		sawSpeed = MathHelper.lerp(0.35f, sawSpeed, frozen() ? 1.5f : target);
		prevSawAngle = sawAngle;
		sawAngle += sawSpeed;
		prevSpoolAngle = spoolAngle;
		if (hookActive) {
			spoolAngle += 47f;
		}
		if (sawAngle > 36000f) {
			sawAngle -= 36000f;
			prevSawAngle -= 36000f;
		}
	}

	public float sawAngle(float delta) {
		return MathHelper.lerp(delta, prevSawAngle, sawAngle);
	}

	public float spoolAngle(float delta) {
		return MathHelper.lerp(delta, prevSpoolAngle, spoolAngle);
	}

	public void play(Anim next, float speed) {
		anim = next;
		animStart = now();
		animSpeed = speed;
		freezeLength = 0;
	}

	/** 히트스톱: 동작을 잠깐 멈췄다가 이어 간다. */
	public void freeze(float length) {
		if (anim == Anim.NONE || length <= 0) {
			return;
		}
		settleFreeze();
		freezeFrom = now();
		freezeLength = Math.max(freezeLength, length);
	}

	public boolean frozen() {
		return freezeLength > 0 && now() < freezeFrom + freezeLength;
	}

	private void settleFreeze() {
		if (freezeLength > 0) {
			float passed = Math.min(freezeLength, Math.max(0, now() - freezeFrom));
			animStart += passed;
			freezeLength -= passed;
			freezeFrom = now();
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
		settleFreeze();
		return MathHelper.clamp((now() - animStart) * animSpeed / anim.length, 0f, 1f);
	}
}
