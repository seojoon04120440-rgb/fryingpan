package com.forearm_saw_gauntlet.client.fx;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;

/** 리본 궤적용 레이어. 깊이를 쓰지 않아서 겹쳐도 서로를 가리지 않는다. */
public final class FxLayers extends RenderLayer {
	/** 밝은 하늘 앞에서도 색이 살아 있게 하는 반투명 밑칠. */
	public static final RenderLayer COLOR = layer("forearm_saw_color", TRANSLUCENT_TRANSPARENCY);
	/** 빛을 더하는 덧칠. */
	public static final RenderLayer GLOW = layer("forearm_saw_glow", LIGHTNING_TRANSPARENCY);

	private static RenderLayer layer(String name, Transparency transparency) {
		return RenderLayer.of(name, VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS, 65536, false, false,
				MultiPhaseParameters.builder().program(LIGHTNING_PROGRAM).transparency(transparency).cull(DISABLE_CULLING).writeMaskState(COLOR_MASK).build(false));
	}

	private FxLayers(String name, VertexFormat format, VertexFormat.DrawMode mode, int size, boolean crumbling, boolean translucent, Runnable begin, Runnable end) {
		super(name, format, mode, size, crumbling, translucent, begin, end);
	}
}
