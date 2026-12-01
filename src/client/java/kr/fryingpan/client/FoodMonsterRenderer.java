package kr.fryingpan.client;

import kr.fryingpan.FoodMonsterEntity;
import kr.fryingpan.FoodMonsters;
import kr.fryingpan.FryingPanMod;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.util.Identifier;

/** 식재료 몬스터 그리기 */
final class FoodMonsterRenderer
		extends MobEntityRenderer<FoodMonsterEntity, LivingEntityRenderState, FoodMonsterModel> {
	private final Identifier texture;

	private FoodMonsterRenderer(EntityRendererFactory.Context context, FoodMonsters.Kind kind, EntityModelLayer layer) {
		super(context, new FoodMonsterModel(context.getPart(layer)), kind == FoodMonsters.Kind.PUMPKIN ? 0.9F : 0.4F);
		this.texture = FryingPanMod.id("textures/entity/" + kind.id + ".png");
	}

	static void register() {
		for (FoodMonsters.Kind kind : FoodMonsters.Kind.values()) {
			EntityModelLayer layer = new EntityModelLayer(FryingPanMod.id(kind.id), "main");
			EntityModelLayerRegistry.registerModelLayer(layer, () -> FoodModels.of(kind));
			EntityRendererRegistry.register(FoodMonsters.type(kind),
					context -> new FoodMonsterRenderer(context, kind, layer));
		}
	}

	@Override
	public LivingEntityRenderState createRenderState() {
		return new LivingEntityRenderState();
	}

	@Override
	public Identifier getTexture(LivingEntityRenderState state) {
		return this.texture;
	}
}
