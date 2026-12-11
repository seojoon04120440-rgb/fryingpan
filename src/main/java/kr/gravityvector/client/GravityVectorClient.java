package kr.gravityvector.client;

import dev.emi.trinkets.api.client.TrinketRendererRegistry;
import kr.gravityvector.client.render.GravityBraceletRenderer;
import kr.gravityvector.network.GvNetworking;
import kr.gravityvector.power.AbilityManager;
import kr.gravityvector.registry.ModItems;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.math.Direction;
import org.lwjgl.glfw.GLFW;

public final class GravityVectorClient implements ClientModInitializer {
	private static final String CATEGORY = "key.categories.gravityvector";
	private static KeyBinding gravityKey;
	private static KeyBinding reflectKey;
	private static KeyBinding singularityKey;
	private static final boolean[] WAS_DOWN = new boolean[3];

	@Override
	public void onInitializeClient() {
		gravityKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.gravityvector.gravity", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, CATEGORY));
		reflectKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.gravityvector.reflect", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY));
		singularityKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.gravityvector.singularity", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_X, CATEGORY));

		ClientPlayNetworking.registerGlobalReceiver(GvNetworking.S2C_GRAVITY, (client, handler, buf, responseSender) -> {
			int id = buf.readVarInt();
			int ord = buf.readByte();
			Direction dir = ord >= 0 && ord < 6 ? Direction.values()[ord] : Direction.DOWN;
			client.execute(() -> ClientGravity.onGravityPacket(id, dir));
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			ClientGravity.clear();
			java.util.Arrays.fill(WAS_DOWN, false);
		});
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> ClientGravity.clear());
		ClientTickEvents.END_CLIENT_TICK.register(GravityVectorClient::onTick);

		TrinketRendererRegistry.registerRenderer(ModItems.GRAVITY_BRACELET, new GravityBraceletRenderer());
	}

	private static void onTick(MinecraftClient client) {
		if (client.player == null) {
			java.util.Arrays.fill(WAS_DOWN, false);
			return;
		}
		poll(client, 0, gravityKey, AbilityManager.ACTION_GRAVITY);
		poll(client, 1, reflectKey, AbilityManager.ACTION_REFLECT);
		poll(client, 2, singularityKey, AbilityManager.ACTION_SINGULARITY);
	}

	/** 누름/뗌이 바뀔 때만 서버에 알린다. */
	private static void poll(MinecraftClient client, int slot, KeyBinding key, byte action) {
		boolean down = key.isPressed();
		if (down != WAS_DOWN[slot] && ClientPlayNetworking.canSend(GvNetworking.C2S_ACTION)) {
			PacketByteBuf buf = PacketByteBufs.create();
			buf.writeByte(action);
			buf.writeBoolean(down);
			buf.writeBoolean(client.player.isSneaking());
			ClientPlayNetworking.send(GvNetworking.C2S_ACTION, buf);
		}
		WAS_DOWN[slot] = down;
	}
}
