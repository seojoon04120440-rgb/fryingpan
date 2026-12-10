package kr.relic.client.render;

import kr.relic.blade.RelicBladeItem;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * '???' 아이템 렌더러. 모델은 {@link RelicBladeGeoModel}, 코어·회로의 빛은 *_glowmask.png (AutoGlowingGeoLayer).
 * 손에 든 위치·크기는 models/item/relic_blade.json 의 display 값.
 */
public class RelicBladeItemRenderer extends GeoItemRenderer<RelicBladeItem> {
	public RelicBladeItemRenderer() {
		super(new RelicBladeGeoModel());
		addRenderLayer(new AutoGlowingGeoLayer<>(this));
	}
}
