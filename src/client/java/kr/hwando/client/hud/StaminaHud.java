package kr.hwando.client.hud;

import com.mojang.blaze3d.systems.RenderSystem;

import kr.hwando.client.ClientHwando;
import kr.hwando.combat.HwandoConfig;
import kr.hwando.item.HwandoItem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;

/** 조준선 바로 아래의 마름모 스태미나 게이지. 환도를 들고 있을 때만 보인다. */
public final class StaminaHud {
	public static final StaminaHud INSTANCE = new StaminaHud();

	/** 조준선 가운데에서 게이지 가운데까지. 바닐라 공격 표시(조준선 아래 9~13)와 겹치지 않는 거리. */
	private static final int OFFSET_Y = 21;

	private float shown = 1.0F;
	private float prevShown = 1.0F;
	private float ghost = 1.0F;
	private float prevGhost = 1.0F;
	private float alpha;
	private float prevAlpha;
	private float shake;
	private float prevShake;
	private int age;

	private StaminaHud() {
	}

	/** 탈진했거나 지친 채로 칼을 휘두르려 했을 때 흔든다. */
	public void shake() {
		this.shake = 1.0F;
	}

	public void tick(MinecraftClient client) {
		this.age++;
		this.prevShown = this.shown;
		this.prevGhost = this.ghost;
		this.prevAlpha = this.alpha;
		this.prevShake = this.shake;

		float target = ClientHwando.INSTANCE.stamina() / HwandoConfig.MAX_STAMINA;
		this.shown += (target - this.shown) * 0.6F;
		if (Math.abs(target - this.shown) < 0.002F) {
			this.shown = target;
		}
		this.ghost = this.ghost > this.shown ? Math.max(this.shown, this.ghost - 0.022F) : this.shown;
		this.shake = this.shake < 0.03F ? 0.0F : this.shake * 0.78F;

		boolean holding = HwandoItem.isHwando(client.player.getMainHandStack()) && !client.player.isSpectator();
		// 납도하고 가득 차 있으면 흐리게 물러난다.
		float goal = !holding ? 0.0F : ClientHwando.INSTANCE.sheathed() && target >= 1.0F ? 0.28F : 1.0F;
		this.alpha = MathHelper.clamp(this.alpha + MathHelper.clamp(goal - this.alpha, -0.08F, 0.34F), 0.0F, 1.0F);
	}

	public void render(DrawContext context, float tickDelta) {
		MinecraftClient client = MinecraftClient.getInstance();
		float a = MathHelper.lerp(tickDelta, this.prevAlpha, this.alpha);
		if (a <= 0.01F || client.player == null || client.options.hudHidden) {
			return;
		}
		float time = this.age + tickDelta;
		float wobble = MathHelper.lerp(tickDelta, this.prevShake, this.shake) * MathHelper.sin(time * 2.6F) * 2.4F;
		float cx = context.getScaledWindowWidth() / 2.0F + wobble;
		float cy = context.getScaledWindowHeight() / 2.0F + OFFSET_Y;
		float blink = 0.5F + 0.5F * MathHelper.sin(time * 0.62F);

		context.draw();
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableCull();
		RenderSystem.setShader(GameRenderer::getPositionColorProgram);
		Matrix4f matrix = context.getMatrices().peek().getPositionMatrix();
		BufferBuilder buffer = Tessellator.getInstance().getBuffer();
		buffer.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
		StaminaGauge.draw((x0, y0, x1, y1, x2, y2, rgb, alpha) -> {
			int r = rgb >> 16 & 255;
			int g = rgb >> 8 & 255;
			int b = rgb & 255;
			int o = MathHelper.clamp((int) (alpha * 255.0F), 0, 255);
			buffer.vertex(matrix, x0, y0, 0.0F).color(r, g, b, o).next();
			buffer.vertex(matrix, x1, y1, 0.0F).color(r, g, b, o).next();
			buffer.vertex(matrix, x2, y2, 0.0F).color(r, g, b, o).next();
		}, cx, cy, MathHelper.lerp(tickDelta, this.prevShown, this.shown), MathHelper.lerp(tickDelta, this.prevGhost, this.ghost),
				ClientHwando.INSTANCE.exhausted(), blink, a);
		BufferRenderer.drawWithGlobalProgram(buffer.end());
		RenderSystem.enableCull();
		RenderSystem.disableBlend();
	}
}
