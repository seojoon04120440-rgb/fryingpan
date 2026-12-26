package com.forearm_saw_gauntlet.client.hud;

import com.forearm_saw_gauntlet.GauntletConfig;
import com.forearm_saw_gauntlet.client.ClientGauntletState;
import com.forearm_saw_gauntlet.combat.GauntletCombat;
import com.forearm_saw_gauntlet.item.ForearmSawGauntletItem;
import com.forearm_saw_gauntlet.item.GauntletPhase;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** 조준점 오른쪽의 얇은 호 하나와, 표적이 잡혔을 때만 왼쪽에 뜨는 거리. 할 일이 없으면 스스로 사라진다. */
public final class GauntletHud {
	private static final float RADIUS = 15f, WIDTH = 1.6f, HALF_ANGLE = 46f;
	private static final int DARK = 0x0E1418, CYAN = 0x4FE3F2, DIM = 0x3E7F8C, WHITE = 0xE9FDFF;

	private static float fade, lastFade;
	private static int idle;
	private static float distanceFade, lastDistanceFade;
	private static int distance;
	private static boolean wasReady = true;
	private static float flash;

	private GauntletHud() {
	}

	public static void tick(MinecraftClient client, ClientPlayerEntity player) {
		lastFade = fade;
		lastDistanceFade = distanceFade;
		if (!ForearmSawGauntletItem.isHeld(player)) {
			fade = lastFade = distanceFade = lastDistanceFade = 0f;
			idle = 0;
			return;
		}
		ClientGauntletState state = ClientGauntletState.of(player);
		boolean ready = state.phase == GauntletPhase.RETRACTED && state.cooldown <= 0;
		if (ready && !wasReady) {
			flash = 1f;
		}
		wasReady = ready;
		flash = Math.max(0f, flash - 0.08f);
		idle = ready ? idle + 1 : 0;
		// 전개할 수 있는 채로 1.5초가 지나면 사라진다
		fade = MathHelper.clamp(fade + (idle > 30 ? -0.07f : 0.2f), 0f, 1f);

		double found = target(player);
		if (found >= 0) {
			distance = Math.max(1, (int) Math.round(found));
		}
		distanceFade = MathHelper.clamp(distanceFade + (found >= 0 ? 0.34f : -0.25f), 0f, 1f);
	}

	/** 조준선 위의 때릴 수 있는 적까지의 거리. 없거나 벽 뒤면 -1. */
	private static double target(ClientPlayerEntity player) {
		double range = GauntletConfig.TARGET_RANGE;
		Vec3d eye = player.getEyePos(), look = player.getRotationVec(1f);
		HitResult wall = player.raycast(range, 1f, false);
		double limit = wall.getType() == HitResult.Type.MISS ? range : wall.getPos().distanceTo(eye);
		EntityHitResult hit = ProjectileUtil.raycast(player, eye, eye.add(look.multiply(limit)), player.getBoundingBox().stretch(look.multiply(limit)).expand(1),
				e -> e instanceof LivingEntity living && GauntletCombat.canHurt(player, living), limit * limit);
		return hit == null ? -1 : hit.getPos().distanceTo(eye);
	}

	public static void render(DrawContext context, float tickDelta) {
		MinecraftClient client = MinecraftClient.getInstance();
		ClientPlayerEntity player = client.player;
		if (player == null || client.options.hudHidden || player.isSpectator() || !ForearmSawGauntletItem.isHeld(player)
				|| !client.options.getPerspective().isFirstPerson()) {
			return;
		}
		float cx = context.getScaledWindowWidth() / 2f, cy = context.getScaledWindowHeight() / 2f;
		float alpha = MathHelper.lerp(tickDelta, lastFade, fade);
		if (alpha > 0.02f) {
			gauge(context, ClientGauntletState.of(player), cx, cy, alpha, tickDelta);
		}
		float shown = MathHelper.lerp(tickDelta, lastDistanceFade, distanceFade);
		// 글자는 알파가 아주 낮으면 바닐라가 불투명하게 그리므로 그 전에 멈춘다
		if (shown > 0.05f) {
			String text = distance + "m";
			context.drawText(client.textRenderer, text, Math.round(cx - RADIUS - 5 - client.textRenderer.getWidth(text)), Math.round(cy - 4), argb(WHITE, shown), true);
		}
	}

