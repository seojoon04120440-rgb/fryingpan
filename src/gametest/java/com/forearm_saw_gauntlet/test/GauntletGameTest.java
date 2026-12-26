package com.forearm_saw_gauntlet.test;

import com.forearm_saw_gauntlet.ForearmSawGauntletMod;
import com.forearm_saw_gauntlet.combat.GauntletCombat;
import com.forearm_saw_gauntlet.item.ForearmSawGauntletItem;
import com.forearm_saw_gauntlet.item.GauntletPhase;
import com.forearm_saw_gauntlet.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** 서버 자동 테스트. 배포 jar 에는 들어가지 않는다. */
public class GauntletGameTest implements FabricGameTest {
	private static ServerPlayerEntity player(TestContext context) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				context.setBlockState(new BlockPos(x, 0, z), Blocks.STONE);
			}
		}
		ServerPlayerEntity player = context.createMockCreativeServerPlayerInWorld();
		Vec3d at = context.getAbsolute(new Vec3d(4, 1, 2.5));
		player.refreshPositionAndAngles(at.x, at.y, at.z, 0f, 0f);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.GAUNTLET));
		return player;
	}

	private static MobEntity husk(TestContext context, double x, double z) {
		MobEntity mob = context.spawnMob(EntityType.HUSK, new Vec3d(x, 1, z));
		mob.setAiDisabled(true);
		return mob;
	}

	private static float lost(MobEntity mob) {
		return mob.getMaxHealth() - mob.getHealth();
	}

	private static void check(TestContext context, ServerPlayerEntity player, boolean ok, String message) {
		if (!ok) {
			player.getServer().getPlayerManager().remove(player);
		}
		context.assertTrue(ok, message);
	}

	private static void finish(TestContext context, ServerPlayerEntity player) {
		player.getServer().getPlayerManager().remove(player);
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "dash")
	public void deployDashPierces(TestContext context) {
		ServerPlayerEntity player = player(context);
		MobEntity near = husk(context, 4, 4.0), next = husk(context, 4.7, 4.2), far = husk(context, 4, 7.6);
		GauntletCombat.deployDash(player);
		check(context, player, GauntletCombat.phase(player) == GauntletPhase.DEPLOYED, "should deploy");
		check(context, player, ForearmSawGauntletItem.isDeployed(player.getMainHandStack()), "model predicate value should be set");
		context.waitAndRun(4, () -> {
			check(context, player, lost(near) > 0 && lost(next) > 0, "dash should pierce every target in the lane");
			check(context, player, lost(far) == 0, "far target should be safe");
			finish(context, player);
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "swing", tickLimit = 80)
	public void swingSweepsBothSides(TestContext context) {
		ServerPlayerEntity player = player(context);
		GauntletCombat.swing(player, GauntletCombat.RIGHT);
		MobEntity[] mobs = new MobEntity[4];
		context.waitAndRun(1, () -> GauntletCombat.deployDash(player));
		context.waitAndRun(12, () -> {
			mobs[0] = husk(context, 4, 5.4);
			mobs[1] = husk(context, 6.6, 3.2);
			mobs[2] = husk(context, 1.4, 3.2);
			mobs[3] = context.spawnMob(EntityType.VILLAGER, new Vec3d(4.9, 1, 4.6));
			mobs[3].setAiDisabled(true);
			GauntletCombat.swing(player, GauntletCombat.RIGHT);
		});
		context.waitAndRun(24, () -> {
			check(context, player, lost(mobs[1]) > 0 && lost(mobs[2]) > 0, "both sides of the arc should be hurt");
			check(context, player, lost(mobs[0]) > lost(mobs[2]) * 0.99f && lost(mobs[0]) > 6, "front target should be hit twice, lost " + lost(mobs[0]));
			check(context, player, lost(mobs[3]) == 0, "villager should be protected");
			finish(context, player);
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "overload", tickLimit = 160)
	public void overloadBlastsThenCoolsDown(TestContext context) {
		ServerPlayerEntity player = player(context);
		MobEntity[] mob = new MobEntity[1];
		GauntletCombat.overload(player);
		check(context, player, GauntletCombat.phase(player) == GauntletPhase.RETRACTED, "cannot overload while folded");
		GauntletCombat.deployDash(player);
		context.waitAndRun(10, () -> {
			mob[0] = husk(context, 1, 6);
			GauntletCombat.overload(player);
		});
		context.waitAndRun(16, () -> check(context, player, lost(mob[0]) == 0, "blast should wait for the wind-up"));
		context.waitAndRun(30, () -> {
			check(context, player, lost(mob[0]) > 8, "blast should hurt, lost " + lost(mob[0]));
			check(context, player, GauntletCombat.phase(player) == GauntletPhase.RETRACTED && !ForearmSawGauntletItem.isDeployed(player.getMainHandStack()), "should fold by itself");
			GauntletCombat.deployDash(player);
			check(context, player, GauntletCombat.phase(player) == GauntletPhase.RETRACTED && GauntletCombat.cooldown(player) > 0, "cooldown should block");
		});
		context.waitAndRun(112, () -> {
			GauntletCombat.deployDash(player);
			check(context, player, GauntletCombat.phase(player) == GauntletPhase.DEPLOYED, "should deploy again after 4 seconds");
			check(context, player, !player.getMainHandStack().isDamageable(), "must not take damage");
			finish(context, player);
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hold", tickLimit = 220)
	public void holdRunsOut(TestContext context) {
		ServerPlayerEntity player = player(context);
		GauntletCombat.deployDash(player);
		context.waitAndRun(150, () -> check(context, player, GauntletCombat.phase(player) == GauntletPhase.DEPLOYED, "should stay open for 8 seconds"));
		context.waitAndRun(165, () -> {
			check(context, player, GauntletCombat.phase(player) == GauntletPhase.RETRACTED, "should fold when time runs out");
			finish(context, player);
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "recipe")
	public void recipesFollowCreate(TestContext context) {
		boolean create = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("create");
		var recipes = context.getWorld().getServer().getRecipeManager();
		context.assertTrue(recipes.get(ForearmSawGauntletMod.id("forearm_saw_gauntlet_fallback")).isPresent() != create, "fallback recipe should exist only without Create");
		context.assertTrue(recipes.get(ForearmSawGauntletMod.id("forearm_saw_gauntlet_mechanical_crafting")).isPresent() == create, "Create recipe should exist only with Create");
		context.complete();
	}
}
