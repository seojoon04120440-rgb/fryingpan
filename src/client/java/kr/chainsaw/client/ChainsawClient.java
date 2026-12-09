package kr.chainsaw.client;

import org.lwjgl.glfw.GLFW;

import kr.chainsaw.ChainsawMod;
import kr.chainsaw.CsmContent;
import kr.chainsaw.CsmNet;
import kr.chainsaw.Form;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.ZombieEntityRenderer;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import software.bernie.geckolib.model.DefaultedBlockGeoModel;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class ChainsawClient implements ClientModInitializer {
	/** 시동줄 키: 변신 / 해제 (기본 Y) */
	public static KeyBinding CORD_KEY;

	@Override
	public void onInitializeClient() {
		EntityRendererRegistry.register(CsmContent.POCHITA,
				context -> new GeoEntityRenderer<>(context, new DefaultedEntityGeoModel<>(ChainsawMod.id("pochita"), true)));
		EntityRendererRegistry.register(CsmContent.YAKUZA, YakuzaRenderer::new);
		EntityRendererRegistry.register(CsmContent.ZOMBIE_DEVIL, ZombieEntityRenderer::new);
		BlockEntityRendererFactories.register(CsmContent.TRASH_CAN_ENTITY,
				context -> new GeoBlockRenderer<>(new DefaultedBlockGeoModel<>(ChainsawMod.id("trash_can"))));

		// 변신한 모습 렌더러는 플레이어 렌더러가 만들어질 때 같은 재료로 하나 만든다.
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerEntityRenderer) {
				FormClient.renderer = new FormRenderer(context);
			}
		});

		CORD_KEY = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.chainsawman.cord",
				InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_Y, "category.chainsawman"));

		ClientPlayNetworking.registerGlobalReceiver(CsmNet.FormSyncPayload.ID, (payload, context) -> {
			if (payload.on() != 0) {
				FormClient.TRANSFORMED.add(payload.player());
			} else {
				FormClient.TRANSFORMED.remove(payload.player());
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(CsmNet.FormAnimPayload.ID, (payload, context) -> {
			MinecraftClient client = context.client();
			Entity entity = client.world == null ? null : client.world.getEntityById(payload.entityId());
			if (entity instanceof AbstractClientPlayerEntity player && payload.anim() >= 0 && payload.anim() < Form.ANIMS.length) {
				FormAnimatable.INSTANCE.triggerAnim(player, "action", Form.ANIMS[payload.anim()]);
				if (payload.anim() != Form.TRANSFORM) {
					FormClient.markAction(player); // 포효·회전 베기 때 혀가 나온다
				}
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(CsmNet.FormStatePayload.ID, (payload, context) -> FormClient.state = payload);
		ClientPlayNetworking.registerGlobalReceiver(CsmNet.CutscenePayload.ID,
				(payload, context) -> CutsceneClient.start(payload));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			FormClient.tick(client);
			CutsceneClient.tick(client);
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			FormClient.TRANSFORMED.clear();
			FormClient.state = null;
			CutsceneClient.stop(client);
		});
		HudRenderCallback.EVENT.register((context, tickCounter) -> FormHud.render(context));
	}
}
