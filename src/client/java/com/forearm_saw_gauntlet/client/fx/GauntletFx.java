package com.forearm_saw_gauntlet.client.fx;

import com.forearm_saw_gauntlet.GauntletConfig;
import com.forearm_saw_gauntlet.client.ClientDash;
import com.forearm_saw_gauntlet.client.ClientGauntletState;
import com.forearm_saw_gauntlet.client.render.ArmPose.Anim;
import com.forearm_saw_gauntlet.network.ModPackets.Fx;
import com.forearm_saw_gauntlet.registry.ModParticles;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.joml.Matrix4f;

/** 동작·파티클·충격파·카메라를 한데 묶어 재생한다. 서버가 보낸 fx 와 내 입력이 모두 여기로 들어온다. */
public final class GauntletFx {
	private static final int RED = 0xFF3420, EMBER = 0xFFB27A;
	private static final List<Arc> ARCS = new ArrayList<>();
	private static final Random RANDOM = Random.create();

	/** 몸 둘레의 톱니 호(sweep != 0)와 퍼지는 고리(sweep == 0). */
	private static final class Arc {
		Entity follow;
		Vec3d pos;
		float born, life, delay;
		float from, sweep;
		float innerStart, innerEnd, outerStart, outerEnd;
		float y, tilt, alpha;
	}

	private GauntletFx() {
	}

	public static void clear() {
		ARCS.clear();
		SawRibbon.clear();
		CameraFx.reset();
	}

	public static void play(Fx fx, int ownerId, Vec3d pos, float yaw, float power, List<Vec3d> points) {
		MinecraftClient client = MinecraftClient.getInstance();
		ClientWorld world = client.world;
		if (world == null) {
			return;
		}
		Entity owner = world.getEntityById(ownerId);
		boolean self = client.player != null && ownerId == client.player.getId();
		boolean mainLeft = owner instanceof PlayerEntity player && player.getMainArm() == Arm.LEFT;
		ClientGauntletState state = ClientGauntletState.byId(ownerId);
		Vec3d look = Vec3d.fromPolar(0, yaw), right = Vec3d.fromPolar(0, yaw + 90f);
		switch (fx) {
			case DASH -> {
				state.play(Anim.DASH, mainLeft);
				// 팔뚝 양쪽에서 뿜는 증기와 래칫 불꽃
				for (int side = -1; side <= 1; side += 2) {
					Vec3d at = pos.add(0, 1.05, 0).add(right.multiply(0.45 * side));
					for (int i = 0; i < 9; i++) {
						steam(world, at, right.multiply(side * (0.08 + RANDOM.nextDouble() * 0.12)).add(look.multiply(-0.12)), 0.03);
					}
					for (int i = 0; i < 8; i++) {
						spark(world, at.add(look.multiply(0.3)), right.multiply(side * 0.22).add(0, 0.12, 0), 0.14);
					}
				}
				if (self) {
					CameraFx.punch(0.16f);
					CameraFx.kick(-2.4f, mainLeft ? 1.6f : -1.6f);
				}
			}
			case SWING_RIGHT, SWING_LEFT, SWING_BACK -> {
				boolean left = fx == Fx.SWING_LEFT ^ mainLeft;
				state.play(fx == Fx.SWING_BACK ? Anim.RETURN : Anim.SWING, left);
				boolean toRight = fx == Fx.SWING_BACK ? left : !left;
				arc(owner, pos, yaw, toRight ? -100f : 100f, toRight ? 215f : -215f, fx == Fx.SWING_BACK ? 2.2f : 3.4f, toRight ? 11f : -11f);
				if (self) {
					CameraFx.kick(-0.5f, toRight ? 1.3f : -1.3f);
				}
			}
			case HIT -> {
				state.freeze(power);
				for (Vec3d point : points) {
					Vec3d away = point.subtract(pos).multiply(1, 0, 1).normalize();
					for (int i = 0; i < 9; i++) {
						spark(world, point, away.multiply(0.16).add(right.multiply(RANDOM.nextGaussian() * 0.22)), 0.16);
					}
				}
				if (self) {
					CameraFx.shake(0.45f);
				}
			}
			case DASH_HIT -> {
				state.freeze(power);
				for (Vec3d point : points) {
					for (int i = 0; i < 18; i++) {
						spark(world, point, look.multiply(0.3), 0.26);
					}
				}
				if (self) {
					ClientDash.hitstop((int) power - 1);
					CameraFx.kick(3.2f, 0f);
					CameraFx.shake(1.0f);
					CameraFx.punch(0.1f);
				}
			}
			case OVERLOAD_START -> {
				state.play(Anim.OVERLOAD, mainLeft);
				if (self) {
					ClientDash.cancel();
				}
			}
			case OVERLOAD_BLAST -> {
				state.freeze(power);
				float r = (float) GauntletConfig.OVERLOAD_RADIUS;
				ring(pos.add(0, 0.12, 0), 0.6f, r + 0.6f, 1.3f, 13f, 0.9f);
				ring(pos.add(0, 0.95, 0), 0.4f, r * 0.85f, 0.9f, 10f, 0.7f);
				Arc cross = arc(owner, pos, yaw, -40f, 400f, 0f, 14f);
				cross.outerStart = r * 0.6f;
				cross.outerEnd = r;
				cross.life = 11f;
				Arc back = arc(owner, pos, yaw, 40f, -400f, 0f, 14f);
				back.outerStart = r * 0.6f;
				back.outerEnd = r;
				back.life = 11f;
				for (int i = 0; i < 60; i++) {
					double a = RANDOM.nextDouble() * Math.PI * 2;
					Vec3d d = new Vec3d(Math.cos(a), 0, Math.sin(a));
					spark(world, pos.add(d.multiply(0.8)).add(0, 0.9, 0), d.multiply(0.35 + RANDOM.nextDouble() * 0.4).add(0, 0.1, 0), 0.1);
				}
				for (int i = 0; i < 30; i++) {
					double a = RANDOM.nextDouble() * Math.PI * 2;
					Vec3d d = new Vec3d(Math.cos(a), 0, Math.sin(a));
					steam(world, pos.add(0, 0.8, 0), d.multiply(0.12 + RANDOM.nextDouble() * 0.25), 0.05);
				}
				if (self) {
					CameraFx.shake(1.5f);
					CameraFx.kick(4f, 0f);
					CameraFx.punch(0.2f);
				} else if (client.player != null) {
					CameraFx.shake((float) MathHelper.clamp(1.1 - client.player.getPos().distanceTo(pos) * 0.1, 0, 1));
				}
			}
			case RETRACT -> {
				if (state.anim() != Anim.OVERLOAD) {
					state.play(Anim.RETRACT, mainLeft);
				}
				for (int side = -1; side <= 1; side += 2) {
					for (int i = 0; i < 5; i++) {
						steam(world, pos.add(0, 1.0, 0).add(right.multiply(0.4 * side)), right.multiply(side * 0.05).add(0, 0.05, 0), 0.02);
					}
				}
			}
		}
	}

