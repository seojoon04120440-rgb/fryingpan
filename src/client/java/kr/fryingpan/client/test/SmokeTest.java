package kr.fryingpan.client.test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import kr.fryingpan.FryingPanMod;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** 임시 확인용: 실제 클라이언트에서 한 번 실행해 본다. 배포본에는 넣지 않는다. */
public class SmokeTest implements FabricClientGameTest {
	private static final String[] WEAPONS = {"frying_pan", "rolling_pin", "culinary_torch", "hand_mixer",
			"kitchen_tongs", "rubber_gloves", "chinese_cleaver", "induction", "sauce_bottles", "meat_tenderizer"};

	private static class Tooltips extends Screen {
		private final int from;
		private final int count;

		Tooltips(int from, int count) {
			super(Text.literal("tooltips"));
			this.from = from;
			this.count = count;
		}

		@Override
		public void render(DrawContext context, int mouseX, int mouseY, float delta) {
			context.fill(0, 0, this.width, this.height, 0xFF303844);
			for (int i = 0; i < this.count; i++) {
				ItemStack stack = this.client.player.getInventory().getStack(this.from + i);
				int x = (i % 3) * (this.width / 3);
				int y = 20 + (i / 3) * (this.height / 2);
				context.drawItemTooltip(this.textRenderer, stack, x, y);
			}
		}
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1280, 720);
		context.runOnClient(client -> {
			client.options.language = "ko_kr";
			client.getLanguageManager().setLanguage("ko_kr");
			client.options.getGuiScale().setValue(2);
			client.onResolutionChanged();
			client.reloadResources();
		});
		context.waitTicks(40);
		context.waitFor(client -> client.getOverlay() == null, 1200);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			TestServerContext server = world.getServer();
			context.takeScreenshot("a_join");
			server.runCommand("time set noon");
			server.runCommand("weather clear");
			server.runCommand("gamerule doMobSpawning false");
			server.runCommand("gamerule keepInventory true");
			server.runCommand("kill @e[type=!player]");
			server.runCommand("gamemode survival @a");
			server.runCommand("effect give @a resistance infinite 4 true");
			server.runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 18");
			context.waitTicks(160);

			for (int i = 0; i < WEAPONS.length; i++) {
				server.runCommand("kill @e[type=!player]");
				server.runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 18");
				server.runCommand("item replace entity @a weapon.mainhand with fryingpan:" + WEAPONS[i]);
				cow(server, "2.5");
				context.waitTicks(25);
				context.takeScreenshot("b" + i + "0_" + WEAPONS[i] + "_ready");
				context.getInput().pressKey(options -> options.swapHandsKey);
				context.waitTicks(12);
				context.takeScreenshot("b" + i + "1_" + WEAPONS[i] + "_skill");
				if (WEAPONS[i].equals("kitchen_tongs")) {
					context.getInput().pressKey(options -> options.swapHandsKey);
				}
				context.waitTicks(60);
				context.takeScreenshot("b" + i + "2_" + WEAPONS[i] + "_wait");
			}

			// 쿨타임 표시는 죽었다 살아나도 실제와 같아야 한다.
			server.runCommand("kill @e[type=!player]");
			server.runCommand("item replace entity @a weapon.mainhand with fryingpan:rubber_gloves");
			context.waitTicks(400);
			context.getInput().pressKey(options -> options.swapHandsKey);
			context.waitTicks(60);
			server.runCommand("item replace entity @a weapon.mainhand with fryingpan:induction");
			context.waitTicks(500);
			context.getInput().pressKey(options -> options.swapHandsKey);
			context.waitTicks(40);
			server.runCommand("item replace entity @a weapon.mainhand with fryingpan:rubber_gloves");
			context.waitTicks(10);
			context.getInput().pressKey(options -> options.swapHandsKey);
			context.waitTicks(20);
			context.takeScreenshot("c0_gloves_before_death");
			server.runCommand("kill @a");
			context.waitTicks(40);
			context.takeScreenshot("c1_death");
			context.runOnClient(client -> client.player.requestRespawn());
			context.runOnClient(client -> client.setScreen(null));
			context.waitTicks(60);
			world.getClientWorld().waitForChunksRender();
			server.runCommand("item replace entity @a weapon.mainhand with fryingpan:rubber_gloves");
			context.waitTicks(10);
			context.takeScreenshot("c2_gloves_after_death");
			server.runCommand("item replace entity @a weapon.mainhand with fryingpan:induction");
			context.waitTicks(10);
			context.takeScreenshot("c3_induction_after_death");

