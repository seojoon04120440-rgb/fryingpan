package com.kinetic_ripper.client.fx;

import com.kinetic_ripper.RipperConfig;
import com.kinetic_ripper.client.ClientRipperState;
import com.kinetic_ripper.client.ClientRipperState.Anim;
import com.kinetic_ripper.client.render.AfterimageFeature;
import com.kinetic_ripper.network.ModPackets.Fx;
import com.kinetic_ripper.registry.ModParticles;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.joml.Matrix4f;

/** 톱날 궤적, 충격파 고리, 스파크. 서버가 보낸 ripper_fx 와 내 입력이 모두 여기로 들어온다. */
public final class RipperFx {
	private static final int GOLD = 0xFFB03A, HOT = 0xFFF2CC, STEAM = 0xDDE6EC, FIRE = 0xFF6A1E;
	private static final List<Shape> SHAPES = new ArrayList<>();
	private static final Random RANDOM = Random.create();

	/** 베기 궤적(sweep != 0)과 퍼지는 고리(sweep == 0)를 한 가지 모양으로 다룬다. */
	private static final class Shape {
		Entity follow;
		Vec3d pos;
		float born, life;
		float yaw, from, sweep;
		float innerStart, innerEnd, outerStart, outerEnd;
		float y, rise, tilt;
		int color;
		float alpha = 1f;
		boolean teeth;
	}

	private RipperFx() {
	}

	public static void clear() {
		SHAPES.clear();
	}

