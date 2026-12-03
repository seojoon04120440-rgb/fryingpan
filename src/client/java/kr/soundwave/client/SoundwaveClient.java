package kr.soundwave.client;

import kr.soundwave.ChordPayload;
import kr.soundwave.GuitarAnimPayload;
import kr.soundwave.GuitarConfig;
import kr.soundwave.GuitarSounds;
import kr.soundwave.GuitarStatePayload;
import kr.soundwave.DistortionGuitarItem;
import kr.soundwave.ModePayload;
import kr.soundwave.InspectPayload;
import kr.soundwave.SoloPayload;
import kr.soundwave.SoundwaveMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class SoundwaveClient implements ClientModInitializer {
	private static KeyBinding soloKey;
	private static KeyBinding modeKey;
	private static KeyBinding inspectKey;
	private static int lastChord = -1000;
	private static GuitarStatePayload state = new GuitarStatePayload(0, 0, 0, 0, 0, 0);
	private static int stateAge;
	private static int clientTicks;

	@Override
	public void onInitializeClient() {
		GuitarAnimations.register();
		PartyClient.register();
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerEntityRenderer playerRenderer) {
				helper.register(new GuitarFeatureRenderer(playerRenderer));
			}
		});
		soloKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.soundwave.solo", InputUtil.Type.KEYSYM,
				GLFW.GLFW_KEY_H, "category.soundwave.guitar"));
		inspectKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.soundwave.inspect", InputUtil.Type.KEYSYM,
				GLFW.GLFW_KEY_I, "category.soundwave.guitar"));
		modeKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.soundwave.mode", InputUtil.Type.KEYSYM,
				GLFW.GLFW_KEY_J, "category.soundwave.guitar"));
		ClientPlayNetworking.registerGlobalReceiver(GuitarAnimPayload.ID,
				(payload, context) -> GuitarAnimations.play(payload.entityId(), payload.anim()));
		ClientPlayNetworking.registerGlobalReceiver(GuitarStatePayload.ID, (payload, context) -> {
			state = payload;
			stateAge = clientTicks;
		});
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			clientTicks++;
			while (inspectKey.wasPressed()) {
				if (client.player != null && client.currentScreen == null && !client.player.isUsingItem()
						&& GuitarAnimations.holding(client.player) && ClientPlayNetworking.canSend(InspectPayload.ID)) {
					ClientPlayNetworking.send(InspectPayload.INSTANCE);
				}
			}
			// 우클릭을 누르면 자세히 보기를 바로 끊는다.
			if (client.player != null && client.player.isUsingItem()
					&& client.player.getActiveItem().isOf(SoundwaveMod.DISTORTION_GUITAR)) {
				GuitarAnimations.cancelInspect(client.player);
			}
			while (modeKey.wasPressed()) {
				if (client.player != null && client.currentScreen == null
						&& GuitarAnimations.holding(client.player) && ClientPlayNetworking.canSend(ModePayload.ID)) {
					ClientPlayNetworking.send(ModePayload.INSTANCE);
				}
			}
			while (soloKey.wasPressed()) {
				if (client.player != null && client.currentScreen == null
						&& GuitarAnimations.holding(client.player) && ClientPlayNetworking.canSend(SoloPayload.ID)) {
					GuitarAnimations.cancelInspect(client.player);
					ClientPlayNetworking.send(SoloPayload.INSTANCE);
				}
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			state = new GuitarStatePayload(0, 0, 0, 0, 0, 0);
			lastChord = -1000;
		});
		// 좌클릭은 휘두르지 않고 파워코드를 친다 (꾹 누르면 계속 친다).
		ClientPreAttackCallback.EVENT.register(SoundwaveClient::onAttackKey);
		HudRenderCallback.EVENT.register((context, tickCounter) -> hud(context));
	}

	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		if (!player.getMainHandStack().isOf(SoundwaveMod.DISTORTION_GUITAR) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		if (!player.isUsingItem() && (player.age < lastChord || player.age - lastChord >= GuitarConfig.CHORD_INTERVAL)
				&& ClientPlayNetworking.canSend(ChordPayload.ID)) {
			lastChord = player.age;
			GuitarAnimations.cancelInspect(player);
			ClientPlayNetworking.send(ChordPayload.INSTANCE);
		}
		return true;
	}

	public static void renderFirstPerson(AbstractClientPlayerEntity player, float tickDelta, float pitch,
			float equipProgress, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {
		GuitarFirstPerson.render(player, tickDelta, pitch, equipProgress, matrices, vertexConsumers, light);
	}

	/** 핫바 오른쪽: 다음 코드, 텐션 칸, 하모닉스·솔로 대기 */
	private static void hud(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null || client.options.hudHidden || client.player.isSpectator()
				|| !client.player.getMainHandStack().isOf(SoundwaveMod.DISTORTION_GUITAR)) {
			return;
		}
		int passed = clientTicks - stateAge;
		int x = context.getScaledWindowWidth() / 2 + 97;
		int y = context.getScaledWindowHeight() - 46;
		boolean octave = (state.flags() & 1) != 0;
		boolean performance = DistortionGuitarItem.performance(client.player.getMainHandStack());
		Text mode = Text.translatable(performance ? "hud.soundwave.mode_performance" : "hud.soundwave.mode_battle",
				modeKey.getBoundKeyLocalizedText());
		context.drawTextWithShadow(client.textRenderer, mode, x, y - 11, performance ? 0xFF8FE8FF : 0xFFFF8A80);
		String chord = GuitarSounds.CHORD_NAMES[Math.floorMod(state.chord(), GuitarSounds.CHORD_NAMES.length)];
		context.drawTextWithShadow(client.textRenderer, Text.translatable("hud.soundwave.chord", chord), x, y,
				octave ? 0xFFFFFFFF : 0xFFD8E4F0);
		if (octave) {
			context.drawTextWithShadow(client.textRenderer, Text.translatable("hud.soundwave.octave"),
					x + client.textRenderer.getWidth(Text.translatable("hud.soundwave.chord", chord)) + 6, y, 0xFFFFF4A0);
		}
		// 텐션: 3초 안에 다음 코드를 치지 않으면 꺼진다.
		int tension = passed > GuitarConfig.TENSION_KEEP ? 0 : state.tension();
		int cells = GuitarConfig.MAX_TENSION;
		context.fill(x, y + 11, x + cells * 6 + 3, y + 19, 0x90000000);
		for (int i = 0; i < cells; i++) {
			int color = i >= tension ? 0xFF3A3E48 : i >= 7 ? 0xFFFFFFFF : 0xFFB8D8FF;
			context.fill(x + 2 + i * 6, y + 13, x + 7 + i * 6, y + 17, color);
		}
		int pinch = Math.max(0, state.pinch() - passed);
		int solo = Math.max(0, state.solo() - passed);
		int playing = Math.max(0, state.playing() - passed);
		Text pinchText = Text.translatable("hud.soundwave.pinch").append(pinch > 0 ? " " + seconds(pinch) : " ✔");
		context.drawTextWithShadow(client.textRenderer, pinchText, x, y + 22, pinch > 0 ? 0xFF808890 : 0xFFE8F2FF);
		Text soloText = playing > 0 ? Text.translatable("hud.soundwave.playing")
				: Text.translatable("hud.soundwave.solo", soloKey.getBoundKeyLocalizedText())
						.append(solo > 0 ? " " + seconds(solo) : " ✔");
		context.drawTextWithShadow(client.textRenderer, soloText,
				x + client.textRenderer.getWidth(pinchText) + 8, y + 22,
				playing > 0 ? 0xFFFFF4A0 : solo > 0 ? 0xFF808890 : 0xFFFFD36A);
	}

	private static String seconds(int ticks) {
		return String.format("%.1fs", ticks / 20.0F);
	}
}