	/** 돌진하는 동안 발밑과 팔에서 이어지는 불꽃. */
	public static void tick(ClientWorld world) {
		float now = ClientGauntletState.now();
		ARCS.removeIf(arc -> now - arc.born > arc.life + arc.delay + 1 || now < arc.born - 2);
		for (PlayerEntity player : world.getPlayers()) {
			ClientGauntletState state = ClientGauntletState.of(player);
			if (state.anim() == Anim.DASH && state.progress() > 0.15f && state.progress() < 0.7f && !state.frozen()) {
				Vec3d right = Vec3d.fromPolar(0, player.getYaw() + 90f);
				for (int side = -1; side <= 1; side += 2) {
					spark(world, player.getPos().add(0, 1.0, 0).add(right.multiply(0.6 * side)), Vec3d.fromPolar(0, player.getYaw()).multiply(-0.1), 0.08);
				}
				steam(world, player.getPos().add(0, 0.3, 0), Vec3d.fromPolar(0, player.getYaw()).multiply(-0.08), 0.04);
			}
		}
	}

	private static void spark(ClientWorld world, Vec3d at, Vec3d v, double spread) {
		world.addParticle(ModParticles.SAW_SPARK, at.x, at.y, at.z, v.x + RANDOM.nextGaussian() * spread, v.y + 0.05 + RANDOM.nextDouble() * spread, v.z + RANDOM.nextGaussian() * spread);
	}

	private static void steam(ClientWorld world, Vec3d at, Vec3d v, double spread) {
		world.addParticle(ModParticles.STEAM_PUFF, at.x, at.y, at.z, v.x + RANDOM.nextGaussian() * spread, v.y + RANDOM.nextDouble() * spread, v.z + RANDOM.nextGaussian() * spread);
	}

	private static Arc arc(Entity follow, Vec3d pos, float yaw, float from, float sweep, float delay, float tilt) {
		Arc a = new Arc();
		float r = (float) GauntletConfig.SWING_REACH;
		a.follow = follow;
		a.pos = pos;
		a.born = ClientGauntletState.now();
		a.delay = delay;
		a.life = 6.5f;
		a.from = yaw + from;
		a.sweep = sweep;
		a.outerStart = r * 0.86f;
		a.outerEnd = r;
		a.innerStart = r * 0.6f;
		a.innerEnd = r * 0.8f;
		a.y = 1.0f;
		a.tilt = tilt;
		a.alpha = 0.7f;
		ARCS.add(a);
		return a;
	}

