package kr.fryingpan.client.test;

import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.Map;

import kr.fryingpan.FryingPanMod;
import kr.fryingpan.KitchenMaterials;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.option.Perspective;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntryList;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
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

			// 자연 생성 확인: 광석 개수
			server.runOnServer(s -> count(s.getOverworld(), -64, 80, Map.of(
					"chrome", new Block[] {KitchenMaterials.CHROME_ORE, KitchenMaterials.DEEPSLATE_CHROME_ORE},
					"coal", new Block[] {Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE},
					"diamond", new Block[] {Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE})));
			server.runOnServer(s -> count(s.getWorld(World.NETHER), 0, 127, Map.of(
					"ember", new Block[] {KitchenMaterials.EMBERSTONE_ORE},
					"quartz", new Block[] {Blocks.NETHER_QUARTZ_ORE})));

			// 평평한 무대
			server.runCommand("gamemode creative @a");
			server.runCommand("tp @a 0 200 0 0 12");
			server.runCommand("fill -14 199 -8 14 199 18 smooth_stone");
			server.runCommand("tp @a 0.5 200 0.5 0 12");
			context.waitTicks(40);
			world.getClientWorld().waitForChunksRender();

			String[] blocks = {"chrome_ore", "deepslate_chrome_ore", "emberstone_ore"};
			for (int i = 0; i < blocks.length; i++) {
				server.runCommand("setblock " + (1 - i) + " 200 3 fryingpan:" + blocks[i]);
				server.runCommand("setblock " + (1 - i) + " 201 3 fryingpan:" + blocks[i]);
			}
			context.waitTicks(10);
			context.takeScreenshot("a_ores");
			server.runCommand("fill -3 200 3 3 202 3 air");

			// 방어구
			wear(server, "chef_hat");
			context.runOnClient(client -> client.options.setPerspective(Perspective.THIRD_PERSON_FRONT));
			server.runCommand("tp @a 0.5 200 0.5 0 5");
			context.waitTicks(20);
			context.takeScreenshot("b_armor_front");
			wear(server, "master_chef_hat");
			context.runOnClient(client -> client.options.setPerspective(Perspective.THIRD_PERSON_BACK));
			context.waitTicks(10);
			context.takeScreenshot("b_armor_back_master");
			context.runOnClient(client -> client.options.setPerspective(Perspective.FIRST_PERSON));

			// 보스 모습과 보스바
			server.runCommand("tp @a 0.5 200 0.5 0 2");
			server.runCommand("summon fryingpan:mad_chef 0.5 200 4.0 {Rotation:[180f,0f]}");
			context.waitTicks(8);
			context.takeScreenshot("c_boss");
			server.runCommand("gamemode survival @a");
			server.runCommand("effect give @a resistance infinite 4 true");
			server.runCommand("tp @a 0.5 200 -3.5 0 15");
			for (int i = 0; i < 6; i++) {
				context.waitTicks(i == 0 ? 50 : 22);
				context.takeScreenshot("c_boss_fight" + i);
			}
			server.runCommand("data merge entity @e[type=fryingpan:mad_chef,limit=1] {Health:150f}");
			context.waitTicks(30);
			context.takeScreenshot("c_boss_phase2");
			server.runCommand("kill @e[type=!player]");
			context.waitTicks(30);

			// 시너지: 프라이팬으로 기름, 토치로 점화
			server.runCommand("tp @a 0.5 200 0.5 0 25");
			for (String x : new String[] {"0.5", "2.0"}) {
				server.runCommand("summon cow " + x + " 200 3.0 {NoAI:1b,Silent:1b,Health:500f,"
						+ "attributes:[{id:\"max_health\",base:500}]}");
			}
			server.runCommand("item replace entity @a weapon.mainhand with fryingpan:frying_pan");
			context.waitTicks(15);
			context.getInput().pressKey(options -> options.attackKey);
			context.waitTicks(20);
			context.takeScreenshot("d_oiled");
			server.runCommand("item replace entity @a weapon.mainhand with fryingpan:culinary_torch");
			context.waitTicks(15);
			context.getInput().pressKey(options -> options.attackKey);
			context.waitTicks(4);
			context.takeScreenshot("d_grease_fire");
			server.runCommand("kill @e[type=!player]");

			// 크리에이티브 탭
			server.runCommand("clear @a");
			server.runCommand("gamemode creative @a");
			context.waitTicks(10);
			context.runOnClient(client -> {
				try {
					Field field = CreativeInventoryScreen.class.getDeclaredField("selectedTab");
					field.setAccessible(true);
					field.set(null, Registries.ITEM_GROUP.get(FryingPanMod.KITCHEN_GROUP));
				} catch (ReflectiveOperationException e) {
					throw new IllegalStateException(e);
				}
			});
			context.getInput().pressKey(options -> options.inventoryKey);
			context.waitTicks(10);
			context.takeScreenshot("e_tab");
			context.runOnClient(client -> client.setScreen(null));

			// 자연 생성된 구조물
			server.runCommand("gamemode spectator @a");
			visit(context, world, World.OVERWORLD, "abandoned_kitchen", "f_kitchen");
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

	private static void count(ServerWorld world, int minY, int maxY, Map<String, Block[]> kinds) {
		Map<String, Integer> found = new LinkedHashMap<>();
		BlockPos.Mutable pos = new BlockPos.Mutable();
		for (int cx = 20; cx < 26; cx++) {
			for (int cz = 20; cz < 26; cz++) {
				world.getChunk(cx, cz);
				for (int x = 0; x < 16; x++) {
					for (int z = 0; z < 16; z++) {
						for (int y = minY; y <= maxY; y++) {
							Block block = world.getBlockState(pos.set(cx * 16 + x, y, cz * 16 + z)).getBlock();
							kinds.forEach((name, blocks) -> {
								for (Block kind : blocks) {
									if (block == kind) {
										found.merge(name, 1, Integer::sum);
									}
								}
							});
						}
					}
				}
			}
		}
		System.out.println("SMOKE ores in 36 chunks " + world.getRegistryKey().getValue() + ": " + found);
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
			if (result == null) {
				System.out.println("SMOKE locate failed " + name);
				return;
			}
			BlockPos at = result.getFirst();
			level.getChunk(at.getX() >> 4, at.getZ() >> 4);
			int y = dimension == World.NETHER ? 33
					: level.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, at.getX() + 5, at.getZ() + 5);
			found[0] = new BlockPos(at.getX(), y, at.getZ());
			System.out.println("SMOKE located " + name + " at " + found[0].toShortString());
		});
		if (found[0] == null) {
			return;
		}
		BlockPos at = found[0];
		String in = "execute in " + dimension.getValue() + " run tp @a ";
		if (dimension == World.NETHER) {
			server.runCommand(in + (at.getX() + 2) + " " + (at.getY() + 3) + " " + (at.getZ() + 2) + " -45 15");
		} else {
			server.runCommand(in + (at.getX() - 8) + " " + (at.getY() + 12) + " " + (at.getZ() - 8) + " -45 30");
		}
		context.waitTicks(100);
		world.getClientWorld().waitForChunksRender();
		context.waitTicks(20);
		context.takeScreenshot(shot + "_outside");
		if (dimension != World.NETHER) {
			// 안쪽: 문 앞에서
			server.runCommand(in + (at.getX() + 5) + " " + (at.getY() + 1) + " " + (at.getZ() + 3) + " -30 10");
			context.waitTicks(30);
			context.takeScreenshot(shot + "_inside");
		}
	}
}
