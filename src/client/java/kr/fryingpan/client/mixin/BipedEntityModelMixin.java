package kr.fryingpan.client.mixin;

import kr.fryingpan.client.KitchenMotionClient;
import kr.fryingpan.FryingPanMod;
import kr.fryingpan.KitchenWeapons;
import kr.fryingpan.client.ChainsawClient;
import kr.fryingpan.client.CleaverAnimations;
import kr.fryingpan.client.FridgeClient;
import kr.fryingpan.client.GloveAnimations;
import kr.fryingpan.client.EspressoClient;
import kr.fryingpan.client.LadleClient;
import kr.fryingpan.client.WaffleClient;
import kr.fryingpan.client.NoodleClient;
import kr.fryingpan.client.BasketClient;
import kr.fryingpan.client.CarverClient;
import kr.fryingpan.client.BreadClient;
import kr.fryingpan.client.SkewerClient;
import kr.fryingpan.client.PurgatoryClient;
import kr.fryingpan.client.GluttonyClient;
import kr.fryingpan.client.HarvestClient;
import kr.fryingpan.client.EclipseClient;
import kr.fryingpan.client.RevolveClient;
import kr.fryingpan.client.TwinClient;
import kr.fryingpan.client.HourglassClient;
import kr.fryingpan.client.PressureClient;
import kr.fryingpan.client.HammerClient;
import kr.fryingpan.client.HexDollClient;
import kr.fryingpan.client.InductionClient;
import kr.fryingpan.client.IronWokClient;
import kr.fryingpan.client.MicrowaveClient;
import kr.fryingpan.client.GraterClient;
import kr.fryingpan.client.MeatHookClient;
import kr.fryingpan.client.PizzaClient;
import kr.fryingpan.client.KnifeClient;
import kr.fryingpan.client.SauceClient;
import kr.fryingpan.client.ShearClient;
import kr.fryingpan.client.ToasterClient;
import kr.fryingpan.client.WheelClient;
import kr.fryingpan.client.WokClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 3인칭: playerAnimator 모션이 재생되는 동안 바닐라 팔 동작이 섞이지 않게 한다. */
@Mixin(BipedEntityModel.class)
public abstract class BipedEntityModelMixin {
	@Shadow
	@Final
	public ModelPart rightArm;

	@Shadow
	@Final
	public ModelPart leftArm;

	@Inject(method = "animateArms", at = @At("HEAD"), cancellable = true)
	private void fryingpan$slam(BipedEntityRenderState state, float animationProgress, CallbackInfo ci) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || !(state instanceof PlayerEntityRenderState playerState)
				|| !(client.world.getEntityById(playerState.id) instanceof PlayerEntity player)
				|| !KitchenWeapons.isWeapon(player.getMainHandStack())) {
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.RUBBER_GLOVES)) {
			// 복싱 자세는 playerAnimator 가 만든다. 바닐라 휘두르기가 섞이지 않게 막는다.
			if (GloveAnimations.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.CHINESE_CLEAVER)) {
			if (CleaverAnimations.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.INDUCTION)) {
			if (InductionClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.SAUCE_BOTTLES)) {
			if (SauceClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.KITCHEN_SHEARS)) {
			if (ShearClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.CHEESE_GRATER)) {
			if (GraterClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.MEAT_HOOK)) {
			if (MeatHookClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.PIZZA_CUTTER)) {
			if (PizzaClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.KNIFE_BLOCK)) {
			if (KnifeClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.WOK_BURNER)) {
			if (WokClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.PIZZA_WHEEL)) {
			if (WheelClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.CAST_IRON_WOK)) {
			if (IronWokClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.ESPRESSO_MACHINE)) {
			if (EspressoClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.PURGATORY_CLEAVER)) {
			if (PurgatoryClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.GLUTTONY_SILVERWARE)) {
			if (GluttonyClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.HOURGLASS_RUIN)) {
			if (HourglassClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.BANQUET_HARVESTER)) {
			if (HarvestClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.TWIN_CARVERS)) {
			if (TwinClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.ECLIPSE_CLEAVER)) {
			if (EclipseClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.REVOLVING_SCYTHE)) {
			if (RevolveClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.FRY_BASKET)) {
			if (BasketClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.CHEF_CARVER)) {
			if (CarverClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.BREAD_KNIFE)) {
			if (BreadClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.ROTISSERIE_SKEWER)) {
			if (SkewerClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.NOODLE_MAKER)) {
			if (NoodleClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.WAFFLE_IRON)) {
			if (WaffleClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.BONE_LADLE)) {
			if (LadleClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.PRESSURE_COOKER)) {
			if (PressureClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.ELECTRIC_CHAINSAW)) {
			if (ChainsawClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.REFRIGERATOR)) {
			if (FridgeClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.HEX_DOLL)) {
			if (HexDollClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.MICROWAVE_CANNON)) {
			if (MicrowaveClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.TOASTER_LAUNCHER)) {
			if (ToasterClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		if (player.getMainHandStack().isOf(FryingPanMod.MEAT_TENDERIZER)) {
			if (HammerClient.isPosing(player)) {
				ci.cancel();
			}
			return;
		}
		// 프라이팬·밀대·토치·핸드믹서·집게: 모션이 재생 중이면 바닐라 휘두르기를 막는다.
		if (KitchenMotionClient.isPosing(player)) {
			ci.cancel();
		}
	}
}
