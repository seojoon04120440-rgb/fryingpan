package kr.hwando.client;

import kr.hwando.HwandoBridge;
import kr.hwando.client.hud.StaminaHud;
import kr.hwando.client.render.FirstPersonAnimator;
import kr.hwando.client.render.ScabbardFeatureRenderer;
import kr.hwando.net.HwandoNetworking;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.render.entity.PlayerEntityRenderer;

import java.util.UUID;

public final class HwandoArtClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		HwandoBridge.setClient(ClientHwando.INSTANCE);

		ClientPlayNetworking.registerGlobalReceiver(HwandoNetworking.STATE, (client, handler, buf, sender) -> {
			UUID uuid = buf.readUuid();
			int flags = buf.readByte();
			float stamina = buf.readFloat();
			client.execute(() -> ClientHwando.INSTANCE.receiveState(client, uuid, (flags & HwandoNetworking.FLAG_SHEATHED) != 0,
					(flags & HwandoNetworking.FLAG_EXHAUSTED) != 0, stamina));
		});
		ClientPlayNetworking.registerGlobalReceiver(HwandoNetworking.EFFECT, (client, handler, buf, sender) -> {
			byte effect = buf.readByte();
			client.execute(() -> {
				FirstPersonAnimator.INSTANCE.guardHit();
				if (effect == HwandoNetworking.EFFECT_GUARD_BREAK) {
					StaminaHud.INSTANCE.shake();
				}
			});
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(ClientHwando.INSTANCE::reset));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.player != null && !client.isPaused()) {
				ClientHwando.INSTANCE.tick(client);
				FirstPersonAnimator.INSTANCE.tick(client);
				StaminaHud.INSTANCE.tick(client);
			}
		});
		HudRenderCallback.EVENT.register(StaminaHud.INSTANCE::render);
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, renderer, helper, context) -> {
			if (renderer instanceof PlayerEntityRenderer playerRenderer) {
				helper.register(new ScabbardFeatureRenderer(playerRenderer));
			}
		});
	}
}
