package kr.fryingpan.client;

import kr.fryingpan.CustomerEntity;
import kr.fryingpan.FryingPanMod;
import kr.fryingpan.Orders;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.util.Identifier;

/** 손님: 사람 모양, 손님 종류마다 옷이 다르다. */
final class CustomerRenderer
		extends BipedEntityRenderer<CustomerEntity, CustomerRenderer.State, BipedEntityModel<CustomerRenderer.State>> {
	private static final EntityModelLayer LAYER = new EntityModelLayer(FryingPanMod.id("customer"), "main");
	private static final Identifier[] TEXTURES = new Identifier[CustomerEntity.PERSONAS];

	static {
		for (int i = 0; i < TEXTURES.length; i++) {
			TEXTURES[i] = FryingPanMod.id("textures/entity/customer_" + i + ".png");
		}
	}

	static final class State extends BipedEntityRenderState {
		int persona;
	}

	private CustomerRenderer(EntityRendererFactory.Context context) {
		super(context, new BipedEntityModel<>(context.getPart(LAYER)), 0.5F);
	}

	static void register() {
		EntityModelLayerRegistry.registerModelLayer(LAYER,
				() -> TexturedModelData.of(BipedEntityModel.getModelData(Dilation.NONE, 0.0F), 64, 64));
		EntityRendererRegistry.register(Orders.CUSTOMER, CustomerRenderer::new);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void updateRenderState(CustomerEntity entity, State state, float tickDelta) {
		super.updateRenderState(entity, state, tickDelta);
		state.persona = Math.floorMod(entity.persona(), TEXTURES.length);
	}

	@Override
	public Identifier getTexture(State state) {
		return TEXTURES[state.persona];
	}
}
