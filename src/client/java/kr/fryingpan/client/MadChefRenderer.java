package kr.fryingpan.client;

import kr.fryingpan.FryingPanMod;
import kr.fryingpan.KitchenBoss;
import kr.fryingpan.MadChefEntity;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.util.Identifier;

/** 미치광이 셰프: 사람 모양 몸에 높은 요리사 모자 */
final class MadChefRenderer
		extends BipedEntityRenderer<MadChefEntity, BipedEntityRenderState, BipedEntityModel<BipedEntityRenderState>> {
	private static final EntityModelLayer LAYER = new EntityModelLayer(FryingPanMod.id("mad_chef"), "main");
	private static final Identifier TEXTURE = FryingPanMod.id("textures/entity/mad_chef.png");

	private MadChefRenderer(EntityRendererFactory.Context context) {
		super(context, new BipedEntityModel<>(context.getPart(LAYER)), 0.6F);
	}

	static void register() {
		EntityModelLayerRegistry.registerModelLayer(LAYER, MadChefRenderer::model);
		EntityRendererRegistry.register(KitchenBoss.MAD_CHEF, MadChefRenderer::new);
	}

	private static TexturedModelData model() {
		ModelData data = BipedEntityModel.getModelData(Dilation.NONE, 0.0F);
		data.getRoot().getChild("head").addChild("toque",
				ModelPartBuilder.create().uv(0, 32).cuboid(-5.0F, -15.5F, -5.0F, 10.0F, 8.0F, 10.0F),
				ModelTransform.NONE);
		return TexturedModelData.of(data, 64, 64);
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
