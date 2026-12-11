package kr.gravityvector.client;

import kr.gravityvector.gravity.Gravity;
import kr.gravityvector.gravity.GravityHolder;
import kr.gravityvector.gravity.GravityMath;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * 클라이언트 중력 상태: 패킷 반영, 모델 회전 보간, 내 카메라의 부드러운 전환.
 * <p>
 * 전환 순간 내 시선(월드 방향)은 그대로 두고 로컬 yaw/pitch 를 새 좌표계 기준으로 다시 계산한다.
 * 그래도 화면의 "위쪽" 은 바뀌므로, 직전 카메라 방향에서 새 방향으로 {@link #ANIM_TICKS} 동안 구면 보간한다.
 */
public final class ClientGravity {
	public static final float ANIM_TICKS = 8f;

	private static final Map<Integer, Anim> ANIMS = new HashMap<>();

	/** 이번 프레임 카메라 롤 (라디안). GameRendererMixin 이 시야 행렬에 곱한다. */
	public static float roll;

	/** 내 카메라가 마지막으로 그린 월드 방향 (전환 보간의 시작점). */
	private static final Quaternionf LAST_CAMERA = new Quaternionf();
	@Nullable
	private static Quaternionf camDelta;
	private static float camStart;

	private record Anim(Quaternionf from, Quaternionf to, float start) {
	}

	private ClientGravity() {
	}

	public static float now(float tickDelta) {
		MinecraftClient mc = MinecraftClient.getInstance();
		return mc.world == null ? 0f : (float) (mc.world.getTime() % 1_000_000L) + tickDelta;
	}

	private static float ease(float t) {
		t = MathHelper.clamp(t, 0f, 1f);
		return t * t * (3 - 2 * t);
	}

	/** 로컬 카메라 회전 (바닐라 Camera#setRotation 과 같은 규칙). */
	public static Quaternionf localOrientation(float yaw, float pitch) {
		return new Quaternionf().rotationYXZ(-yaw * MathHelper.RADIANS_PER_DEGREE, pitch * MathHelper.RADIANS_PER_DEGREE, 0f);
	}

	// ------------------------------------------------------------ 패킷

	public static void onGravityPacket(int entityId, Direction dir) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world == null) return;
		Entity e = mc.world.getEntityById(entityId);
		if (!(e instanceof PlayerEntity p)) return;
		Direction old = Gravity.of(p);
		if (old == dir) return;
		float now = now(mc.getTickDelta());
		Quaternionf from = modelFrame(p, now);
		((GravityHolder) p).gravityvector$setGravity(dir);
		ANIMS.put(entityId, new Anim(from, GravityMath.frame(dir), now));

		if (p == mc.player) keepLookDirection(p, old, dir, now);
	}

	/**
	 * 시선이 가리키던 월드 방향을 새 중력 좌표계의 yaw/pitch 로 옮긴다 (관성처럼 시야도 이어지게).
	 * 새 중력 축을 정면으로 보고 있었다면(벽을 보고 전환) yaw 는 화면 위쪽을 기준으로 정한다.
	 */
	private static void keepLookDirection(PlayerEntity p, Direction old, Direction dir, float now) {
		Vec3d worldLook = GravityMath.toWorld(old, GravityMath.lookVector(p.getPitch(), p.getYaw()));
		Vec3d local = GravityMath.toLocal(dir, worldLook);
		float pitch = MathHelper.clamp(GravityMath.pitchOf(local), -90f, 90f);
		float rawYaw;
		if (Math.abs(local.y) > 0.98) {
			Vec3d worldUp = GravityMath.rotate(new Quaternionf(LAST_CAMERA), new Vec3d(0, 1, 0));
			Vec3d upLocal = GravityMath.toLocal(dir, worldUp);
			// 아래를 볼 땐 화면 위 = 앞, 위를 볼 땐 화면 위 = 뒤
			Vec3d fwd = local.y < 0 ? upLocal : upLocal.multiply(-1);
			rawYaw = GravityMath.yawOf(new Vec3d(fwd.x, 0, fwd.z).normalize());
		} else {
			rawYaw = GravityMath.yawOf(local);
		}
		float yaw = p.getYaw() + MathHelper.wrapDegrees(rawYaw - p.getYaw());

		Quaternionf oldCam = new Quaternionf(LAST_CAMERA);
		p.setYaw(yaw);
		p.setPitch(pitch);
		p.prevYaw = yaw;
		p.prevPitch = pitch;
		p.setHeadYaw(yaw);
		p.setBodyYaw(yaw);
		p.prevHeadYaw = yaw;
		p.prevBodyYaw = yaw;

		Quaternionf newCam = GravityMath.frame(dir).mul(localOrientation(yaw, pitch));
		camDelta = oldCam.mul(newCam.invert(new Quaternionf()));
		camStart = now;
	}

	// ------------------------------------------------------------ 보간

	/** 보간 중인 모델(좌표계) 회전. */
	public static Quaternionf modelFrame(PlayerEntity p, float now) {
		Quaternionf target = GravityMath.frame(Gravity.of(p));
		Anim a = ANIMS.get(p.getId());
		if (a == null) return target;
		float t = (now - a.start) / ANIM_TICKS;
		if (t >= 1f || t < -1f) {
			ANIMS.remove(p.getId());
			return target;
		}
		return new Quaternionf(a.from).slerp(a.to, ease(t));
	}

	/** 중력이 바뀌어 있거나 전환 애니메이션 중인지. */
	public static boolean isActive(PlayerEntity p, float now) {
		if (Gravity.isShifted(p)) return true;
		Anim a = ANIMS.get(p.getId());
		if (a == null) return false;
		float t = (now - a.start) / ANIM_TICKS;
		if (t >= 1f || t < -1f) {
			ANIMS.remove(p.getId());
			return false;
		}
		return true;
	}

	/** 카메라의 월드 방향 = (전환 보간) × 중력 좌표계 × 로컬 yaw/pitch. */
	public static Quaternionf cameraOrientation(PlayerEntity p, float yaw, float pitch, float now) {
		MinecraftClient mc = MinecraftClient.getInstance();
		Quaternionf local = localOrientation(yaw, pitch);
		if (p != mc.player) return modelFrame(p, now).mul(local);
		Quaternionf base = GravityMath.frame(Gravity.of(p)).mul(local);
		if (camDelta != null) {
			float t = (now - camStart) / ANIM_TICKS;
			if (t >= 1f || t < -1f) {
				camDelta = null;
			} else {
				Quaternionf d = new Quaternionf(camDelta).slerp(new Quaternionf(), ease(t));
				base = d.mul(base);
			}
		}
		return base;
	}

	public static void rememberCamera(Quaternionf worldOrientation) {
		LAST_CAMERA.set(worldOrientation);
	}

	/** 카메라(눈) 위치 오프셋: 보간 중인 "발바닥 면" 에서 중력 반대쪽으로 눈 높이만큼. */
	public static Vec3d eyeOffset(PlayerEntity p, float eyeHeight, float now) {
		Vec3d down = GravityMath.rotate(modelFrame(p, now), new Vec3d(0, -1, 0));
		return GravityMath.eyeOffset(p, down, eyeHeight);
	}

	public static void clear() {
		ANIMS.clear();
		camDelta = null;
		roll = 0;
		LAST_CAMERA.identity();
	}

	/** 디버그/HUD 용: 오일러 분해. */
	public static Vector3f euler(Quaternionf q) {
		return q.getEulerAnglesYXZ(new Vector3f());
	}
}
