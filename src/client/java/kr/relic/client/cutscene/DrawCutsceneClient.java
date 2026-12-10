package kr.relic.client.cutscene;

import org.jetbrains.annotations.Nullable;

import kr.relic.blade.BladeConfig;
import kr.relic.cutscene.DrawScript;
import kr.relic.net.RelicNet;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * 컷신 카메라 (클라이언트). 서버의 {@link DrawScript} 시간표와 같은 틱으로 움직인다.
 *
 * <p>발도: 어깨 너머 → 손잡이 클로즈업(천천히 다가감) → 뽑는 순간 낮은 앵글로 휙 → 치켜든 검을 올려다보며 돈다 → 원래 시점.
 * 진화: 플레이어 둘레를 돌며 다가갔다가, 바뀌는 순간 흔들리며 물러남.
 * 컷신 동안 3인칭으로 바꿔 내 몸(과 모션)이 보이게 하고, 끝나면 원래 시점으로 돌린다.
 */
public final class DrawCutsceneClient {
	public record Shot(double x, double y, double z, float yaw, float pitch) {
	}

	/** 카메라 열쇠 자리: 시각, 앞(검이 보는 쪽) 거리, 옆 거리, 높이, 바라볼 곳(0 손잡이, 1 머리 위 검) */
	private record Key(float t, float front, float side, float up, float look) {
	}

	private static final Key[] DRAW = {
			new Key(0, 3.6F, 1.1F, 2.0F, 0.0F),
			new Key(DrawScript.GRIP, 2.2F, 1.7F, 1.45F, 0.0F),
			new Key(DrawScript.STRUGGLE, 1.55F, 1.45F, 1.1F, 0.0F),
			new Key(DrawScript.YANK - 1, 1.15F, 1.2F, 0.95F, 0.0F),
			new Key(DrawScript.YANK + 3, 2.9F, -1.5F, 0.35F, 1.0F),
			new Key(DrawScript.LOWER, 3.3F, -2.4F, 0.55F, 1.0F),
			new Key(DrawScript.LENGTH, 2.6F, -0.6F, 1.9F, 0.6F)};

	private static final Key[] EVOLVE = {
			new Key(0, 3.4F, 1.6F, 1.6F, 0.5F),
			new Key(BladeConfig.EVOLVE_SWAP - 1, 2.3F, -1.1F, 1.1F, 1.0F),
			new Key(BladeConfig.EVOLVE_SWAP + 4, 3.6F, -1.9F, 0.6F, 1.0F),
			new Key(BladeConfig.EVOLVE_LENGTH, 3.2F, -0.4F, 1.8F, 0.7F)};

	private static boolean active;
	private static int kind;
	private static int tick;
	private static Vec3d anchor = Vec3d.ZERO;
	private static float facingYaw;
	private static Perspective savedPerspective = Perspective.FIRST_PERSON;
	private static boolean savedHud;

	private DrawCutsceneClient() {
	}

	public static boolean isActive() {
		return active;
	}

	public static int kind() {
		return kind;
	}

	public static int tick() {
		return tick;
	}

	public static int length() {
		return kind == RelicNet.CutscenePayload.EVOLVE ? BladeConfig.EVOLVE_LENGTH : DrawScript.LENGTH;
	}

