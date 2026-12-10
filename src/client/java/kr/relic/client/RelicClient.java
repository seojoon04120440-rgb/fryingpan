package kr.relic.client;

import kr.relic.blade.Motion;
import kr.relic.blade.RelicBladeItem;
import kr.relic.client.anim.PlayerMotions;
import kr.relic.client.cutscene.DrawCutsceneClient;
import kr.relic.client.cutscene.ScreenShake;
import kr.relic.client.hud.BladeHud;
import kr.relic.client.hud.DialogueHud;
import kr.relic.client.hud.ScreenFx;
import kr.relic.client.hud.SkillClient;
import kr.relic.client.hud.StyleHud;
import kr.relic.client.render.EmbeddedBladeRenderer;
import kr.relic.client.render.RelicBladeItemRenderer;
import kr.relic.net.RelicNet;
import kr.relic.registry.RelicEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.renderer.GeoItemRenderer;

public final class RelicClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		// ★ 3D 모델 연결: 아이템 렌더러 (단계별 모델은 render/BladeModels)
		RelicBladeItem.renderProvider = new GeoRenderProvider() {
			private RelicBladeItemRenderer renderer;

			@Override
			public GeoItemRenderer<?> getGeoItemRenderer() {
				if (renderer == null) {
					renderer = new RelicBladeItemRenderer();
				}
				return renderer;
			}
		};
		// ★ 3D 모델 연결: 바위에 꽂힌 검
		EntityRendererRegistry.register(RelicEntities.EMBEDDED_BLADE, EmbeddedBladeRenderer::new);

		PlayerMotions.register();
		SkillClient.register();

		ClientPlayNetworking.registerGlobalReceiver(RelicNet.MotionPayload.ID, (payload, context) -> {
			if (context.client().world == null) {
				return;
			}
			Entity entity = context.client().world.getEntityById(payload.entityId());
			if (entity instanceof AbstractClientPlayerEntity player) {
				if (payload.stop()) {
					PlayerMotions.stopAction(player);
				} else {
					PlayerMotions.play(player, Motion.byId(payload.motion()));
				}
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(RelicNet.DialoguePayload.ID, (payload, context) -> DialogueHud.receive(payload));
		ClientPlayNetworking.registerGlobalReceiver(RelicNet.CutscenePayload.ID,
				(payload, context) -> DrawCutsceneClient.handle(payload));
		ClientPlayNetworking.registerGlobalReceiver(RelicNet.SkillStatePayload.ID,
				(payload, context) -> SkillClient.receive(payload));
		ClientPlayNetworking.registerGlobalReceiver(RelicNet.ScreenFxPayload.ID, (payload, context) -> ScreenFx.receive(payload));
		ClientPlayNetworking.registerGlobalReceiver(RelicNet.StylePayload.ID, (payload, context) -> StyleHud.receive(payload));
		ClientPlayNetworking.registerGlobalReceiver(RelicNet.ShakePayload.ID,
				(payload, context) -> ScreenShake.add(payload.strength(), payload.ticks()));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			DrawCutsceneClient.tick(client);
			ScreenShake.tick();
			DialogueHud.tick(client);
			PlayerMotions.tick(client);
			SkillClient.tick(client);
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
			DrawCutsceneClient.stop(client);
			DialogueHud.clear();
			ScreenFx.clear();
		}));
		HudRenderCallback.EVENT.register((context, tickCounter) -> {
			float delta = tickCounter.getTickDelta(false);
			ScreenFx.render(context, delta);
			BladeHud.render(context, delta);
			StyleHud.render(context, delta);
			DialogueHud.render(context, delta);
		});
	}
}
