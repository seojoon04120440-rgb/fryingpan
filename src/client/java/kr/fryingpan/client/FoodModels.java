package kr.fryingpan.client;

import kr.fryingpan.FoodMonsters;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;

/** 식재료 몬스터의 상자 모델 (텍스처와 함께 자동 생성) */
final class FoodModels {
	private FoodModels() {
	}

	static TexturedModelData of(FoodMonsters.Kind kind) {
		return switch (kind) {
			case TOMATO -> angryTomato();
			case CHILI -> chiliPepper();
			case ONION -> onionSoldier();
			case BROCCOLI -> broccoliBrute();
			case PUMPKIN -> pumpkinKing();
		};
	}

	private static TexturedModelData angryTomato() {
		ModelData data = new ModelData();
		ModelPartData root = data.getRoot();
		root.addChild("body", ModelPartBuilder.create()
				.uv(0, 0).cuboid(-6.0F, -12.0F, -6.0F, 12F, 9F, 12F)
				.uv(48, 0).cuboid(-5.0F, -13.0F, -5.0F, 10F, 11F, 10F)
				.uv(48, 21).cuboid(-7.0F, -10.0F, -4.5F, 14F, 6F, 9F)
				.uv(0, 21).cuboid(-5.0F, -10.0F, -7.0F, 10F, 6F, 14F)
				.uv(24, 41).cuboid(-1.0F, -16.0F, -1.0F, 2F, 3F, 2F)
				.uv(32, 41).cuboid(-4.5F, -14.0F, -1.5F, 9F, 1F, 3F)
				.uv(94, 21).cuboid(-1.5F, -14.0F, -4.5F, 3F, 1F, 9F),
				ModelTransform.pivot(0.0F, 24.0F, 0.0F));
		root.addChild("right_leg", ModelPartBuilder.create()
				.uv(0, 41).cuboid(-1.5F, 0F, -1.5F, 3F, 3F, 3F),
				ModelTransform.pivot(-2.5F, 21F, 0.0F));
		root.addChild("left_leg", ModelPartBuilder.create()
				.uv(12, 41).cuboid(-1.5F, 0F, -1.5F, 3F, 3F, 3F),
				ModelTransform.pivot(2.5F, 21F, 0.0F));
		root.addChild("right_arm", ModelPartBuilder.create(), ModelTransform.NONE);
		root.addChild("left_arm", ModelPartBuilder.create(), ModelTransform.NONE);
		return TexturedModelData.of(data, 128, 64);
	}

	private static TexturedModelData chiliPepper() {
		ModelData data = new ModelData();
		ModelPartData root = data.getRoot();
		root.addChild("body", ModelPartBuilder.create()
				.uv(32, 16).cuboid(-1.0F, -6.0F, -2.0F, 4F, 3F, 4F)
				.uv(32, 0).cuboid(-3.0F, -11.0F, -3.0F, 6F, 5F, 6F)
				.uv(0, 0).cuboid(-4.0F, -19.0F, -4.0F, 8F, 8F, 8F)
				.uv(8, 16).cuboid(-3.0F, -21.0F, -3.0F, 6F, 2F, 6F)
				.uv(0, 25).cuboid(0.0F, -24.0F, -1.0F, 2F, 3F, 2F),
				ModelTransform.pivot(0.0F, 24.0F, 0.0F));
		root.addChild("right_leg", ModelPartBuilder.create()
				.uv(48, 16).cuboid(-1.0F, 0F, -1.0F, 2F, 4F, 2F),
				ModelTransform.pivot(-2.0F, 20F, 0.0F));
		root.addChild("left_leg", ModelPartBuilder.create()
				.uv(56, 16).cuboid(-1.0F, 0F, -1.0F, 2F, 4F, 2F),
				ModelTransform.pivot(2.0F, 20F, 0.0F));
		root.addChild("right_arm", ModelPartBuilder.create()
				.uv(56, 0).cuboid(-1.0F, 0F, -1.0F, 2F, 7F, 2F),
				ModelTransform.pivot(-5.0F, 9F, 0.0F));
		root.addChild("left_arm", ModelPartBuilder.create()
				.uv(0, 16).cuboid(-1.0F, 0F, -1.0F, 2F, 7F, 2F),
				ModelTransform.pivot(5.0F, 9F, 0.0F));
		return TexturedModelData.of(data, 64, 64);
	}

	private static TexturedModelData onionSoldier() {
		ModelData data = new ModelData();
		ModelPartData root = data.getRoot();
		root.addChild("body", ModelPartBuilder.create()
				.uv(0, 0).cuboid(-6.0F, -14.0F, -6.0F, 12F, 10F, 12F)
				.uv(0, 22).cuboid(-7.0F, -12.0F, -7.0F, 14F, 6F, 14F)
				.uv(0, 42).cuboid(-4.0F, -17.0F, -4.0F, 8F, 3F, 8F)
				.uv(22, 53).cuboid(-2.0F, -19.0F, -2.0F, 4F, 2F, 4F)
				.uv(12, 53).cuboid(-1.5F, -25.0F, -0.5F, 1F, 6F, 1F)
				.uv(38, 53).cuboid(0.0F, -23.0F, 0.5F, 2F, 4F, 1F)
				.uv(16, 53).cuboid(-0.5F, -24.0F, -2.0F, 1F, 5F, 2F),
				ModelTransform.pivot(0.0F, 24.0F, 0.0F));
		root.addChild("right_leg", ModelPartBuilder.create()
				.uv(48, 42).cuboid(-1.5F, 0F, -1.5F, 3F, 4F, 3F),
				ModelTransform.pivot(-2.5F, 20F, 0.0F));
		root.addChild("left_leg", ModelPartBuilder.create()
				.uv(0, 53).cuboid(-1.5F, 0F, -1.5F, 3F, 4F, 3F),
				ModelTransform.pivot(2.5F, 20F, 0.0F));
		root.addChild("right_arm", ModelPartBuilder.create()
				.uv(32, 42).cuboid(-1.0F, 0F, -1.0F, 2F, 7F, 2F),
				ModelTransform.pivot(-8.0F, 11F, 0.0F));
		root.addChild("left_arm", ModelPartBuilder.create()
				.uv(40, 42).cuboid(-1.0F, 0F, -1.0F, 2F, 7F, 2F),
				ModelTransform.pivot(8.0F, 11F, 0.0F));
		return TexturedModelData.of(data, 64, 64);
	}