	public static void handle(RelicNet.CutscenePayload payload) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (payload.kind() == RelicNet.CutscenePayload.STOP) {
			stop(client);
			return;
		}
		if (!active) {
			savedPerspective = client.options.getPerspective();
			savedHud = client.options.hudHidden;
		}
		active = true;
		kind = payload.kind();
		tick = 0;
		anchor = new Vec3d(payload.x(), payload.y(), payload.z());
		// 발도: 검이 플레이어를 보는 방향 / 진화: 플레이어가 보는 방향 (카메라는 앞에서 찍는다)
		facingYaw = payload.yaw();
		client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
		client.options.hudHidden = true;
		client.setScreen(new CutsceneScreen());
	}

	public static void tick(MinecraftClient client) {
		if (!active) {
			return;
		}
		tick++;
		if (tick >= length() + 2 || client.player == null || client.world == null) {
			stop(client);
		}
	}

	public static void stop(MinecraftClient client) {
		if (!active) {
			return;
		}
		active = false;
		client.options.setPerspective(savedPerspective);
		client.options.hudHidden = savedHud;
		if (client.currentScreen instanceof CutsceneScreen) {
			client.setScreen(null);
		}
	}

	@Nullable
	public static Shot shot(float partial) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (!active || client.player == null) {
			return null;
		}
		Key[] path = kind == RelicNet.CutscenePayload.EVOLVE ? EVOLVE : DRAW;
		float t = Math.min(tick + partial, length());
		Key a = path[0];
		Key b = path[path.length - 1];
		for (int i = 0; i < path.length - 1; i++) {
			if (t >= path[i].t() && t <= path[i + 1].t()) {
				a = path[i];
				b = path[i + 1];
				break;
			}
		}
		float k = MathHelper.clamp((t - a.t()) / Math.max(1.0F, b.t() - a.t()), 0.0F, 1.0F);
		k = k * k * (3.0F - 2.0F * k);
		float front = MathHelper.lerp(k, a.front(), b.front());
		float side = MathHelper.lerp(k, a.side(), b.side());
		float up = MathHelper.lerp(k, a.up(), b.up());
		float look = MathHelper.lerp(k, a.look(), b.look());

		// 진화는 플레이어를 따라간다 (밀려도 따라감)
		Vec3d base = kind == RelicNet.CutscenePayload.EVOLVE ? client.player.getLerpedPos(partial) : anchor;
		float rad = facingYaw * MathHelper.RADIANS_PER_DEGREE;
		Vec3d fwd = new Vec3d(-MathHelper.sin(rad), 0, MathHelper.cos(rad));
		Vec3d right = new Vec3d(-fwd.z, 0, fwd.x);
		// 진화에서는 '앞'이 플레이어 얼굴 쪽 (플레이어 yaw 방향)
		Vec3d want = base.add(fwd.multiply(front)).add(right.multiply(side)).add(0, up, 0);

		Vec3d player = client.player.getLerpedPos(partial);
		Vec3d handle = kind == RelicNet.CutscenePayload.EVOLVE ? player.add(0, 1.3, 0) : anchor.add(0, 1.05, 0);
		Vec3d raised = player.add(0, 2.35, 0);
		Vec3d target = handle.lerp(raised, look);
		want = avoidWalls(target, want);

		double dx = target.x - want.x;
		double dy = target.y - want.y;
		double dz = target.z - want.z;
		float yaw = (float) (MathHelper.atan2(-dx, dz) * MathHelper.DEGREES_PER_RADIAN);
		float pitch = (float) (-MathHelper.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * MathHelper.DEGREES_PER_RADIAN);
		// 버티는 동안의 미세한 떨림 (흔들림 설정과 별개로 아주 작게)
		if (kind == RelicNet.CutscenePayload.DRAW && t > DrawScript.STRUGGLE && t < DrawScript.YANK) {
			float tremble = 0.35F * (t - DrawScript.STRUGGLE) / (DrawScript.YANK - DrawScript.STRUGGLE);
			yaw += tremble * MathHelper.sin(t * 5.3F);
			pitch += tremble * MathHelper.sin(t * 6.1F + 2.0F);
		}
		return new Shot(want.x, want.y, want.z, yaw, pitch);
	}

	/** 카메라가 벽 속으로 들어가지 않게 당긴다 */
	private static Vec3d avoidWalls(Vec3d from, Vec3d to) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || client.player == null) {
			return to;
		}
		BlockHitResult hit = client.world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.VISUAL,
				RaycastContext.FluidHandling.NONE, client.player));
		if (hit.getType() == HitResult.Type.MISS) {
			return to;
		}
		Vec3d back = to.subtract(from).normalize().multiply(0.25);
		return hit.getPos().subtract(back);
	}
}
