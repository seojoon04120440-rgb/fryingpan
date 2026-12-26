package com.forearm_saw_gauntlet.client.render;

import com.forearm_saw_gauntlet.ForearmSawGauntletMod;
import java.util.List;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** GauntletMesh 를 게임 화면에 그린다. 행렬은 팔 좌표(픽셀 단위, 원점 = 팔 중심축)에 맞춰져 있어야 한다. */
public final class GauntletPainter {
	public static final Identifier TEXTURE = ForearmSawGauntletMod.id("textures/entity/gauntlet.png");

	private GauntletPainter() {
	}

	/** @param left 왼팔이면 좌우를 뒤집는다 @param gui 인벤토리 화면은 위아래가 뒤집혀 있어 빛 방향을 바로잡는다 */
	public static void draw(MatrixStack matrices, VertexConsumerProvider consumers, float open, float run, boolean left, boolean gui, int light, int overlay) {
		VertexConsumer out = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE));
		Matrix4f base = matrices.peek().getPositionMatrix();
		Matrix3f baseNormal = matrices.peek().getNormalMatrix();
		float mirror = left ? -1f : 1f;
		GauntletDrawer.draw(open, run, (mesh, m) -> {
			Matrix4f pos = new Matrix4f(base).scale(mirror, 1f, 1f).mul(toMatrix(m));
			Matrix3f normal = new Matrix3f(baseNormal).scale(mirror, 1f, 1f).mul(new Matrix3f(m[0], m[4], m[8], m[1], m[5], m[9], m[2], m[6], m[10]));
			quads(mesh, pos, normal, out, light, overlay, gui);
		});
	}

	/** 행 우선 3x4 → JOML 행렬. */
	public static Matrix4f toMatrix(float[] m) {
		return new Matrix4f(m[0], m[4], m[8], 0, m[1], m[5], m[9], 0, m[2], m[6], m[10], 0, m[3], m[7], m[11], 1);
	}

	private static void quads(List<GauntletMesh.Quad> mesh, Matrix4f pos, Matrix3f normal, VertexConsumer out, int light, int overlay, boolean gui) {
		Vector3f n = new Vector3f();
		for (GauntletMesh.Quad quad : mesh) {
			normal.transform(n.set(quad.nx, quad.ny, quad.nz)).normalize();
			if (gui) {
				n.y = -n.y;
			}
			int lit = quad.glow ? LightmapTextureManager.MAX_LIGHT_COORDINATE : light;
			for (int i = 0; i < 4; i++) {
				out.vertex(pos, quad.pos[i * 3], quad.pos[i * 3 + 1], quad.pos[i * 3 + 2]).color(255, 255, 255, 255)
						.texture(quad.uv[i * 2], quad.uv[i * 2 + 1]).overlay(overlay).light(lit).normal(n.x, n.y, n.z).next();
			}
		}
	}
}