	public static void play(Fx fx, int ownerId, Vec3d pos, float yaw, float power, List<Vec3d> points) {
		MinecraftClient client = MinecraftClient.getInstance();
		ClientWorld world = client.world;
		if (world == null) {
			return;
		}
		Entity owner = world.getEntityById(ownerId);
		boolean self = client.player != null && ownerId == client.player.getId();
		ClientRipperState state = ClientRipperState.byId(ownerId);
		switch (fx) {
			case SLASH_RIGHT -> {
				state.play(Anim.SLASH_RIGHT, speed(0, power));
				slash(owner, pos, yaw, -110, 225, 6f, RipperConfig.COMBO_RADIUS, 9f);
			}
			case SLASH_LEFT -> {
				state.play(Anim.SLASH_LEFT, speed(1, power));
				slash(owner, pos, yaw, 110, -225, 6f, RipperConfig.COMBO_RADIUS, -9f);
			}
			case FINISHER -> {
				state.play(Anim.SPIN, speed(2, power));
				state.ghostTicks = Math.max(state.ghostTicks, 8);
				slash(owner, pos, yaw, 70, -430, 10f, RipperConfig.FINISHER_RADIUS, 0f);
				Shape low = slash(owner, pos, yaw, -20, -430, 12f, RipperConfig.FINISHER_RADIUS * 0.72f, 0f);
				low.y = 0.45f;
				low.rise = 1.3f;
				ring(pos.add(0, 0.12, 0), 0.8f, RipperConfig.FINISHER_RADIUS + 1f, 0.9f, 11f, GOLD, true);
				sparkRing(world, pos.add(0, 0.9, 0), 1.6f, 34, 0.55f, true);
			}
			case HIT -> {
				for (Vec3d point : points) {
					sparks(world, point, power >= 2 ? 12 : 6, 0.42f);
				}
				if (power > 0) {
					state.freeze(power);
				}
				if (self && power > 0) {
					ScreenShake.add(0.22f + 0.16f * power);
				}
			}
			case VENT -> {
				state.steamTicks = 24;
				ring(pos.add(0, 0.9, 0), 0.5f, RipperConfig.VENT_RADIUS + 0.8f, 1.5f, 12f, STEAM, false);
				ring(pos.add(0, 0.15, 0), 0.3f, RipperConfig.VENT_RADIUS, 0.6f, 10f, GOLD, true);
				for (int i = 0; i < 48; i++) {
					double a = RANDOM.nextDouble() * Math.PI * 2, s = 0.15 + RANDOM.nextDouble() * 0.38;
					world.addParticle(ModParticles.STEAM_PUFF, pos.x, pos.y + 0.7 + RANDOM.nextDouble() * 0.8, pos.z,
							Math.cos(a) * s, 0.02 + RANDOM.nextDouble() * 0.12, Math.sin(a) * s);
				}
				sparkRing(world, pos.add(0, 1, 0), 0.8f, 16, 0.5f, false);
				if (self) {
					ScreenShake.add(0.6f);
				}
			}
			case DIVE_START -> {
				state.play(Anim.DIVE, 1f);
				state.ghostTicks = Math.max(state.ghostTicks, 18);
				slash(owner, pos, yaw, -60, 420, 11f, 2.6f, 24f);
			}
			case DIVE_IMPACT -> {
				state.play(Anim.SPIN, 1.15f);
				ring(pos.add(0, 0.1, 0), 0.4f, RipperConfig.DIVE_RADIUS + 0.8f, 1.6f, 12f, GOLD, true);
				ring(pos.add(0, 0.25, 0), 0.2f, RipperConfig.DIVE_RADIUS * 0.75f, 0.8f, 9f, HOT, true);
				slash(owner, pos, yaw, 0, -400, 9f, RipperConfig.DIVE_RADIUS * 0.8f, 0f);
				sparkRing(world, pos.add(0, 0.3, 0), 1f, 44, 0.75f, true);
				for (int i = 0; i < 20; i++) {
					double a = RANDOM.nextDouble() * Math.PI * 2;
					world.addParticle(ParticleTypes.CLOUD, pos.x + Math.cos(a), pos.y + 0.15, pos.z + Math.sin(a), Math.cos(a) * 0.35, 0.03, Math.sin(a) * 0.35);
				}
				for (Vec3d point : points) {
					sparks(world, point, 14, 0.5f);
				}
				state.freeze(3);
				if (client.player != null) {
					ScreenShake.add((float) MathHelper.clamp(1.3 - client.player.getPos().distanceTo(pos) * 0.1, 0, 1.3) * power);
				}
			}
			case OVERDRIVE_START -> {
				state.play(Anim.OVERDRIVE, 1f);
				state.overdrive = RipperConfig.OVERDRIVE_TICKS;
				state.ghostTicks = RipperConfig.OVERDRIVE_TICKS;
				ring(pos.add(0, 1, 0), RipperConfig.OVERDRIVE_RADIUS + 1f, 0.4f, 1.0f, 8f, FIRE, true);
				if (self) {
					ScreenShake.add(0.7f);
				}
			}
			case OVERDRIVE_PULSE -> {
				float start = RANDOM.nextFloat() * 360f;
				Shape blade = slash(owner, pos, yaw, start, -300, 5f, RipperConfig.OVERDRIVE_RADIUS, RANDOM.nextFloat() * 26f - 13f);
				blade.color = FIRE;
				Shape inner = slash(owner, pos, yaw, start + 180, -300, 5f, RipperConfig.OVERDRIVE_RADIUS * 0.66f, RANDOM.nextFloat() * 26f - 13f);
				inner.y = 0.7f;
				sparkRing(world, pos.add(0, 0.8, 0), 2.4f, 10, 0.4f, true);
				for (int i = 0; i < 10; i++) {
					double a = RANDOM.nextDouble() * Math.PI * 2, r = 2.2 + RANDOM.nextDouble() * 2;
					world.addParticle(ParticleTypes.FLAME, pos.x + Math.cos(a) * r, pos.y + 0.2 + RANDOM.nextDouble(), pos.z + Math.sin(a) * r,
							-Math.sin(a) * 0.12 - Math.cos(a) * 0.08, 0.03, Math.cos(a) * 0.12 - Math.sin(a) * 0.08);
				}
				for (Vec3d point : points) {
					sparks(world, point, 5, 0.4f);
				}
				if (self) {
					ScreenShake.add(0.3f);
				}
			}
			case OVERDRIVE_END -> {
				state.overdrive = 0;
				state.steamTicks = 16;
				ring(pos.add(0, 0.8, 0), 0.4f, RipperConfig.OVERDRIVE_RADIUS + 1f, 1.2f, 10f, FIRE, true);
				sparkRing(world, pos.add(0, 1, 0), 1f, 24, 0.6f, false);
			}
			case HOOK_SHOOT -> state.play(Anim.HOOK, 1f);
			case HOOK_LATCH -> {
				sparks(world, pos, 14, 0.35f);
				state.ghostTicks = Math.max(state.ghostTicks, 12);
				if (self) {
					ScreenShake.add(0.35f);
				}
			}
			case HOOK_RELEASE -> {
				state.ghostTicks = Math.max(state.ghostTicks, 12);
				for (int i = 0; i < 8; i++) {
					world.addParticle(ModParticles.STEAM_PUFF, pos.x, pos.y + 0.3, pos.z, RANDOM.nextGaussian() * 0.08, -0.05, RANDOM.nextGaussian() * 0.08);
				}
			}
		}
	}

	private static float speed(int combo, float rpm) {
		return RipperConfig.COMBO_TICKS[combo] / (float) RipperConfig.comboTicks(combo, rpm);
	}

	// ---- 매 틱 -----------------------------------------------------------

