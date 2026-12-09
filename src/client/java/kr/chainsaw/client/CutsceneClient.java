package kr.chainsaw.client;

import org.jetbrains.annotations.Nullable;

import kr.chainsaw.AwakeningScript;
import kr.chainsaw.CsmNet;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * 쓰레기통 각성 컷신 (처음 한 번만): 카메라를 쓰레기통 밖 3인칭 자리로 옮겨 천천히 다가가고,
 * 포치타의 대사, 빨라지는 심장 박동, 전기톱 시동, 뚜껑이 터지는 순간까지 보여 준다.
 * 소리와 쓰레기통의 들썩임은 서버가 내서 주변 친구들도 함께 듣고 본다.
 */
public final class CutsceneClient {
	/** 카메라 자리: 시각, 쓰레기통에서의 거리, 높이, 앞쪽에서 돈 각도(도) */
	private record Key(float t, float dist, float height, float orbit) {
	}

	private static final Key[] PATH = {
			new Key(0, 7.0F, 3.4F, -40.0F),
			new Key(150, 5.0F, 2.3F, -12.0F),
			new Key(300, 3.2F, 1.45F, 14.0F),
			new Key(AwakeningScript.REV, 2.4F, 1.05F, 24.0F),
			new Key(AwakeningScript.BURST, 2.2F, 1.0F, 26.0F),
			new Key(AwakeningScript.LENGTH, 5.5F, 2.6F, 42.0F)};

	public record Shot(double x, double y, double z, float yaw, float pitch) {
	}

	private static boolean active;
	private static int tick;
	private static Vec3d can = Vec3d.ZERO;
	private static Direction facing = Direction.NORTH;
	private static boolean hudWasHidden;

	private CutsceneClient() {
	}

	public static boolean isActive() {
		return active;
	}

	public static int tick() {
		return tick;
	}

	static void start(CsmNet.CutscenePayload payload) {
		MinecraftClient client = MinecraftClient.getInstance();
		can = Vec3d.ofBottomCenter(payload.can());
		Direction dir = Direction.byId(payload.facing());
		facing = dir.getAxis().isHorizontal() ? dir : Direction.NORTH;
		tick = 0;
		if (!active) {
			hudWasHidden = client.options.hudHidden;
		}
		active = true;
		client.options.hudHidden = true;
		client.setScreen(new CutsceneScreen());
	}

	static void tick(MinecraftClient client) {
		if (!active) {
			return;
		}
		tick++;
		if (tick >= AwakeningScript.LENGTH + 4 || client.player == null || client.world == null) {
			stop(client);
		}
	}

	static void stop(MinecraftClient client) {
		if (!active) {
			return;
		}
		active = false;
		client.options.hudHidden = hudWasHidden;
		if (client.currentScreen instanceof CutsceneScreen) {
			client.setScreen(null);
		}
	}

	/** 지금 프레임의 카메라 자리. 컷신이 아니면 null. */
	@Nullable
	public static Shot shot(float partial) {
		if (!active) {
			return null;
		}
		float t = tick + partial;
		Key a = PATH[0];
		Key b = PATH[PATH.length - 1];
		for (int i = 0; i < PATH.length - 1; i++) {
			if (t >= PATH[i].t() && t <= PATH[i + 1].t()) {
				a = PATH[i];
				b = PATH[i + 1];
				break;
			}
		}
		float span = Math.max(1.0F, b.t() - a.t());
		float k = MathHelper.clamp((t - a.t()) / span, 0.0F, 1.0F);
		k = k * k * (3.0F - 2.0F * k);
		float dist = MathHelper.lerp(k, a.dist(), b.dist());
		float height = MathHelper.lerp(k, a.height(), b.height());
		float orbit = MathHelper.lerp(k, a.orbit(), b.orbit());

		float baseYaw = yawOf(facing); // 쓰레기통 앞쪽
		float angle = (baseYaw + orbit) * MathHelper.RADIANS_PER_DEGREE;
		Vec3d target = can.add(0.0, 0.7, 0.0);
		Vec3d want = can.add(-MathHelper.sin(angle) * dist, height, MathHelper.cos(angle) * dist);
		want = avoidWalls(can.add(0.0, 1.2, 0.0), want);

		double dx = target.x - want.x;
		double dy = target.y - want.y;
		double dz = target.z - want.z;
		float yaw = (float) (MathHelper.atan2(-dx, dz) * MathHelper.DEGREES_PER_RADIAN);
		float pitch = (float) (-MathHelper.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * MathHelper.DEGREES_PER_RADIAN);

		float shake = AwakeningScript.pulse(t) * 1.2F;
		if (t >= AwakeningScript.REV && t < AwakeningScript.BURST) {
			shake += 2.0F;
		} else if (t >= AwakeningScript.BURST) {
			shake += Math.max(0.0F, 5.0F * (1.0F - (t - AwakeningScript.BURST) / 18.0F));
		}
		yaw += shake * MathHelper.sin(t * 2.7F);
		pitch += shake * MathHelper.sin(t * 3.9F + 1.0F);
		return new Shot(want.x, want.y, want.z, yaw, pitch);
	}

	private static float yawOf(Direction dir) {
		return switch (dir) {
			case SOUTH -> 0.0F;
			case WEST -> 90.0F;
			case EAST -> 270.0F;
			default -> 180.0F;
		};
	}

	/** 카메라가 벽 속으로 들어가지 않게 당긴다. */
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
		Vec3d back = to.subtract(from).normalize().multiply(0.3);
		return hit.getPos().subtract(back);
	}
}
