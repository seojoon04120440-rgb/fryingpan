package kr.cyberheavy.shots;

import java.lang.reflect.Method;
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
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPresets;
import net.minecraft.world.level.LevelInfo;

/** 개발용: 평지 월드에서 총을 정해진 순서대로 쓰며 화면을 찍고 탄약 수를 기록한 뒤 게임을 끈다. 배포 jar 에는 들어가지 않는다. */
public class ShotRunner implements ClientModInitializer {
	private static final String GUN = "{GunId:\"cyber_heavy:smart_minigun\",GunFireMode:\"AUTO\",GunCurrentAmmoCount:250,HasBulletInBarrel:0b";
	private final TreeMap<Integer, Consumer<MinecraftClient>> script = new TreeMap<>();
	private int time = -1, title, recordUntil = -1, step = 1, recordFrom;
	private String recordName = "";
	private boolean creating;
	private int lastAmmo = -1;

	@Override
	public void onInitializeClient() {
		write();
		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
	}

	private void write() {
		at(20, c -> {
			for (String s : new String[] {"time set 6000", "gamerule doDaylightCycle false", "gamerule doMobSpawning false", "gamerule doWeatherCycle false", "weather clear", "gamerule announceAdvancements false", "gamerule doMobLoot false", "tp @s 0.5 -60 0.5 0 0"}) {
				command(c, s);
			}
			give(c, 0, "tacz:modern_kinetic_gun", GUN + "}", 1);
			for (int i = 9; i < 20; i++) {
				give(c, i, "tacz:ammo", "{AmmoId:\"tacz:308\"}", 60);
			}
			select(c, 5);
		});
		at(60, c -> {
			c.inGameHud.getChatHud().clear(true);
			record(27, 3, "01_draw");
			select(c, 0);
		});
		at(110, c -> shot(c, "02_idle"));
		at(112, c -> op(c, "aim", true));
		at(126, c -> shot(c, "03_aim"));
		at(127, c -> op(c, "aim", false));
		at(150, c -> {
			record(16, 1, "04_fire");
			shoot(c, true);
		});
		at(200, c -> shot(c, "05_fire_stable"));
		at(201, c -> shot(c, "05_fire_stable2"));
		at(250, c -> {
			record(24, 3, "06_spin_down");
			shoot(c, false);
		});
		at(300, c -> {
			record(88, 4, "07_reload");
			op(c, "reload", null);
		});
		at(400, c -> {
			record(144, 6, "08_inspect");
			op(c, "inspect", null);
		});
		// 3인칭
		at(560, c -> {
			c.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
		});
		at(575, c -> shot(c, "10_tp_front"));
		at(576, c -> c.options.setPerspective(Perspective.THIRD_PERSON_BACK));
		at(580, c -> shot(c, "10_tp_back"));
		at(582, c -> c.options.setPerspective(Perspective.THIRD_PERSON_FRONT));
		at(584, c -> {
			record(20, 4, "11_tp_walk");
			c.options.forwardKey.setPressed(true);
		});
		at(605, c -> c.options.forwardKey.setPressed(false));
		at(612, c -> {
			record(16, 2, "12_tp_fire");
			shoot(c, true);
		});
		at(630, c -> shoot(c, false));
		at(650, c -> {
			record(84, 7, "13_tp_reload");
			op(c, "reload", null);
		});
		at(740, c -> {
			op(c, "aim", true);
		});
		at(755, c -> shot(c, "14_tp_aim"));
		at(756, c -> op(c, "aim", false));
		at(760, c -> c.options.sneakKey.setPressed(true));
		at(772, c -> shot(c, "15_tp_sneak"));
		at(773, c -> {
			c.options.sneakKey.setPressed(false);
			c.options.setPerspective(Perspective.FIRST_PERSON);
		});
		// 점사
		at(780, c -> give(c, 1, "tacz:modern_kinetic_gun", GUN.replace("AUTO", "BURST") + "}", 1));
		at(790, c -> select(c, 1));
		at(830, c -> {
			System.out.println("[shots] BURST start");
			shoot(c, true);
		});
		at(860, c -> shoot(c, false));
		at(870, c -> System.out.println("[shots] BURST end"));
		// 부착물
		at(872, c -> give(c, 2, "tacz:modern_kinetic_gun", GUN + ",AttachmentSCOPE:{id:\"tacz:attachment\",Count:1b,tag:{AttachmentId:\"tacz:scope_acog_ta31\"}},AttachmentEXTENDED_MAG:{id:\"tacz:attachment\",Count:1b,tag:{AttachmentId:\"tacz:extended_mag_3\"}},AttachmentLASER:{id:\"tacz:attachment\",Count:1b,tag:{AttachmentId:\"tacz:laser_compact\"}}}", 1));
		at(880, c -> select(c, 2));
		at(920, c -> shot(c, "20_attach"));
		at(921, c -> op(c, "aim", true));
		at(936, c -> shot(c, "21_attach_aim"));
		at(937, c -> op(c, "aim", false));
		at(945, c -> c.options.setPerspective(Perspective.THIRD_PERSON_FRONT));
		at(955, c -> shot(c, "22_attach_tp"));
		at(956, c -> c.options.setPerspective(Perspective.FIRST_PERSON));
		// 피해, 밤, 달리기, 인벤토리
		at(960, c -> {
			select(c, 0);
			command(c, "tp @s 0.5 -60 0.5 0 0");
			command(c, "time set 18000");
			command(c, "summon minecraft:husk 0.5 -60 14.5 {NoAI:1b,Attributes:[{Name:\"generic.max_health\",Base:1000}],Health:1000f,Rotation:[180f,0f],Silent:1b}");
		});
		at(1000, c -> shot(c, "30_night"));
		at(1002, c -> shoot(c, true));
		at(1030, c -> {
			record(4, 1, "31_night_fire");
		});
		at(1042, c -> shoot(c, false));
		at(1060, c -> server(c, p -> p.getServerWorld().iterateEntities().forEach(e -> {
			if (e instanceof net.minecraft.entity.mob.HuskEntity h) {
				System.out.println("[shots] husk health " + h.getHealth() + " / 1000");
			}
		})));
		at(1062, c -> {
			command(c, "kill @e[type=!player]");
			command(c, "time set 6000");
			c.options.forwardKey.setPressed(true);
			c.options.sprintKey.setPressed(true);
		});
		at(1070, c -> record(18, 3, "32_run"));
		at(1090, c -> {
			c.options.forwardKey.setPressed(false);
			c.options.sprintKey.setPressed(false);
		});
		at(1100, c -> c.setScreen(new InventoryScreen(c.player)));
		at(1110, c -> {
			shot(c, "33_inventory");
			c.setScreen(null);
		});
		at(1120, MinecraftClient::scheduleStop);
	}

