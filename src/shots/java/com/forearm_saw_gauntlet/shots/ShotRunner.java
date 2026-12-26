package com.forearm_saw_gauntlet.shots;

import com.forearm_saw_gauntlet.registry.ModItems;
import java.util.TreeMap;
import java.util.function.Consumer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Arm;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPresets;
import net.minecraft.world.level.LevelInfo;

/** 개발용: 평지 월드를 만들고 정해진 순서대로 움직이며 화면을 찍은 뒤 게임을 끈다. 배포 jar 에는 들어가지 않는다. */
public class ShotRunner implements ClientModInitializer {
	private final TreeMap<Integer, Consumer<MinecraftClient>> script = new TreeMap<>();
	private int time = -1, title, recordUntil = -1;
	private String recordName = "";
	private boolean creating;

	@Override
	public void onInitializeClient() {
		write();
		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
	}

	private void write() {
		at(20, c -> {
			for (String s : new String[] {"time set 6000", "gamerule doDaylightCycle false", "gamerule doMobSpawning false", "gamerule doWeatherCycle false", "weather clear", "gamerule announceAdvancements false", "gamerule doMobLoot false", "tp @s 0.5 -60 0.5 0 6"}) {
				command(c, s);
			}
			server(c, p -> {
				p.getInventory().selectedSlot = 0;
				p.getInventory().setStack(0, ModItems.GAUNTLET.getDefaultStack());
				p.getInventory().setStack(3, ModItems.GAUNTLET.getDefaultStack());
				p.playerScreenHandler.sendContentUpdates();
			});
			c.player.getInventory().selectedSlot = 0;
		});
		at(45, c -> {
			c.inGameHud.getChatHud().clear(true);
			shot(c, "01_folded");
		});
		at(105, c -> shot(c, "02_folded_faded"));
		at(108, c -> command(c, "summon minecraft:husk 0.5 -60 9.5 {NoAI:1b,Attributes:[{Name:\"generic.max_health\",Base:200}],Health:200f,Rotation:[180f,0f],Silent:1b}"));
		at(116, c -> shot(c, "03_distance"));
		at(118, c -> {
			record(20, "04_dash");
			tap(c, true);
		});
		at(160, c -> shot(c, "05_open_idle"));
		at(162, c -> command(c, "tp @s 0.5 -60 6.6 0 10"));
		at(168, c -> {
			record(21, "06_swing");
			c.options.attackKey.setPressed(true);
		});
		at(188, c -> c.options.attackKey.setPressed(false));
		at(200, c -> c.options.sneakKey.setPressed(true));
		at(205, c -> {
			record(26, "07_overload");
			tap(c, true);
		});
		at(233, c -> {
			c.options.sneakKey.setPressed(false);
			shot(c, "08_cooldown");
		});
		// 3인칭
		at(300, c -> {
			command(c, "kill @e[type=!player]");
			command(c, "tp @s 0.5 -60 0.5 0 6");
			c.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
		});
		at(310, c -> shot(c, "10_tp_folded_front"));
		at(315, c -> {
			record(12, "11_tp_dash");
			tap(c, true);
		});
		at(345, c -> shot(c, "12_tp_open_front"));
		at(346, c -> c.options.setPerspective(Perspective.THIRD_PERSON_BACK));
		at(350, c -> shot(c, "12_tp_open_back"));
		at(352, c -> {
			record(20, "13_tp_swing");
			c.options.attackKey.setPressed(true);
		});
		at(362, c -> c.options.setPerspective(Perspective.THIRD_PERSON_FRONT));
		at(371, c -> c.options.attackKey.setPressed(false));
		at(376, c -> {
			c.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
			c.options.sneakKey.setPressed(true);
		});
		at(382, c -> {
			record(20, "14_tp_overload");
			tap(c, true);
		});
		at(404, c -> c.options.sneakKey.setPressed(false));
		at(410, c -> c.options.setPerspective(Perspective.FIRST_PERSON));
		// 왼손에 물건, 갑옷, 왼손잡이
		at(490, c -> server(c, p -> {
			p.getInventory().offHand.set(0, new ItemStack(Items.COOKED_BEEF));
			p.getInventory().armor.set(2, new ItemStack(Items.IRON_CHESTPLATE));
			p.playerScreenHandler.sendContentUpdates();
		}));
		at(500, c -> tap(c, true));
		at(520, c -> {
			record(20, "20_offhand");
			c.options.attackKey.setPressed(true);
		});
		at(539, c -> c.options.attackKey.setPressed(false));
		at(545, c -> c.options.setPerspective(Perspective.THIRD_PERSON_FRONT));
		at(552, c -> shot(c, "21_tp_armor"));
		at(555, c -> {
			c.options.setPerspective(Perspective.FIRST_PERSON);
			server(c, p -> {
				p.getInventory().offHand.set(0, ItemStack.EMPTY);
				p.changeGameMode(GameMode.SURVIVAL);
				p.playerScreenHandler.sendContentUpdates();
			});
		});
		at(570, c -> c.setScreen(new InventoryScreen(c.player)));
		at(580, c -> {
			shot(c, "22_inventory");
			c.setScreen(null);
			c.options.getMainArm().setValue(Arm.LEFT);
			c.options.sendClientSettings();
		});
		at(600, c -> shot(c, "23_left"));
		at(610, MinecraftClient::scheduleStop);
	}

	/** 우클릭 한 번. */
	private static void tap(MinecraftClient client, boolean use) {
		KeyBinding key = use ? client.options.useKey : client.options.attackKey;
		KeyBinding.onKeyPressed(key.getDefaultKey());
	}

	private void at(int tick, Consumer<MinecraftClient> action) {
		script.merge(tick, action, Consumer::andThen);
	}

	private void tick(MinecraftClient client) {
		if (client.player == null || client.world == null) {
			client.options.pauseOnLostFocus = false;
			if (client.currentScreen instanceof TitleScreen && !creating && ++title > 20) {
				creating = true;
				System.out.println("[shots] creating world");
				client.createIntegratedServerLoader().createAndStart("shots", new LevelInfo("shots", GameMode.CREATIVE, false, Difficulty.NORMAL, true, new GameRules(), DataConfiguration.SAFE_MODE),
						new GeneratorOptions(17L, false, false), registries -> registries.get(RegistryKeys.WORLD_PRESET).entryOf(WorldPresets.FLAT).value().createDimensionsRegistryHolder());
			}
			return;
		}
		if (time < 0 && client.currentScreen != null) {
			return;
		}
		time++;
		Consumer<MinecraftClient> action = script.get(time);
		if (action != null) {
			System.out.println("[shots] t=" + time);
			action.accept(client);
		}
		if (time <= recordUntil) {
			shot(client, recordName + String.format("_%04d", time));
		}
	}

	private void record(int ticks, String name) {
		recordUntil = time + ticks;
		recordName = name;
	}

	private static void command(MinecraftClient client, String command) {
		client.getServer().execute(() -> client.getServer().getCommandManager().executeWithPrefix(serverPlayer(client).getCommandSource().withLevel(4).withSilent(), command));
	}

	private static ServerPlayerEntity serverPlayer(MinecraftClient client) {
		return client.getServer().getPlayerManager().getPlayerList().get(0);
	}

	private static void server(MinecraftClient client, Consumer<ServerPlayerEntity> action) {
		client.getServer().execute(() -> action.accept(serverPlayer(client)));
	}

	private static void shot(MinecraftClient client, String name) {
		ScreenshotRecorder.saveScreenshot(client.runDirectory, name + ".png", client.getFramebuffer(), text -> {
		});
	}
}
