package com.kinetic_ripper.test;

import com.kinetic_ripper.KineticRipperMod;
import com.kinetic_ripper.combat.RipperCombat;
import com.kinetic_ripper.item.RipperState;
import com.kinetic_ripper.registry.ModItems;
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
public class RipperGameTest implements FabricGameTest {
	private static ServerPlayerEntity player(TestContext context, float rpm, float pitch) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				context.setBlockState(new BlockPos(x, 0, z), Blocks.STONE);
			}
		}
		ServerPlayerEntity player = context.createMockCreativeServerPlayerInWorld();
		Vec3d at = context.getAbsolute(new Vec3d(4, 1, 2));
		player.refreshPositionAndAngles(at.x, at.y, at.z, 0f, pitch);
		ItemStack stack = new ItemStack(ModItems.KINETIC_RIPPER);
		RipperState state = new RipperState();
		state.rpm = rpm;
		state.lastActive = context.getWorld().getTime();
		state.write(stack);
		player.setStackInHand(Hand.MAIN_HAND, stack);
		return player;
	}

	private static MobEntity husk(TestContext context, double x, double z) {
		MobEntity mob = context.spawnMob(EntityType.HUSK, new Vec3d(x, 1, z));
		mob.setAiDisabled(true);
		return mob;
	}

	private static boolean hurt(MobEntity mob) {
		return mob.getHealth() < mob.getMaxHealth();
	}

	private static RipperState state(ServerPlayerEntity player) {
		return RipperState.read(player.getMainHandStack());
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

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sweep")
	public void sweepHitsManyButNotFar(TestContext context) {
		ServerPlayerEntity player = player(context, 0, 0);
		MobEntity front = husk(context, 4, 4.5), left = husk(context, 6, 3.5), right = husk(context, 2, 3.5), behind = husk(context, 4, 0.8), far = husk(context, 4, 7.6);
		RipperCombat.comboAttack(player);
		check(context, player, hurt(front) && hurt(left) && hurt(right), "arc targets should be hurt");
		check(context, player, hurt(behind), "adjacent target behind should be hurt");
		check(context, player, !hurt(far), "far target should be safe");
		check(context, player, state(player).combo == 1 && state(player).rpm > 0, "combo and rpm should advance");
		finish(context, player);
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "chain", tickLimit = 80)
	public void chainReachesFinisher(TestContext context) {
		ServerPlayerEntity player = player(context, 0, 0);
		MobEntity target = context.spawnMob(EntityType.IRON_GOLEM, new Vec3d(4, 1, 5));
		target.setAiDisabled(true);
		MobEntity mob = husk(context, 4, 4);
		RipperCombat.comboAttack(player);
		context.waitAndRun(9, () -> RipperCombat.comboAttack(player));
		context.waitAndRun(10, () -> check(context, player, state(player).combo == 2, "second hit should lead to finisher"));
		context.waitAndRun(19, () -> RipperCombat.comboAttack(player));
		context.waitAndRun(26, () -> {
			check(context, player, state(player).combo == 0, "chain should wrap around");
			check(context, player, mob.isDead(), "husk should die within the full chain");
			check(context, player, !hurt(target), "golem should be protected");
			finish(context, player);
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "vent")
	public void ventResetsHeat(TestContext context) {
		ServerPlayerEntity player = player(context, 98, 0);
		husk(context, 4, 4);
		RipperCombat.comboAttack(player);
		check(context, player, state(player).rpm == 60f, "vent should reset rpm to 60 but was " + state(player).rpm);
		check(context, player, !player.getMainHandStack().isDamageable(), "ripper must not take damage");
		finish(context, player);
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "overdrive", tickLimit = 80)
	public void overdriveBurnsAndSpendsRpm(TestContext context) {
		ServerPlayerEntity player = player(context, 60, 0);
		MobEntity mob = husk(context, 4, 5);
		RipperCombat.startOverdrive(player);
		context.waitAndRun(6, () -> check(context, player, hurt(mob) && mob.isOnFire(), "overdrive should burn and hurt"));
		context.waitAndRun(35, () -> {
			check(context, player, Math.abs(state(player).rpm - 20f) < 3f, "overdrive should spend 40 rpm, left " + state(player).rpm);
			finish(context, player);
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hook", tickLimit = 100)
	public void hookLatchesThenDives(TestContext context) {
		// 바닥을 겨눠 바로 걸리게 한다
		ServerPlayerEntity player = player(context, 0, 40);
		RipperCombat.fireHook(player);
		check(context, player, state(player).hookActive, "hook state should be stored on the stack");
		MobEntity[] mob = new MobEntity[1];
		context.waitAndRun(5, () -> {
			check(context, player, RipperCombat.hasHook(player) && state(player).anchor != null, "hook should latch to the floor");
			mob[0] = husk(context, 6.5, 4.5);
			RipperCombat.comboAttack(player);
			check(context, player, !RipperCombat.hasHook(player), "attack should release the hook");
		});
		context.waitAndRun(40, () -> {
			check(context, player, hurt(mob[0]), "dive should end in a shockwave");
			finish(context, player);
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "recipe")
	public void fallbackRecipeWithoutCreate(TestContext context) {
		var recipes = context.getWorld().getServer().getRecipeManager();
		context.assertTrue(recipes.get(KineticRipperMod.id("kinetic_ripper_fallback")).isPresent(), "fallback recipe missing");
		context.assertTrue(recipes.get(KineticRipperMod.id("kinetic_ripper_mechanical_crafting")).isEmpty(), "create recipe should be skipped");
		context.complete();
	}
}