	private static void ring(Vec3d pos, float start, float end, float width, float life, float alpha) {
		Arc a = new Arc();
		a.pos = pos;
		a.born = ClientGauntletState.now();
		a.life = life;
		a.outerStart = start;
		a.outerEnd = end;
		a.innerStart = Math.max(0, start - width);
		a.innerEnd = Math.max(0, end - width * 0.4f);
		a.alpha = alpha;
		ARCS.add(a);
	}

	public static void render(WorldRenderContext context) {
		VertexConsumerProvider.Immediate consumers = MinecraftClient.getInstance().getBufferBuilders().getEntityVertexConsumers();
		SawRibbon.renderWorld(context, consumers);
		Matrix4f matrix = context.matrixStack().peek().getPositionMatrix();
		Vec3d camera = context.camera().getPos();
		float now = ClientGauntletState.now();
		for (int pass = 0; pass < 2 && !ARCS.isEmpty(); pass++) {
			VertexConsumer out = consumers.getBuffer(pass == 0 ? FxLayers.COLOR : FxLayers.GLOW);
			for (Arc arc : ARCS) {
				float t = (now - arc.born - arc.delay) / arc.life;
				if (t >= 0 && t <= 1) {
					Vec3d pos = arc.follow != null && !arc.follow.isRemoved() ? arc.follow.getLerpedPos(context.tickDelta()) : arc.pos;
					draw(arc, t, pos.subtract(camera), matrix, out, pass == 0 ? 0.7f : 0.6f);
				}
			}
		}
		consumers.draw(FxLayers.COLOR);
		consumers.draw(FxLayers.GLOW);
	}

	private static void draw(Arc s, float t, Vec3d at, Matrix4f matrix, VertexConsumer out, float strength) {
		float ease = 1f - (1f - t) * (1f - t) * (1f - t);
		float inner = MathHelper.lerp(ease, s.innerStart, s.innerEnd), outer = MathHelper.lerp(ease, s.outerStart, s.outerEnd);
		boolean slash = s.sweep != 0f;
		float fade = (slash ? 1f - t * t : 1f - t) * s.alpha * strength;
		float head = slash ? Math.min(1f, ease * 1.2f) : 1f, tail = slash ? Math.max(0f, (t - 0.25f) / 0.75f) * 0.92f : 0f;
		float span = slash ? s.sweep : 360f, tilt = (float) Math.tan(Math.toRadians(s.tilt));
		int steps = Math.max(10, Math.round(Math.abs(span) * (head - tail) / 5f));
		for (int i = 0; i < steps; i++) {
			float a = MathHelper.lerp(i / (float) steps, tail, head), b = MathHelper.lerp((i + 1) / (float) steps, tail, head);
			float ka = slash ? (a - tail) / Math.max(0.01f, head - tail) : 1f, kb = slash ? (b - tail) / Math.max(0.01f, head - tail) : 1f;
			// 톱니 하나 = 두 칸: 천천히 솟았다가 뚝 떨어진다
			float ta = i % 3 * 0.12f, tb = (i % 3 + 1) * 0.12f;
			float mid = MathHelper.lerp(0.65f, inner, outer);
			float da = s.from + span * a, db = s.from + span * b, la = slash ? MathHelper.sin((a - 0.5f) * 3f) * tilt * Math.signum(s.sweep) : 0f, lb = slash ? MathHelper.sin((b - 0.5f) * 3f) * tilt * Math.signum(s.sweep) : 0f;
			point(matrix, out, at, da, inner, s.y + la * inner, RED, 0f);
			point(matrix, out, at, da, mid, s.y + la * mid, RED, 0.6f * ka * fade);
			point(matrix, out, at, db, mid, s.y + lb * mid, RED, 0.6f * kb * fade);
			point(matrix, out, at, db, inner, s.y + lb * inner, RED, 0f);
			point(matrix, out, at, da, mid, s.y + la * mid, RED, 0.6f * ka * fade);
			point(matrix, out, at, da, outer + ta, s.y + la * outer, EMBER, ka * ka * fade);
			point(matrix, out, at, db, outer + tb, s.y + lb * outer, EMBER, kb * kb * fade);
			point(matrix, out, at, db, mid, s.y + lb * mid, RED, 0.6f * kb * fade);
		}
	}

	private static void point(Matrix4f m, VertexConsumer out, Vec3d at, float degrees, float radius, float y, int color, float alpha) {
		float r = degrees * MathHelper.RADIANS_PER_DEGREE;
		float x = (float) at.x - MathHelper.sin(r) * radius, h = (float) at.y + y, z = (float) at.z + MathHelper.cos(r) * radius;
		// 카메라 코앞을 지나는 부분은 시야를 가리지 않게 지운다
		alpha *= MathHelper.clamp((MathHelper.sqrt(x * x + h * h + z * z) - 1.4f) / 1.8f, 0f, 1f);
		out.vertex(m, x, h, z)
				.color(color >> 16 & 255, color >> 8 & 255, color & 255, MathHelper.clamp(Math.round(alpha * 255), 0, 255)).next();
	}
}
