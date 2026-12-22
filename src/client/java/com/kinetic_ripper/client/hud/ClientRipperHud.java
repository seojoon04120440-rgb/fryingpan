package com.kinetic_ripper.client.hud;

import com.kinetic_ripper.RipperConfig;
import com.kinetic_ripper.client.ClientGrapple;
import com.kinetic_ripper.client.ClientRipperState;
import com.kinetic_ripper.entity.GrappleHookEntity;
import com.kinetic_ripper.item.KineticRipperItem;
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
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;

/** 조준점 둘레 표시: 오른쪽 호 = RPM/열, 아래 톱니 셋 = 콤보, 왼쪽 = 훅 거리. */
public final class ClientRipperHud {
	private static final float RADIUS = 17f;
	private static float shown;
	private static double aimDistance = -1;
	private static int deniedTicks;

	private ClientRipperHud() {
	}

	/** RPM 이 모자라 오버드라이브를 못 쓸 때 40 눈금을 깜박인다. */
	public static void denied() {
		deniedTicks = 12;
	}

	public static void tick(MinecraftClient client, ClientPlayerEntity player) {
		deniedTicks = Math.max(0, deniedTicks - 1);
		if (!KineticRipperItem.isHeld(player)) {
			shown = 0;
			return;
		}
		shown = MathHelper.lerp(0.4f, shown, ClientRipperState.of(player).rpm);
		GrappleHookEntity hook = ClientGrapple.current(player);
		if (hook != null) {
			aimDistance = hook.getPos().distanceTo(player.getEyePos());
		} else {
			HitResult hit = player.raycast(RipperConfig.HOOK_RANGE, 1f, false);
			aimDistance = hit.getType() == HitResult.Type.MISS ? -1 : hit.getPos().distanceTo(player.getEyePos());
		}
	}

	public static void render(DrawContext context, float tickDelta) {
		MinecraftClient client = MinecraftClient.getInstance();
		ClientPlayerEntity player = client.player;
		if (player == null || client.options.hudHidden || player.isSpectator() || !KineticRipperItem.isHeld(player)) {
			return;
		}
		ClientRipperState state = ClientRipperState.of(player);
		float cx = context.getScaledWindowWidth() / 2f, cy = context.getScaledWindowHeight() / 2f;
		float time = ClientRipperState.now();
		context.draw();
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableCull();
		RenderSystem.setShader(GameRenderer::getPositionColorProgram);
		Matrix4f m = context.getMatrices().peek().getPositionMatrix();

		// RPM/열: 오른쪽 아래(0)에서 오른쪽 위(100)로 차오른다
		float level = MathHelper.clamp(shown / 100f, 0f, 1f);
		arc(m, cx, cy, RADIUS, 3f, 52f, -52f, 0x90141210);
		int color = state.overdrive > 0 ? pulse(0xFFFF7A2A, 0xFFFFF0C0, time) : level > 0.85f ? pulse(0xFFFF5A2A, 0xFFFFB05A, time) : blend(0xFFD9A24A, 0xFFFF8A2A, level);
		if (level > 0.005f) {
			arc(m, cx, cy, RADIUS + 0.6f, 1.8f, 52f, 52f - 104f * level, color);
		}
		// 오버드라이브를 쓸 수 있는 선
		float mark = 52f - 104f * RipperConfig.OVERDRIVE_MIN_RPM / 100f;
		int markColor = deniedTicks > 0 && deniedTicks / 3 % 2 == 0 ? 0xFFFF3A2A : shown >= RipperConfig.OVERDRIVE_MIN_RPM ? 0xFFFFF0C8 : 0xA0B0A898;
		arc(m, cx, cy, RADIUS - 1f, 6f, mark + 1.6f, mark - 1.6f, markColor);

		// 콤보: 다음에 나갈 단계가 밝다. 셋째는 피니셔라 크다
		for (int i = 0; i < 3; i++) {
			boolean next = state.combo == i;
			float x = cx + (i - 1) * 9f, y = cy + RADIUS + 7f, size = i == 2 ? 3.6f : 2.8f;
			gear(m, x, y, size, next ? time * 0.18f : 0f, next ? (i == 2 ? 0xFFFF9A3A : 0xFFFFE0A0) : 0x90807868);
		}
		RenderSystem.enableCull();
		RenderSystem.disableBlend();

		GrappleHookEntity hook = ClientGrapple.current(player);
		String text = aimDistance < 0 ? "--" : Math.round(aimDistance) + "m";
		int textColor = hook != null ? (hook.isLatched() ? 0xFFFFC04A : 0xFFFFFFFF) : aimDistance < 0 ? 0x90A0A0A0 : 0xFFD8D8D0;
		int width = client.textRenderer.getWidth(text);
		context.drawText(client.textRenderer, text, Math.round(cx - RADIUS - 5 - width), Math.round(cy - 4), textColor, true);
		if (shown > 1f) {
			context.drawText(client.textRenderer, Integer.toString(Math.round(shown)), Math.round(cx + RADIUS + 6), Math.round(cy - 4), color, true);
		}
	}

	/** 각도는 도 단위, 0 = 오른쪽, + = 아래. */
	private static void arc(Matrix4f m, float cx, float cy, float inner, float width, float from, float to, int argb) {
		BufferBuilder buffer = Tessellator.getInstance().getBuffer();
		buffer.begin(VertexFormat.DrawMode.TRIANGLE_STRIP, VertexFormats.POSITION_COLOR);
		int steps = Math.max(2, Math.round(Math.abs(to - from) / 5f));
		for (int i = 0; i <= steps; i++) {
			float a = MathHelper.lerp(i / (float) steps, from, to) * MathHelper.RADIANS_PER_DEGREE;
			float c = MathHelper.cos(a), s = MathHelper.sin(a);
			buffer.vertex(m, cx + c * inner, cy + s * inner, 0).color(argb).next();
			buffer.vertex(m, cx + c * (inner + width), cy + s * (inner + width), 0).color(argb).next();
		}
		BufferRenderer.drawWithGlobalProgram(buffer.end());
	}

	private static void gear(Matrix4f m, float cx, float cy, float radius, float spin, int argb) {
		BufferBuilder buffer = Tessellator.getInstance().getBuffer();
		buffer.begin(VertexFormat.DrawMode.TRIANGLE_STRIP, VertexFormats.POSITION_COLOR);
		int points = 16;
		for (int i = 0; i <= points; i++) {
			float a = spin + MathHelper.TAU * i / points, r = i % 2 == 0 ? radius : radius * 0.68f;
			buffer.vertex(m, cx + MathHelper.cos(a) * radius * 0.3f, cy + MathHelper.sin(a) * radius * 0.3f, 0).color(argb).next();
			buffer.vertex(m, cx + MathHelper.cos(a) * r, cy + MathHelper.sin(a) * r, 0).color(argb).next();
		}
		BufferRenderer.drawWithGlobalProgram(buffer.end());
	}

	private static int pulse(int a, int b, float time) {
		return blend(a, b, 0.5f + 0.5f * MathHelper.sin(time * 0.9f));
	}

	private static int blend(int a, int b, float f) {
		int out = 0;
		for (int shift = 0; shift < 32; shift += 8) {
			out |= Math.round(MathHelper.lerp(f, a >> shift & 255, b >> shift & 255)) << shift;
		}
		return out;
	}
}