	public static void tick(ClientWorld world) {
		float now = ClientRipperState.now();
		SHAPES.removeIf(shape -> now - shape.born > shape.life + 1 || now < shape.born - 2);
		for (Entity player : world.getPlayers()) {
			ClientRipperState state = ClientRipperState.of(player);
			if (state.steamTicks > 0 && world.random.nextInt(2) == 0) {
				world.addParticle(ModParticles.STEAM_PUFF, player.getX(), player.getY() + 1.25, player.getZ(), RANDOM.nextGaussian() * 0.03, 0.09, RANDOM.nextGaussian() * 0.03);
			}
			if (state.hookActive && state.ghostTicks > 0 && player.getVelocity().lengthSquared() > 0.3) {
				state.ghostTicks = Math.max(state.ghostTicks, 6);
				world.addParticle(ModParticles.RIPPER_SPARK, player.getX(), player.getY() + 1.1, player.getZ(), RANDOM.nextGaussian() * 0.08, 0.02, RANDOM.nextGaussian() * 0.08);
			}
		}
	}

	// ---- 만들기 ----------------------------------------------------------

	/** @param from 시작 각도(시선 기준, 오른쪽이 +) @param sweep 휩쓰는 각도 */
	private static Shape slash(Entity follow, Vec3d pos, float yaw, float from, float sweep, float life, float radius, float tilt) {
		Shape s = new Shape();
		s.follow = follow;
		s.pos = pos;
		s.yaw = yaw;
		s.from = from;
		s.sweep = sweep;
		s.born = ClientRipperState.now();
		s.life = life;
		s.innerStart = radius * 0.5f;
		s.innerEnd = radius * 0.72f;
		s.outerStart = radius * 0.86f;
		s.outerEnd = radius;
		s.y = 1.05f;
		s.tilt = tilt;
		s.color = GOLD;
		s.teeth = true;
		SHAPES.add(s);
		return s;
	}

	private static void ring(Vec3d pos, float start, float end, float width, float life, int color, boolean teeth) {
		Shape s = new Shape();
		s.pos = pos;
		s.born = ClientRipperState.now();
		s.life = life;
		s.outerStart = start;
		s.outerEnd = end;
		s.innerStart = Math.max(0, start - width);
		s.innerEnd = Math.max(0, end - width * 0.35f);
		s.color = color;
		s.alpha = 0.8f;
		s.teeth = teeth;
		SHAPES.add(s);
	}

	private static void sparks(ClientWorld world, Vec3d at, int count, float speed) {
		for (int i = 0; i < count; i++) {
			world.addParticle(ModParticles.RIPPER_SPARK, at.x, at.y, at.z,
					RANDOM.nextGaussian() * speed * 0.6, 0.06 + RANDOM.nextDouble() * speed * 0.7, RANDOM.nextGaussian() * speed * 0.6);
		}
		world.addParticle(ModParticles.SAW_SWIRL, at.x, at.y, at.z, 0, 0, 0);
	}

	/** 접선 방향으로 튀는 스파크 고리. */
	private static void sparkRing(ClientWorld world, Vec3d center, float radius, int count, float speed, boolean swirl) {
		for (int i = 0; i < count; i++) {
			double a = Math.PI * 2 * i / count + RANDOM.nextDouble() * 0.2, c = Math.cos(a), s = Math.sin(a);
			double v = speed * (0.6 + RANDOM.nextDouble() * 0.6);
			world.addParticle(ModParticles.RIPPER_SPARK, center.x + c * radius, center.y + RANDOM.nextDouble() * 0.4, center.z + s * radius,
					(c * 0.6 + s * 0.8) * v, 0.05 + RANDOM.nextDouble() * 0.16, (s * 0.6 - c * 0.8) * v);
			if (swirl && i % 5 == 0) {
				world.addParticle(ModParticles.SAW_SWIRL, center.x + c * radius * 1.5, center.y + 0.2, center.z + s * radius * 1.5, c * 0.12, 0.02, s * 0.12);
			}
		}
	}

	// ---- 그리기 ----------------------------------------------------------

	public static void render(WorldRenderContext context) {
		VertexConsumerProvider.Immediate consumers = MinecraftClient.getInstance().getBufferBuilders().getEntityVertexConsumers();
		Vec3d camera = context.camera().getPos();
		AfterimageFeature.renderGhosts(consumers, camera, context.matrixStack().peek().getPositionMatrix());
		if (SHAPES.isEmpty()) {
			return;
		}
		RenderLayer layer = RenderLayer.getLightning();
		VertexConsumer out = consumers.getBuffer(layer);
		Matrix4f matrix = context.matrixStack().peek().getPositionMatrix();
		float now = ClientRipperState.now();
		for (Shape shape : SHAPES) {
			float t = (now - shape.born) / shape.life;
			if (t < 0 || t > 1) {
				continue;
			}
			Vec3d pos = shape.follow != null && !shape.follow.isRemoved() ? shape.follow.getLerpedPos(context.tickDelta()) : shape.pos;
			draw(shape, t, pos.subtract(camera), matrix, out);
		}
		consumers.draw(layer);
	}

