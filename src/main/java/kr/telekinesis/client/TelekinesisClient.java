package kr.telekinesis.client;

import dev.emi.trinkets.api.client.TrinketRendererRegistry;
import kr.telekinesis.client.hud.TelekinesisHud;
import kr.telekinesis.client.particle.PsySparkParticle;
import kr.telekinesis.client.render.BraceletTrinketRenderer;
import kr.telekinesis.client.render.RibbonTrailRenderer;
import kr.telekinesis.client.render.TelekineticToolRenderer;
import kr.telekinesis.client.trail.TrailManager;
import kr.telekinesis.network.TkNetworking;
import kr.telekinesis.registry.ModEntities;
import kr.telekinesis.registry.ModItems;
import kr.telekinesis.registry.ModParticles;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.network.PacketByteBuf;
import org.lwjgl.glfw.GLFW;

public final class TelekinesisClient implements ClientModInitializer {
	public static KeyBinding activateKey;
	private static boolean wasDown;

	@Override
	public void onInitializeClient() {
		activateKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.telekinesis.activate", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.telekinesis"));

		EntityRendererRegistry.register(ModEntities.TELEKINETIC_TOOL, TelekineticToolRenderer::new);
		ParticleFactoryRegistry.getInstance().register(ModParticles.PSY_SPARK, PsySparkParticle.Factory::new);

		BraceletTrinketRenderer bracelet = new BraceletTrinketRenderer();
		TrinketRendererRegistry.registerRenderer(ModItems.TELEKINETIC_BRACELET, bracelet);
		TrinketRendererRegistry.registerRenderer(ModItems.DIAMOND_TELEKINETIC_BRACELET, bracelet);
		TrinketRendererRegistry.registerRenderer(ModItems.NETHERITE_TELEKINETIC_BRACELET, bracelet);

		ClientPlayNetworking.registerGlobalReceiver(TkNetworking.S2C_MASTERY, (client, handler, buf, responseSender) -> {
			int xp = buf.readVarInt();
			float strain = buf.readFloat();
			int maxStrain = buf.readVarInt();
			int overload = buf.readVarInt();
			int core = buf.readByte();
			client.execute(() -> ClientTkState.update(xp, strain, maxStrain, overload, core));
		});
		ClientPlayNetworking.registerGlobalReceiver(TkNetworking.S2C_LINK, (client, handler, buf, responseSender) -> {
			int target = buf.readVarInt();
			int owner = buf.readVarInt();
			byte state = buf.readByte();
			client.execute(() -> TrailManager.onLink(target, owner, state));
		});

		ClientTickEvents.END_CLIENT_TICK.register(TelekinesisClient::onClientTick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			ClientTkState.reset();
			TrailManager.clear();
			wasDown = false;
		});

		WorldRenderEvents.LAST.register(RibbonTrailRenderer::render);
		HudRenderCallback.EVENT.register(TelekinesisHud::render);
	}

	/**
	 * 쉬프트를 누른 채 휠: 붙잡은 대상 거리 / 날아간 도구 사거리 조절.
	 * 내가 염력을 쓰고 있을 때만 휠을 가로챈다 (평소엔 핫바 그대로).
	 * @return true 면 바닐라 휠 처리를 막음
	 */
	public static boolean handleScroll(long window, double vertical) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null || client.currentScreen != null) return false;
		if (window != client.getWindow().getHandle() || vertical == 0) return false;
		if (!client.options.sneakKey.isPressed()) return false;
		if (!TrailManager.isUsing(client.player.getId())) return false;
		if (ClientPlayNetworking.canSend(TkNetworking.C2S_SCROLL)) {
			PacketByteBuf buf = PacketByteBufs.create();
			buf.writeByte(vertical > 0 ? 1 : -1);
			ClientPlayNetworking.send(TkNetworking.C2S_SCROLL, buf);
		}
		return true;
	}

	private static void onClientTick(MinecraftClient client) {
		if (client.player == null || client.world == null) {
			wasDown = false;
			return;
		}
		boolean down = activateKey.isPressed();
		if (down != wasDown && ClientPlayNetworking.canSend(TkNetworking.C2S_KEY)) {
			PacketByteBuf buf = PacketByteBufs.create();
			buf.writeBoolean(down);
			buf.writeBoolean(client.player.isSneaking());
			ClientPlayNetworking.send(TkNetworking.C2S_KEY, buf);
		}
		wasDown = down;
		ClientTkState.tick();
		TrailManager.tick(client);
	}
}
