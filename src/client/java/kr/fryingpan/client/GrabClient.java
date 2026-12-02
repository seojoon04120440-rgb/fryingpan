package kr.fryingpan.client;

import kr.fryingpan.FryingPanMod;
import kr.fryingpan.GrabInputPayload;
import kr.fryingpan.GrabStatePayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;

/** 집게 포획의 화면 표시(탈출 게이지)와 입력 */
public final class GrabClient {
	private static final GrabStatePayload FREE = new GrabStatePayload(GrabStatePayload.NONE, 0.0F, 0, 0);
	private static GrabStatePayload state = FREE;
	private static long updatedAt;

	private GrabClient() {
	}

	/** 서버 소식이 2초 넘게 끊기면 풀린 것으로 본다. */
	private static int role() {
		return Util.getMeasuringTimeMs() - updatedAt > 2000L ? GrabStatePayload.NONE : state.role();
	}

	/** 내가 지금 누군가를 붙잡고 있는지 */
	public static boolean isHolding() {
		return role() == GrabStatePayload.HOLDING;
	}

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(GrabStatePayload.ID, (payload, context) -> {
			if (payload.role() == GrabStatePayload.HELD && role() != GrabStatePayload.HELD) {
				while (context.client().options.jumpKey.wasPressed()) {
					// 잡히기 전에 눌렀던 것은 세지 않는다.
				}
			}
			state = payload;
			updatedAt = Util.getMeasuringTimeMs();
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> state = FREE);

		// 잡힌 동안 점프 키를 누를 때마다 서버에 알린다.
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.player == null || role() != GrabStatePayload.HELD) {
				return;
			}
			boolean pressed = false;
			while (client.options.jumpKey.wasPressed()) {
				pressed = true;
			}
			if (pressed && client.currentScreen == null && ClientPlayNetworking.canSend(GrabInputPayload.ID)) {
				ClientPlayNetworking.send(new GrabInputPayload(GrabInputPayload.STRUGGLE));
			}
		});

		// 좌클릭: 잡은 쪽은 패대기, 잡힌 쪽은 아무것도 못 한다.
		ClientPreAttackCallback.EVENT.register((client, player, clickCount) -> {
			if (role() == GrabStatePayload.HELD) {
				return true;
			}
			if (role() != GrabStatePayload.HOLDING || !player.getMainHandStack().isOf(FryingPanMod.KITCHEN_TONGS)) {
				return false;
			}
			if (clickCount != 0 && ClientPlayNetworking.canSend(GrabInputPayload.ID)) {
				ClientPlayNetworking.send(new GrabInputPayload(GrabInputPayload.SLAM));
				state = FREE; // 서버 답을 기다리지 않고 바로 화면에서 지운다.
			}
			return true;
		});

		// 잡힌 동안은 내 화면에서도 아이템을 쓰지 않는다. (서버와 어긋나지 않게)
		UseItemCallback.EVENT.register((player, world, hand) ->
				world.isClient && role() == GrabStatePayload.HELD ? ActionResult.FAIL : ActionResult.PASS);

		HudRenderCallback.EVENT.register((context, tickCounter) -> render(context));
	}

	private static void render(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		int role = role();
		if (client.player == null || client.options.hudHidden || role == GrabStatePayload.NONE) {
			return;
		}
		int x = context.getScaledWindowWidth() / 2;
		int y = context.getScaledWindowHeight() / 2;
		float time = state.totalTicks() <= 0 ? 0.0F : state.ticksLeft() / (float) state.totalTicks();
		if (role == GrabStatePayload.HELD) {
			Text title = Text.translatable("hud.fryingpan.escape", client.options.jumpKey.getBoundKeyLocalizedText());
			boolean blink = Util.getMeasuringTimeMs() / 200L % 2L == 0L;
			context.drawCenteredTextWithShadow(client.textRenderer, title, x, y - 44, blink ? 0xFFFFE055 : 0xFFFFFFFF);
			bar(context, x, y - 30, 90, 10, state.escape() / 100.0F, 0xFF55E066);
			context.drawCenteredTextWithShadow(client.textRenderer,
					Text.literal((int) state.escape() + "%"), x, y - 29, 0xFFFFFFFF);
			bar(context, x, y - 17, 90, 3, time, 0xFFFF7043);
		} else {
			context.drawCenteredTextWithShadow(client.textRenderer,
					Text.translatable("hud.fryingpan.holding"), x, y + 18, 0xFFFFFFFF);
			bar(context, x, y + 31, 50, 3, time, 0xFFFFB300);
		}
	}

	private static void bar(DrawContext context, int centerX, int y, int halfWidth, int height, float amount, int color) {
		int left = centerX - halfWidth;
		context.fill(left - 1, y - 1, centerX + halfWidth + 1, y + height + 1, 0xC0000000);
		context.fill(left, y, left + (int) (halfWidth * 2 * MathHelper.clamp(amount, 0.0F, 1.0F)), y + height, color);
	}
}