	private static void draw(Shape s, float t, Vec3d at, Matrix4f matrix, VertexConsumer out) {
		float ease = 1f - (1f - t) * (1f - t) * (1f - t);
		float inner = MathHelper.lerp(ease, s.innerStart, s.innerEnd), outer = MathHelper.lerp(ease, s.outerStart, s.outerEnd);
		boolean slash = s.sweep != 0f;
		float fade = slash ? 1f - t * t : 1f - t;
		// 베기는 앞머리가 먼저 달리고 꼬리가 뒤따라 사라진다
		float head = slash ? Math.min(1f, ease * 1.25f) : 1f;
		float tail = slash ? Math.max(0f, (t - 0.3f) / 0.7f) * 0.9f : 0f;
		float span = slash ? s.sweep : 360f;
		int steps = Math.max(12, Math.round(Math.abs(span) * (head - tail) / 6f));
		float y = s.y + s.rise * ease;
		float tilt = (float) Math.tan(Math.toRadians(s.tilt));
		float spin = t * 5f;
		for (int i = 0; i < steps; i++) {
			float a = MathHelper.lerp(i / (float) steps, tail, head), b = MathHelper.lerp((i + 1) / (float) steps, tail, head);
			float ka = slash ? (a - tail) / Math.max(0.01f, head - tail) : 1f, kb = slash ? (b - tail) / Math.max(0.01f, head - tail) : 1f;
			float degA = s.yaw + s.from + span * a, degB = s.yaw + s.from + span * b;
			float toothA = s.teeth ? tooth(i, spin) : 0f, toothB = s.teeth ? tooth(i + 1, spin) : 0f;
			float outA = outer + toothA * 0.26f, outB = outer + toothB * 0.26f;
			float mid = MathHelper.lerp(0.72f, inner, outer);
			float relA = s.from + span * a, relB = s.from + span * b;
			// 넓은 색 띠 + 바깥쪽의 하얗게 달아오른 날
			band(matrix, out, at, degA, degB, relA, relB, inner, mid, inner, mid, y, tilt, s.color, 0f, 0.42f * ka * fade * s.alpha, 0f, 0.42f * kb * fade * s.alpha);
			band(matrix, out, at, degA, degB, relA, relB, mid, outA, mid, outB, y, tilt, s.color == STEAM ? STEAM : HOT,
					0.42f * ka * fade * s.alpha, 0.85f * ka * ka * fade * s.alpha, 0.42f * kb * fade * s.alpha, 0.85f * kb * kb * fade * s.alpha);
		}
	}

	private static float tooth(int i, float spin) {
		return Math.floorMod(i + (int) spin, 2) == 0 ? 1f : -0.3f;
	}

	private static void band(Matrix4f m, VertexConsumer out, Vec3d at, float degA, float degB, float relA, float relB, float inA, float outA, float inB, float outB,
			float y, float tilt, int color, float aIn, float aOut, float bIn, float bOut) {
		float sa = -MathHelper.sin(degA * MathHelper.RADIANS_PER_DEGREE), ca = MathHelper.cos(degA * MathHelper.RADIANS_PER_DEGREE);
		float sb = -MathHelper.sin(degB * MathHelper.RADIANS_PER_DEGREE), cb = MathHelper.cos(degB * MathHelper.RADIANS_PER_DEGREE);
		float la = MathHelper.sin(relA * MathHelper.RADIANS_PER_DEGREE) * tilt, lb = MathHelper.sin(relB * MathHelper.RADIANS_PER_DEGREE) * tilt;
		float x = (float) at.x, yy = (float) at.y + y, z = (float) at.z;
		// 컬링이 켜진 레이어라 앞뒤 두 번 그린다
		for (int side = 0; side < 2; side++) {
			if (side == 0) {
				put(m, out, x + sa * inA, yy + la * inA, z + ca * inA, color, aIn);
				put(m, out, x + sa * outA, yy + la * outA, z + ca * outA, color, aOut);
				put(m, out, x + sb * outB, yy + lb * outB, z + cb * outB, color, bOut);
				put(m, out, x + sb * inB, yy + lb * inB, z + cb * inB, color, bIn);
			} else {
				put(m, out, x + sb * inB, yy + lb * inB, z + cb * inB, color, bIn);
				put(m, out, x + sb * outB, yy + lb * outB, z + cb * outB, color, bOut);
				put(m, out, x + sa * outA, yy + la * outA, z + ca * outA, color, aOut);
				put(m, out, x + sa * inA, yy + la * inA, z + ca * inA, color, aIn);
			}
		}
	}

	private static void put(Matrix4f m, VertexConsumer out, float x, float y, float z, int color, float alpha) {
		out.vertex(m, x, y, z).color(color >> 16 & 255, color >> 8 & 255, color & 255, MathHelper.clamp(Math.round(alpha * 255), 0, 255)).next();
	}
}
