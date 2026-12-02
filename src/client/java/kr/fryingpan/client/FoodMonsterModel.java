package kr.fryingpan.client;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.util.math.MathHelper;

/** 식재료 몬스터 공통 움직임: 다리를 놀리고 몸을 통통 튄다. */
final class FoodMonsterModel extends EntityModel<LivingEntityRenderState> {
	private final ModelPart body;
	private final ModelPart rightLeg;
	private final ModelPart leftLeg;
	private final ModelPart rightArm;
	private final ModelPart leftArm;

	FoodMonsterModel(ModelPart root) {
		super(root);
		this.body = root.getChild("body");
		this.rightLeg = root.getChild("right_leg");
		this.leftLeg = root.getChild("left_leg");
		this.rightArm = root.getChild("right_arm");
		this.leftArm = root.getChild("left_arm");
	}

	@Override
	public void setAngles(LivingEntityRenderState state) {
		super.setAngles(state);
		float amount = Math.min(1.0F, state.limbAmplitudeMultiplier);
		float swing = MathHelper.cos(state.limbFrequency * 0.6662F) * 1.2F * amount;
		float breathe = MathHelper.sin(state.age * 0.15F);
		this.rightLeg.pitch = swing;
		this.leftLeg.pitch = -swing;
		this.rightArm.pitch = -swing * 0.8F;
		this.leftArm.pitch = swing * 0.8F;
		this.rightArm.roll = 0.12F + breathe * 0.08F;
		this.leftArm.roll = -0.12F - breathe * 0.08F;
		float hop = Math.abs(MathHelper.sin(state.limbFrequency * 0.6662F)) * 1.6F * amount;
		this.body.pivotY += breathe * 0.4F - hop;
		this.rightArm.pivotY += breathe * 0.4F - hop;
		this.leftArm.pivotY += breathe * 0.4F - hop;
		this.body.roll = MathHelper.sin(state.limbFrequency * 0.3331F) * 0.12F * amount;
	}
}