	private static void gauge(DrawContext context, ClientGauntletState state, float cx, float cy, float alpha, float tickDelta) {
		context.draw();
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableCull();
		RenderSystem.setShader(GameRenderer::getPositionColorProgram);
		Matrix4f m = context.getMatrices().peek().getPositionMatrix();
		arc(m, cx, cy, RADIUS - 0.7f, WIDTH + 1.4f, HALF_ANGLE + 2f, -HALF_ANGLE - 2f, argb(DARK, 0.62f * alpha));
		float level;
		int color;
		if (state.phase.open()) {
			level = MathHelper.clamp((state.hold - tickDelta) / GauntletConfig.HOLD_TICKS, 0f, 1f);
			// 끝나기 2초 전부터 깜박인다
			color = state.hold < 40 && MathHelper.sin(ClientGauntletState.now() * 0.9f) < 0f ? DIM : CYAN;
		} else if (state.cooldown > 0) {
			level = 1f - MathHelper.clamp((state.cooldown - tickDelta) / GauntletConfig.COOLDOWN_TICKS, 0f, 1f);
			color = DIM;
		} else {
			level = 1f;
			color = CYAN;
		}
		if (level > 0.004f) {
			arc(m, cx, cy, RADIUS, WIDTH, HALF_ANGLE, HALF_ANGLE - 2 * HALF_ANGLE * level, argb(blend(color, WHITE, flash), alpha));
		}
		// 전개 중 다시 돌진할 수 있으면 호 아래 끝에 작은 점
		if (state.phase == GauntletPhase.DEPLOYED) {
			arc(m, cx, cy, RADIUS, WIDTH, HALF_ANGLE + 10f, HALF_ANGLE + 6f, argb(state.dashCooldown <= 0 ? WHITE : DARK, (state.dashCooldown <= 0 ? 1f : 0.6f) * alpha));
		}
		RenderSystem.enableCull();
		RenderSystem.disableBlend();
	}

	/** 각도는 도 단위, 0 = 오른쪽, + = 아래. 가장자리에 반 픽셀짜리 옅은 띠를 둘러 매끈하게 보인다. */
	private static void arc(Matrix4f m, float cx, float cy, float inner, float width, float from, float to, int argb) {
		int clear = argb & 0xFFFFFF;
		strip(m, cx, cy, inner - 0.35f, inner, from, to, clear, argb);
		strip(m, cx, cy, inner, inner + width, from, to, argb, argb);
		strip(m, cx, cy, inner + width, inner + width + 0.35f, from, to, argb, clear);
	}

	private static void strip(Matrix4f m, float cx, float cy, float r0, float r1, float from, float to, int c0, int c1) {
		BufferBuilder buffer = Tessellator.getInstance().getBuffer();
		buffer.begin(VertexFormat.DrawMode.TRIANGLE_STRIP, VertexFormats.POSITION_COLOR);
		int steps = Math.max(2, Math.round(Math.abs(to - from) / 4f));
		for (int i = 0; i <= steps; i++) {
			float a = MathHelper.lerp(i / (float) steps, from, to) * MathHelper.RADIANS_PER_DEGREE, c = MathHelper.cos(a), s = MathHelper.sin(a);
			buffer.vertex(m, cx + c * r0, cy + s * r0, 0).color(c0).next();
			buffer.vertex(m, cx + c * r1, cy + s * r1, 0).color(c1).next();
		}
		BufferRenderer.drawWithGlobalProgram(buffer.end());
	}

	private static int argb(int rgb, float alpha) {
		return MathHelper.clamp(Math.round(alpha * 255), 0, 255) << 24 | rgb;
	}

	private static int blend(int a, int b, float f) {
		int out = 0;
		for (int shift = 0; shift < 24; shift += 8) {
			out |= Math.round((a >> shift & 255) * (1 - f) + (b >> shift & 255) * f) << shift;
		}
		return out;
	}
}
