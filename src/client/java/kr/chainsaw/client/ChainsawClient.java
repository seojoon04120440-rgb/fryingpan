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
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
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
	/** 스킬 키 (변신 중): Z 회전 베기, X 사슬, C 폭주 */
	public static KeyBinding SPIN_KEY;
	public static KeyBinding CHAIN_KEY;
	public static KeyBinding RAMPAGE_KEY;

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
		SPIN_KEY = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.chainsawman.spin",
				InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_Z, "category.chainsawman"));
		CHAIN_KEY = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.chainsawman.chain",
				InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_X, "category.chainsawman"));
		RAMPAGE_KEY = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.chainsawman.rampage",
				InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, "category.chainsawman"));
		Form.clientTransformed = FormClient::isTransformed;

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
			if (entity instanceof AbstractClientPlayerEntity player) {
				FormClient.onAnim(player, payload.anim());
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
			FormClient.clear();
			CutsceneClient.stop(client);
		});
		HudRenderCallback.EVENT.register((context, tickCounter) -> FormHud.render(context));
		// 1인칭으로 변신했을 때 내 몸(머리 빼고)을 그린다
		WorldRenderEvents.AFTER_ENTITIES.register(context -> {
			MinecraftClient client = MinecraftClient.getInstance();
			if (client.player == null || FormClient.renderer == null || context.matrixStack() == null
					|| context.consumers() == null || !FormClient.isTransformed(client.player)
					|| !client.options.getPerspective().isFirstPerson() || CutsceneClient.isActive()
					|| context.camera().getFocusedEntity() != client.player) {
				return;
			}
			FormClient.renderer.renderFirstPerson(client.player, context.camera(),
					context.tickCounter().getTickDelta(false), context.matrixStack(), context.consumers());
		});
	}
}
