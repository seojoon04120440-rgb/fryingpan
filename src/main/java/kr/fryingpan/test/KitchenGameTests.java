package kr.fryingpan.test;

import kr.fryingpan.FryingPanMod;
import kr.fryingpan.KitchenTestHooks;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.CowEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

/** ./gradlew runGametest 로 실제 서버에서 확인하는 자동 테스트 */
public class KitchenGameTests implements FabricGameTest {
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "shield")
	public void panShieldBlocksOnlyFrontAttacks(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 3.5, 0.0F);
		PlayerEntity front = player(context, 3.5, 5.5, 180.0F);
		PlayerEntity back = player(context, 3.5, 1.5, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.FRYING_PAN));
		player.getMainHandStack().use(world, player, Hand.MAIN_HAND);
		context.assertTrue(player.isUsingItem(), "right click should raise the pan");

		float health = player.getHealth();
		player.damage(world, world.getDamageSources().playerAttack(front), 6.0F);
		context.assertTrue(player.getHealth() == health, "front attack should be blocked");

		player.timeUntilRegen = 0;
		player.damage(world, world.getDamageSources().playerAttack(back), 4.0F);
		context.assertTrue(player.getHealth() < health, "attack from behind should hurt");

		health = player.getHealth();
		player.timeUntilRegen = 0;
		player.stopUsingItem();
		player.damage(world, world.getDamageSources().playerAttack(front), 4.0F);
		context.assertTrue(player.getHealth() < health, "lowered pan should not block");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "roll", tickLimit = 60)
	public void giantRollHitsSeveralTargets(TestContext context) {
		floor(context);
		PlayerEntity player = player(context, 3.5, 0.5, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.ROLLING_PIN));
		CowEntity left = cow(context, 2.5F, 3.5F);
		CowEntity right = cow(context, 4.5F, 4.5F);
		KitchenTestHooks.roll(player);
		context.assertTrue(KitchenTestHooks.giantPins(context.getWorld()) > 0, "giant pin should appear");
		context.waitAndRun(30, () -> {
			context.assertTrue(left.getHealth() < left.getMaxHealth(), "left cow should be hit");
			context.assertTrue(right.getHealth() < right.getMaxHealth(), "right cow should be hit");
			context.assertTrue(left.isAlive() && right.isAlive(), "roll damage should be low");
			context.assertTrue(KitchenTestHooks.giantPins(context.getWorld()) == 0, "giant pin should be removed");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "press", tickLimit = 60)
	public void pressDamagesAndSlows(TestContext context) {
		floor(context);
		PlayerEntity player = player(context, 3.5, 0.5, 0.0F);
		player.setPitch(28.0F); // 약 3블록 앞 바닥을 조준
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.ROLLING_PIN));
		CowEntity cow = cow(context, 3.5F, 4.0F);
		KitchenTestHooks.press(player);
		context.waitAndRun(35, () -> {
			context.assertTrue(!cow.isAlive() || cow.hasStatusEffect(StatusEffects.SLOWNESS), "press should flatten the cow");
			context.assertTrue(KitchenTestHooks.giantPins(context.getWorld()) == 0, "giant pin should be removed");
			context.complete();
		});
	}

	private static PlayerEntity player(TestContext context, double x, double z, float yaw) {
		PlayerEntity player = context.createMockPlayer(GameMode.SURVIVAL);
		Vec3d pos = context.getAbsolute(new Vec3d(x, 2.0, z));
		player.refreshPositionAndAngles(pos.x, pos.y, pos.z, yaw, 0.0F);
		player.setHeadYaw(yaw);
		return player;
	}

	private static CowEntity cow(TestContext context, float x, float z) {
		CowEntity cow = context.spawnEntity(EntityType.COW, x, 2.0F, z);
		cow.setAiDisabled(true);
		return cow;
	}

	private static void floor(TestContext context) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				context.setBlockState(x, 1, z, Blocks.STONE);
			}
		}
	}
}