	/** TaCZ 는 컴파일 의존성이 아니라서 이름으로 찾아 부른다. */
	private static void op(MinecraftClient client, String name, Boolean flag) {
		try {
			Class<?> type = Class.forName("com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator");
			Object operator = null;
			for (Method m : type.getMethods()) {
				if (m.getName().equals("fromLocalPlayer")) {
					operator = m.invoke(null, client.player);
				}
			}
			if (flag == null) {
				type.getMethod(name).invoke(operator);
			} else {
				type.getMethod(name, boolean.class).invoke(operator, flag.booleanValue());
			}
		} catch (ReflectiveOperationException e) {
			System.out.println("[shots] ERROR " + name + " " + e + " " + e.getCause());
		}
	}

	private static void shoot(MinecraftClient client, boolean down) {
		for (KeyBinding key : client.options.allKeys) {
			if (key.getTranslationKey().equals("key.tacz.shoot.desc")) {
				key.setPressed(down);
				return;
			}
		}
		System.out.println("[shots] ERROR no shoot key");
	}

	private static void select(MinecraftClient client, int slot) {
		client.player.getInventory().selectedSlot = slot;
	}

	private static void give(MinecraftClient client, int slot, String id, String nbt, int count) {
		server(client, p -> {
			try {
				NbtCompound tag = StringNbtReader.parse(nbt);
				ItemStack stack = new ItemStack(Registries.ITEM.get(new Identifier(id)), count);
				stack.setNbt(tag);
				System.out.println("[shots] give " + stack + " " + stack.getName().getString());
				p.getInventory().setStack(slot, stack);
				p.playerScreenHandler.sendContentUpdates();
			} catch (Exception e) {
				System.out.println("[shots] ERROR give " + e);
			}
		});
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
				client.createIntegratedServerLoader().createAndStart("shots", new LevelInfo("shots", GameMode.SURVIVAL, false, Difficulty.NORMAL, true, new GameRules(), DataConfiguration.SAFE_MODE),
						new GeneratorOptions(17L, false, false), registries -> registries.get(RegistryKeys.WORLD_PRESET).entryOf(WorldPresets.FLAT).value().createDimensionsRegistryHolder());
			}
			return;
		}
		if (time < 0 && client.currentScreen != null) {
			return;
		}
		// 창 관리자가 없는 가상 화면에서도 '게임 중' 상태로 둔다
		client.onWindowFocusChanged(true);
		if (client.currentScreen == null && !client.mouse.isCursorLocked()) {
			client.mouse.lockCursor();
		}
		time++;
		NbtCompound nbt = client.player.getMainHandStack().getNbt();
		int ammo = nbt == null ? -1 : nbt.getInt("GunCurrentAmmoCount");
		if (ammo != lastAmmo) {
			System.out.println("[shots] ammo t=" + time + " ms=" + System.currentTimeMillis() % 10000000 + " " + lastAmmo + " -> " + ammo);
			lastAmmo = ammo;
		}
		Consumer<MinecraftClient> action = script.get(time);
		if (action != null) {
			System.out.println("[shots] t=" + time);
			action.accept(client);
		}
		if (time <= recordUntil && (time - recordFrom) % step == 0) {
			shot(client, recordName + String.format("_%04d", time));
		}
	}

	private void record(int ticks, int every, String name) {
		recordFrom = time;
		recordUntil = time + ticks;
		step = every;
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