			// 먹기
			server.runCommand("item replace entity @a weapon.mainhand with fryingpan:juicy_cube_steak 8");
			context.waitTicks(10);
			context.getInput().holdKey(options -> options.useKey);
			context.waitTicks(16);
			context.takeScreenshot("d0_eating");
			context.waitTicks(30);
			context.getInput().releaseKey(options -> options.useKey);
			context.waitTicks(10);
			context.takeScreenshot("d1_effects");

			// 툴팁
			server.runCommand("clear @a");
			List<String> items = new ArrayList<>(List.of(WEAPONS));
			items.addAll(List.of("raw_pork_cutlet", "trimmed_prime_beef", "prepped_chicken_drumstick",
					"whipped_meringue_batter", "marinated_raw_skewer", "crispy_tonkatsu"));
			for (int i = 0; i < items.size(); i++) {
				String slot = i < 9 ? "hotbar." + i : "inventory." + (i - 9);
				server.runCommand("item replace entity @a " + slot + " with fryingpan:" + items.get(i));
			}
			context.waitTicks(10);
			for (int page = 0; page < 3; page++) {
				int from = page * 6;
				int count = Math.min(6, items.size() - from);
				context.runOnClient(client -> client.setScreen(new Tooltips(from, count)));
				context.waitTicks(3);
				context.takeScreenshot("e" + page + "_tooltips");
			}
			server.runCommand("item replace entity @a hotbar.0 with fryingpan:frying_pan[enchantments={levels:"
					+ "{\"fryingpan:weight\":3,\"fryingpan:riposte\":3,\"fryingpan:sizzle\":2,\"minecraft:sharpness\":5}}]");
			server.runCommand("item replace entity @a hotbar.1 with fryingpan:rubber_gloves[enchantments={levels:"
					+ "{\"fryingpan:combo_burst\":3,\"fryingpan:weaving\":3,\"fryingpan:return_throw\":2,"
					+ "\"fryingpan:rush_master\":3,\"fryingpan:shockwave\":3,\"fryingpan:tasty_hit\":3}}]");
			server.runCommand("item replace entity @a hotbar.2 with minecraft:enchanted_book[stored_enchantments={levels:"
					+ "{\"fryingpan:mince_god\":3}}]");
			context.waitTicks(10);
			context.runOnClient(client -> client.setScreen(new Tooltips(0, 3)));
			context.waitTicks(3);
			context.takeScreenshot("f0_enchant_hint");
			context.getInput().holdKey(GLFW.GLFW_KEY_LEFT_SHIFT);
			context.waitTicks(3);
			context.takeScreenshot("f1_enchant_details");
			context.getInput().releaseKey(GLFW.GLFW_KEY_LEFT_SHIFT);
			context.runOnClient(client -> client.setScreen(null));

			// 전용 크리에이티브 탭과 조합법 책
			server.runCommand("clear @a");
			context.getInput().pressKey(options -> options.inventoryKey);
			context.waitTicks(5);
			context.runOnClient(client -> client.player.getRecipeBook().setGuiOpen(
					net.minecraft.recipe.book.RecipeBookType.CRAFTING, true));
			context.runOnClient(client -> client.setScreen(null));
			context.getInput().pressKey(options -> options.inventoryKey);
			context.waitTicks(10);
			context.takeScreenshot("g0_recipe_book");
			context.runOnClient(client -> client.setScreen(null));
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
			context.takeScreenshot("g1_creative_tab");
		}
	}

	private static void cow(TestServerContext server, String distance) {
		server.runCommand("execute at @p run summon cow ~ ~ ~" + distance + " {NoAI:1b,Silent:1b,Health:500f,"
				+ "attributes:[{id:\"max_health\",base:500}]}");
	}
}
