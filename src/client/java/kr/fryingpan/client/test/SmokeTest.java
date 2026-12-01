package kr.fryingpan.client.test;

import java.lang.reflect.Field;

import kr.fryingpan.FryingPanMod;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.util.math.Direction;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.option.Perspective;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntryList;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** 임시 확인용: 실제 클라이언트에서 한 번 실행해 본다. 배포본에는 넣지 않는다. */
public class SmokeTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1280, 720);
		context.runOnClient(client -> {
			client.options.language = "ko_kr";
			client.getLanguageManager().setLanguage("ko_kr");
			client.options.getGuiScale().setValue(2);
			client.options.getViewDistance().setValue(6);
			client.onResolutionChanged();
			client.reloadResources();
		});
		context.waitTicks(40);
		context.waitFor(client -> client.getOverlay() == null, 1200);
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).create()) {
			world.getClientWorld().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("time set noon");
			server.runCommand("weather clear");
			server.runCommand("gamerule doDaylightCycle false");
			server.runCommand("gamerule doMobSpawning false");
			server.runCommand("difficulty normal");

			// 자연 생성된 구조물
			server.runCommand("gamemode spectator @a");
			visit(context, world, World.OVERWORLD, "mad_chef_restaurant", "g_restaurant");
			visit(context, world, World.NETHER, "infernal_furnace", "h_furnace");
		}
	}

	private static void wear(TestServerContext server, String hat) {
		server.runCommand("item replace entity @a armor.head with fryingpan:" + hat);
		server.runCommand("item replace entity @a armor.chest with fryingpan:chef_jacket");
		server.runCommand("item replace entity @a armor.legs with fryingpan:chef_pants");
		server.runCommand("item replace entity @a armor.feet with fryingpan:chef_boots");
	}

	private static void visit(ClientGameTestContext context, TestSingleplayerContext world,
			RegistryKey<World> dimension, String name, String shot) {
		TestServerContext server = world.getServer();
		BlockPos[] found = new BlockPos[1];
		server.runOnServer(s -> {
			ServerWorld level = s.getWorld(dimension);
			var entry = level.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE)
					.getEntry(FryingPanMod.id(name)).orElseThrow();
			var result = level.getChunkManager().getChunkGenerator().locateStructure(
					level, RegistryEntryList.of(entry), BlockPos.ORIGIN, 100, false);
			if (result != null) {
				found[0] = result.getFirst();
			}
		});
		if (found[0] == null) {
			System.out.println("SMOKE locate failed " + name);
			return;
		}
		String in = "execute in " + dimension.getValue() + " run tp @a ";
		server.runCommand(in + found[0].getX() + " 100 " + found[0].getZ());
		context.waitTicks(100);
		// 상자를 찾아 그 위치를 기준으로 찍는다.
		BlockPos[] chest = new BlockPos[1];
		Direction[] facing = new Direction[1];
		server.runOnServer(s -> {
			ServerWorld level = s.getWorld(dimension);
			for (int cx = -2; cx <= 2; cx++) {
				for (int cz = -2; cz <= 2; cz++) {
					level.getChunk((found[0].getX() >> 4) + cx, (found[0].getZ() >> 4) + cz);
				}
			}
			for (BlockPos pos : BlockPos.iterate(found[0].add(-28, 0, -28).withY(25), found[0].add(28, 0, 28).withY(160))) {
				var state = level.getBlockState(pos);
				if (state.isOf(Blocks.CHEST) && level.getBlockEntity(pos) instanceof ChestBlockEntity box
						&& box.getLootTable() != null && box.getLootTable().getValue().getNamespace().equals("fryingpan")) {
					chest[0] = pos.toImmutable();
					facing[0] = state.get(ChestBlock.FACING);
					System.out.println("SMOKE chest " + name + " " + pos.toShortString() + " " + facing[0]);
					return;
				}
			}
			System.out.println("SMOKE no chest " + name + " near " + found[0].toShortString());
		});
		if (chest[0] == null) {
			return;
		}
		BlockPos at = chest[0];
		Direction front = facing[0];
		int far = name.equals("abandoned_kitchen") ? 5 : 8;
		BlockPos stand = at.offset(front, far);
		server.runCommand(in + (stand.getX() + 0.5) + " " + (stand.getY() + 0.4) + " " + (stand.getZ() + 0.5)
				+ " " + front.getOpposite().getPositiveHorizontalDegrees() + " 8");
		context.waitTicks(40);
		context.waitTicks(120);
		context.takeScreenshot(shot + "_inside");
		if (dimension != World.NETHER) {
			BlockPos eye = at.offset(front, 22);
			server.runCommand(in + eye.getX() + " " + (eye.getY() + 15) + " " + eye.getZ()
					+ " " + front.getOpposite().getPositiveHorizontalDegrees() + " 32");
			context.waitTicks(40);
			context.waitTicks(120);
			context.takeScreenshot(shot + "_outside");
		}
	}
}
