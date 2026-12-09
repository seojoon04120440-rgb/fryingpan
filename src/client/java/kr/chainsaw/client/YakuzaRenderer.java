package kr.chainsaw.client;

import kr.chainsaw.ChainsawMod;
import kr.chainsaw.YakuzaEntity;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.util.Identifier;

/** 정장 차림의 야쿠자 (사람 모양) */
final class YakuzaRenderer extends BipedEntityRenderer<YakuzaEntity, BipedEntityRenderState, BipedEntityModel<BipedEntityRenderState>> {
	private static final Identifier TEXTURE = ChainsawMod.id("textures/entity/yakuza.png");

	YakuzaRenderer(EntityRendererFactory.Context context) {
		super(context, new BipedEntityModel<>(context.getPart(EntityModelLayers.ZOMBIE)), 0.5F);
	}

	@Override
	public BipedEntityRenderState createRenderState() {
		return new BipedEntityRenderState();
	}

	@Override
	public Identifier getTexture(BipedEntityRenderState state) {
		return TEXTURE;
	}
}
