package kr.relic.client.render;

import org.jetbrains.annotations.Nullable;

import kr.relic.blade.RelicBladeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;

/** '???' 아이템 GeckoLib 모델: 그리는 순간의 아이템 단계로 모델·텍스처를 고른다 ({@link BladeModels}) */
public class RelicBladeGeoModel extends GeoModel<RelicBladeItem> {
	@Override
	public Identifier getModelResource(RelicBladeItem animatable, @Nullable GeoRenderer<RelicBladeItem> renderer) {
		return BladeModels.geo(BladeModels.modelKey(stackOf(renderer)));
	}

	@Override
	public Identifier getTextureResource(RelicBladeItem animatable, @Nullable GeoRenderer<RelicBladeItem> renderer) {
		return BladeModels.texture(BladeModels.modelKey(stackOf(renderer)));
	}

	@Override
	public Identifier getAnimationResource(RelicBladeItem animatable) {
		return BladeModels.ANIMATION;
	}

	@Nullable
	private static ItemStack stackOf(@Nullable GeoRenderer<RelicBladeItem> renderer) {
		return renderer instanceof GeoItemRenderer<?> itemRenderer ? itemRenderer.getCurrentItemStack() : null;
	}
}