	private static TexturedModelData broccoliBrute() {
		ModelData data = new ModelData();
		ModelPartData root = data.getRoot();
		root.addChild("body", ModelPartBuilder.create()
				.uv(66, 0).cuboid(-5.0F, -20.0F, -4.0F, 10F, 12F, 8F)
				.uv(0, 0).cuboid(-9.0F, -28.0F, -7.5F, 18F, 8F, 15F)
				.uv(76, 23).cuboid(-5.0F, -33.0F, -5.0F, 10F, 5F, 10F)
				.uv(16, 23).cuboid(-12.5F, -30.0F, -3.0F, 7F, 8F, 8F)
				.uv(46, 23).cuboid(5.5F, -30.0F, -5.0F, 7F, 8F, 8F)
				.uv(0, 41).cuboid(-4.5F, -30.0F, 4.0F, 9F, 9F, 6F),
				ModelTransform.pivot(0.0F, 24.0F, 0.0F));
		root.addChild("right_leg", ModelPartBuilder.create()
				.uv(30, 41).cuboid(-2.0F, 0F, -2.0F, 4F, 8F, 4F),
				ModelTransform.pivot(-3.0F, 16F, 0.0F));
		root.addChild("left_leg", ModelPartBuilder.create()
				.uv(46, 41).cuboid(-2.0F, 0F, -2.0F, 4F, 8F, 4F),
				ModelTransform.pivot(3.0F, 16F, 0.0F));
		root.addChild("right_arm", ModelPartBuilder.create()
				.uv(102, 0).cuboid(-2.0F, 0F, -2.0F, 4F, 14F, 4F),
				ModelTransform.pivot(-7.0F, 4F, 0.0F));
		root.addChild("left_arm", ModelPartBuilder.create()
				.uv(0, 23).cuboid(-2.0F, 0F, -2.0F, 4F, 14F, 4F),
				ModelTransform.pivot(7.0F, 4F, 0.0F));
		return TexturedModelData.of(data, 128, 64);
	}

	private static TexturedModelData pumpkinKing() {
		ModelData data = new ModelData();
		ModelPartData root = data.getRoot();
		root.addChild("body", ModelPartBuilder.create()
				.uv(0, 0).cuboid(-11.0F, -24.0F, -10.0F, 22F, 18F, 20F)
				.uv(0, 76).cuboid(-13.0F, -22.0F, -7.0F, 26F, 14F, 14F)
				.uv(0, 38).cuboid(-8.0F, -22.0F, -12.0F, 16F, 14F, 24F)
				.uv(96, 104).cuboid(-2.0F, -29.0F, -2.0F, 4F, 5F, 4F)
				.uv(24, 116).cuboid(-6.0F, -26.0F, -7.0F, 12F, 2F, 2F)
				.uv(52, 116).cuboid(-6.0F, -26.0F, 5.0F, 12F, 2F, 2F)
				.uv(48, 104).cuboid(-6.0F, -26.0F, -5.0F, 2F, 2F, 10F)
				.uv(72, 104).cuboid(4.0F, -26.0F, -5.0F, 2F, 2F, 10F)
				.uv(120, 104).cuboid(-6.0F, -29.0F, -7.0F, 2F, 3F, 2F)
				.uv(0, 116).cuboid(4.0F, -29.0F, -7.0F, 2F, 3F, 2F)
				.uv(8, 116).cuboid(-6.0F, -29.0F, 5.0F, 2F, 3F, 2F)
				.uv(16, 116).cuboid(4.0F, -29.0F, 5.0F, 2F, 3F, 2F)
				.uv(112, 104).cuboid(-1.0F, -30.0F, -7.0F, 2F, 4F, 2F),
				ModelTransform.pivot(0.0F, 24.0F, 0.0F));
		root.addChild("right_leg", ModelPartBuilder.create()
				.uv(0, 104).cuboid(-3.0F, 0F, -3.0F, 6F, 6F, 6F),
				ModelTransform.pivot(-6.0F, 18F, 0.0F));
		root.addChild("left_leg", ModelPartBuilder.create()
				.uv(24, 104).cuboid(-3.0F, 0F, -3.0F, 6F, 6F, 6F),
				ModelTransform.pivot(6.0F, 18F, 0.0F));
		root.addChild("right_arm", ModelPartBuilder.create()
				.uv(80, 76).cuboid(-2.5F, 0F, -2.5F, 5F, 15F, 5F),
				ModelTransform.pivot(-15.5F, 4F, 0.0F));
		root.addChild("left_arm", ModelPartBuilder.create()
				.uv(100, 76).cuboid(-2.5F, 0F, -2.5F, 5F, 15F, 5F),
				ModelTransform.pivot(15.5F, 4F, 0.0F));
		return TexturedModelData.of(data, 128, 128);
	}
}
