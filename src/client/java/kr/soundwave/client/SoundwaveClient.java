package kr.soundwave.client;

import kr.soundwave.BassSounds;
import kr.soundwave.ChordPayload;
import kr.soundwave.Instruments;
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
import net.minecraft.util.Arm;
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
					&& Instruments.isInstrument(client.player.getActiveItem())) {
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
		if (!Instruments.isInstrument(player.getMainHandStack()) || player.isSpectator()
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

	/** 핫바 오른쪽: 다음 코드(음), 텐션(그루브) 칸, 하모닉스(슬랩)·솔로 대기 */
	private static void hud(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null || client.options.hudHidden || client.player.isSpectator()
				|| !Instruments.isInstrument(client.player.getMainHandStack())) {
			return;
		}
		boolean bass = client.player.getMainHandStack().isOf(SoundwaveMod.HEAVY_BASS);
		// 다른 악기의 상태가 남아 있으면 처음 상태로 보인다.
		GuitarStatePayload state = bass == ((SoundwaveClient.state.flags() & 4) != 0) ? SoundwaveClient.state
				: new GuitarStatePayload(0, 0, bass ? 4 : 0, 0, 0, 0);
		int passed = clientTicks - stateAge;
		int screenW = context.getScaledWindowWidth();
		// 왼손잡이(주 손 왼쪽)면 왼손 칸이 핫바 오른쪽에 있으므로 그만큼 비켜 그린다.
		int x = screenW / 2 + 97 + (client.player.getMainArm() == Arm.LEFT ? 29 : 0);
		int y = context.getScaledWindowHeight() - 46;
		boolean octave = (state.flags() & 1) != 0;
		boolean performance = DistortionGuitarItem.performance(client.player.getMainHandStack());
		Text mode = Text.translatable(performance ? "hud.soundwave.mode_performance" : "hud.soundwave.mode_battle",
				modeKey.getBoundKeyLocalizedText());
		context.drawTextWithShadow(client.textRenderer, mode, x, y - 11, performance ? 0xFF8FE8FF : 0xFFFF8A80);
		String[] names = bass ? BassSounds.NOTE_NAMES : GuitarSounds.CHORD_NAMES;
		String chord = names[Math.floorMod(state.chord(), names.length)];
		Text next = Text.translatable(bass ? "hud.soundwave.note" : "hud.soundwave.chord", chord);
		context.drawTextWithShadow(client.textRenderer, next, x, y, octave ? 0xFFFFFFFF : 0xFFD8E4F0);
		if (octave) {
			Text big = Text.translatable(bass ? "hud.soundwave.sub_octave" : "hud.soundwave.octave");
			int bx = x + client.textRenderer.getWidth(next) + 6;
			boolean fits = bx + client.textRenderer.getWidth(big) <= screenW - 2;
			context.drawTextWithShadow(client.textRenderer, big, fits ? bx : x, fits ? y : y - 22, 0xFFFFF4A0);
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
		Text pinchText = Text.translatable(bass ? "hud.soundwave.slap" : "hud.soundwave.pinch")
				.append(pinch > 0 ? " " + seconds(pinch) : " ✔");
		context.drawTextWithShadow(client.textRenderer, pinchText, x, y + 22, pinch > 0 ? 0xFF808890 : 0xFFE8F2FF);
		Text soloText = playing > 0 ? Text.translatable(bass ? "hud.soundwave.bass_playing" : "hud.soundwave.playing")
				: Text.translatable(bass ? "hud.soundwave.bass_solo" : "hud.soundwave.solo", soloKey.getBoundKeyLocalizedText())
						.append(solo > 0 ? " " + seconds(solo) : " ✔");
		// 화면이 좁아 한 줄에 다 들어가지 않으면 솔로는 다음 줄에
		int sx = x + client.textRenderer.getWidth(pinchText) + 8;
		boolean fits = sx + client.textRenderer.getWidth(soloText) <= screenW - 2;
		context.drawTextWithShadow(client.textRenderer, soloText, fits ? sx : x, fits ? y + 22 : y + 32,
				playing > 0 ? 0xFFFFF4A0 : solo > 0 ? 0xFF808890 : 0xFFFFD36A);
	}

	private static String seconds(int ticks) {
		return String.format("%.1fs", ticks / 20.0F);
	}
}
