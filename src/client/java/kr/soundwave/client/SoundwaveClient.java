package kr.soundwave.client;

import kr.soundwave.BassSounds;
import kr.soundwave.ChordPayload;
import kr.soundwave.Instruments;
import kr.soundwave.GuitarAnimPayload;
import kr.soundwave.GuitarConfig;
import kr.soundwave.GuitarSounds;
import kr.soundwave.GuitarStatePayload;
import kr.soundwave.DistortionGuitarItem;
import kr.soundwave.DrumConfig;
import kr.soundwave.DrumRetractPayload;
import kr.soundwave.DrumSeatEntity;
import kr.soundwave.DrumSounds;
import kr.soundwave.StageMountEntity;
import kr.soundwave.SynthConfig;
import kr.soundwave.SynthSounds;
import kr.soundwave.SynthStandEntity;
import kr.soundwave.AltoSaxConfig;
import kr.soundwave.AltoSaxSounds;
import kr.soundwave.DjConfig;
import kr.soundwave.DjSounds;
import kr.soundwave.DjStandEntity;
import kr.soundwave.VocalConfig;
import kr.soundwave.VocalSounds;
import kr.soundwave.VocalStandEntity;
import kr.soundwave.ViolinConfig;
import kr.soundwave.ViolinSounds;
import kr.soundwave.ModePayload;
import kr.soundwave.InspectPayload;
import kr.soundwave.SoloPayload;
import kr.soundwave.SoundwaveMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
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
	private static boolean jumpHeld;

	@Override
	public void onInitializeClient() {
		GuitarAnimations.register();
		PartyClient.register();
		EntityRendererRegistry.register(SoundwaveMod.DRUM_SEAT, DrumKitRenderer::new);
		EntityRendererRegistry.register(SoundwaveMod.SYNTH_STAND, SynthStandRenderer::new);
		EntityRendererRegistry.register(SoundwaveMod.DJ_STAND, DjDeckRenderer::new);
		EntityRendererRegistry.register(SoundwaveMod.VOCAL_STAND, VocalStandRenderer::new);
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
			// 드럼 의자에서 점프: 일어나며 세트를 바로 거둔다.
			boolean jump = client.options.jumpKey.isPressed();
			if (jump && !jumpHeld && client.player != null && client.currentScreen == null
					&& client.player.getVehicle() instanceof StageMountEntity && ClientPlayNetworking.canSend(DrumRetractPayload.ID)) {
				ClientPlayNetworking.send(DrumRetractPayload.INSTANCE);
			}
			jumpHeld = jump;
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
		boolean drum = player.getMainHandStack().isOf(SoundwaveMod.FULL_DRUM_KIT);
		boolean synth = player.getMainHandStack().isOf(SoundwaveMod.STAGE_SYNTH);
		boolean violin = player.getMainHandStack().isOf(SoundwaveMod.CONCERT_VIOLIN);
		boolean alto = player.getMainHandStack().isOf(SoundwaveMod.ALTO_SAXOPHONE);
		boolean dj = player.getMainHandStack().isOf(SoundwaveMod.DJ_CONTROLLER);
		boolean vocal = player.getMainHandStack().isOf(SoundwaveMod.VOCAL_MIC);
		int interval = vocal
				? (player.getVehicle() instanceof VocalStandEntity ? VocalConfig.NOTE_INTERVAL : VocalConfig.SING_INTERVAL)
				: dj ? (player.getVehicle() instanceof DjStandEntity ? DjConfig.PAD_INTERVAL : DjConfig.TAP_INTERVAL)
				: alto ? AltoSaxConfig.STACCATO_INTERVAL : violin ? ViolinConfig.SPICCATO_INTERVAL
				: synth ? (player.getVehicle() instanceof SynthStandEntity ? SynthConfig.LEAD_INTERVAL : SynthConfig.MINI_INTERVAL)
				: !drum ? GuitarConfig.CHORD_INTERVAL
				: player.getVehicle() instanceof DrumSeatEntity ? DrumConfig.BEAT_INTERVAL : DrumConfig.CLASH_INTERVAL;
		if (!player.isUsingItem() && (player.age < lastChord || player.age - lastChord >= interval)
				&& ClientPlayNetworking.canSend(ChordPayload.ID)) {
			lastChord = player.age;
			GuitarAnimations.cancelInspect(player);
			ClientPlayNetworking.send(ChordPayload.INSTANCE);
		}
		return true;
	}

	public static void renderFirstPerson(AbstractClientPlayerEntity player, float tickDelta, float pitch,
			float equipProgress, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {
		if (player.getMainHandStack().isOf(SoundwaveMod.FULL_DRUM_KIT) || player.getMainHandStack().isOf(SoundwaveMod.STAGE_SYNTH)
				|| player.getMainHandStack().isOf(SoundwaveMod.CONCERT_VIOLIN)
				|| player.getMainHandStack().isOf(SoundwaveMod.ALTO_SAXOPHONE)
				|| player.getMainHandStack().isOf(SoundwaveMod.DJ_CONTROLLER)
				|| player.getMainHandStack().isOf(SoundwaveMod.VOCAL_MIC)) {
			DrumFirstPerson.render(player, tickDelta, pitch, equipProgress, matrices, vertexConsumers, light);
		} else {
			GuitarFirstPerson.render(player, tickDelta, pitch, equipProgress, matrices, vertexConsumers, light);
		}
	}

	/** 1인칭 왼손 칸의 바이올린 하드케이스 (mixin 에서) */
	public static void renderCaseFirstPerson(AbstractClientPlayerEntity player, net.minecraft.item.ItemStack item,
			float equipProgress, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {
		if (item.isOf(SoundwaveMod.ALTO_SAXOPHONE)) {
			SaxProps.renderCaseFirstPerson(matrices, vertexConsumers, light, player, equipProgress);
		} else {
			ViolinProps.renderCaseFirstPerson(matrices, vertexConsumers, light, player, equipProgress);
		}
	}

	/** 핫바 오른쪽: 다음 코드(음), 텐션(그루브) 칸, 하모닉스(슬랩)·솔로 대기 */
	private static void hud(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null || client.options.hudHidden || client.player.isSpectator()
				|| !Instruments.isInstrument(client.player.getMainHandStack())) {
			return;
		}
		if (client.player.getMainHandStack().isOf(SoundwaveMod.FULL_DRUM_KIT)) {
			drumHud(context, client);
			return;
		}
		if (client.player.getMainHandStack().isOf(SoundwaveMod.STAGE_SYNTH)) {
			synthHud(context, client);
			return;
		}
		if (client.player.getMainHandStack().isOf(SoundwaveMod.CONCERT_VIOLIN)) {
			violinHud(context, client);
			return;
		}
		if (client.player.getMainHandStack().isOf(SoundwaveMod.ALTO_SAXOPHONE)) {
			altoHud(context, client);
			return;
		}
		if (client.player.getMainHandStack().isOf(SoundwaveMod.DJ_CONTROLLER)) {
			djHud(context, client);
			return;
		}
		if (client.player.getMainHandStack().isOf(SoundwaveMod.VOCAL_MIC)) {
			vocalHud(context, client);
			return;
		}
		boolean bass = client.player.getMainHandStack().isOf(SoundwaveMod.HEAVY_BASS);
		// 다른 악기(드럼 8, 신디사이저 32, 바이올린 64, 알토 색소폰 128, DJ 256, 보컬 512)의 상태가 남아 있으면 처음 상태로 보인다.
		int kind = SoundwaveClient.state.flags() & (4 | 8 | 32 | 64 | 128 | 256 | 512);
		GuitarStatePayload state = kind == (bass ? 4 : 0) ? SoundwaveClient.state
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

	/** 드럼: 모드, 앉았는지(다음 박 + 한 마디 4칸), 크래시·솔로 대기 */
	private static void drumHud(DrawContext context, MinecraftClient client) {
		GuitarStatePayload state = (SoundwaveClient.state.flags() & 8) != 0 ? SoundwaveClient.state
				: new GuitarStatePayload(0, 0, 8, 0, 0, 0);
		int passed = clientTicks - stateAge;
		int screenW = context.getScaledWindowWidth();
		int x = screenW / 2 + 97 + (client.player.getMainArm() == Arm.LEFT ? 29 : 0);
		int y = context.getScaledWindowHeight() - 46;
		boolean performance = DistortionGuitarItem.performance(client.player.getMainHandStack());
		Text mode = Text.translatable(performance ? "hud.soundwave.mode_performance" : "hud.soundwave.mode_battle",
				modeKey.getBoundKeyLocalizedText());
		context.drawTextWithShadow(client.textRenderer, mode, x, y - 11, performance ? 0xFF8FE8FF : 0xFFFF8A80);
		boolean seated = client.player.getVehicle() instanceof DrumSeatEntity;
		if (!seated) {
			context.drawTextWithShadow(client.textRenderer, Text.translatable("hud.soundwave.drum_deploy"), x, y, 0xFFD8E4F0);
		} else {
			int beat = passed > DrumConfig.GROOVE_KEEP ? 0 : Math.floorMod(state.chord(), 4);
			Text next = Text.translatable("hud.soundwave.drum_beat",
					Text.translatable("hud.soundwave.drum_" + DrumSounds.BEAT_NAMES[beat].toLowerCase(java.util.Locale.ROOT)));
			context.drawTextWithShadow(client.textRenderer, next, x, y, 0xFFD8E4F0);
		}
		// 한 마디 4박: 지금 칠 박이 밝다.
		context.fill(x, y + 11, x + 4 * 9 + 3, y + 19, 0x90000000);
		int beat = seated && passed <= DrumConfig.GROOVE_KEEP ? Math.floorMod(state.chord(), 4) : -1;
		for (int i = 0; i < 4; i++) {
			int color = i == beat ? 0xFFFFFFFF : i % 2 == 0 ? 0xFF6F7C90 : 0xFF3A3E48;
			context.fill(x + 2 + i * 9, y + 13, x + 10 + i * 9, y + 17, color);
		}
		int crash = Math.max(0, state.pinch() - passed);
		int solo = Math.max(0, state.solo() - passed);
		int playing = Math.max(0, state.playing() - passed);
		Text crashText = Text.translatable("hud.soundwave.drum_crash").append(crash > 0 ? " " + seconds(crash) : " ✔");
		context.drawTextWithShadow(client.textRenderer, crashText, x, y + 22, crash > 0 ? 0xFF808890 : 0xFFE8F2FF);
		Text soloText = playing > 0 ? Text.translatable("hud.soundwave.drum_playing")
				: Text.translatable("hud.soundwave.drum_solo", soloKey.getBoundKeyLocalizedText())
						.append(solo > 0 ? " " + seconds(solo) : " ✔");
		int sx = x + client.textRenderer.getWidth(crashText) + 8;
		boolean fits = sx + client.textRenderer.getWidth(soloText) <= screenW - 2;
		context.drawTextWithShadow(client.textRenderer, soloText, fits ? sx : x, fits ? y + 22 : y + 32,
				playing > 0 ? 0xFFFFF4A0 : solo > 0 ? 0xFF808890 : 0xFFFFD36A);
	}

	/** 신디사이저: 모드, 다음 음 (펼쳤으면 리프 4칸), 코드 스탭·솔로 대기 */
	private static void synthHud(DrawContext context, MinecraftClient client) {
		GuitarStatePayload state = (SoundwaveClient.state.flags() & 32) != 0 ? SoundwaveClient.state
				: new GuitarStatePayload(0, 0, 32, 0, 0, 0);
		int passed = clientTicks - stateAge;
		int screenW = context.getScaledWindowWidth();
		int x = screenW / 2 + 97 + (client.player.getMainArm() == Arm.LEFT ? 29 : 0);
		int y = context.getScaledWindowHeight() - 46;
		boolean performance = DistortionGuitarItem.performance(client.player.getMainHandStack());
		Text mode = Text.translatable(performance ? "hud.soundwave.mode_performance" : "hud.soundwave.mode_battle",
				modeKey.getBoundKeyLocalizedText());
		context.drawTextWithShadow(client.textRenderer, mode, x, y - 11, performance ? 0xFF8FE8FF : 0xFFFF8A80);
		boolean on = client.player.getVehicle() instanceof SynthStandEntity;
		int next = on && passed > SynthConfig.LEAD_KEEP ? 0 : state.chord();
		String[] names = on ? SynthSounds.LEAD_NAMES : SynthSounds.MINI_NAMES;
		Text line = on ? Text.translatable("hud.soundwave.note", names[Math.floorMod(next, names.length)])
				: Text.translatable("hud.soundwave.synth_deploy");
		context.drawTextWithShadow(client.textRenderer, line, x, y, next == 3 && on ? 0xFFFFFFFF : 0xFFD8E4F0);
		context.fill(x, y + 11, x + 4 * 9 + 3, y + 19, 0x90000000);
		for (int i = 0; i < 4; i++) {
			int color = on && i == Math.floorMod(next, 4) ? (i == 3 ? 0xFFFFF4A0 : 0xFFFFFFFF) : 0xFF3A3E48;
			context.fill(x + 2 + i * 9, y + 13, x + 10 + i * 9, y + 17, color);
		}
		int stab = Math.max(0, state.pinch() - passed);
		int solo = Math.max(0, state.solo() - passed);
		int playing = Math.max(0, state.playing() - passed);
		Text stabText = Text.translatable("hud.soundwave.synth_stab").append(stab > 0 ? " " + seconds(stab) : " ✔");
		context.drawTextWithShadow(client.textRenderer, stabText, x, y + 22, stab > 0 ? 0xFF808890 : 0xFFE8F2FF);
		Text soloText = playing > 0 ? Text.translatable("hud.soundwave.synth_playing")
				: Text.translatable("hud.soundwave.synth_solo", soloKey.getBoundKeyLocalizedText())
						.append(solo > 0 ? " " + seconds(solo) : " ✔");
		int sx = x + client.textRenderer.getWidth(stabText) + 8;
		boolean fits = sx + client.textRenderer.getWidth(soloText) <= screenW - 2;
		context.drawTextWithShadow(client.textRenderer, soloText, fits ? sx : x, fits ? y + 22 : y + 32,
				playing > 0 ? 0xFFFFF4A0 : solo > 0 ? 0xFF808890 : 0xFFFFD36A);
	}

	/** DJ: 모드, 다음 레이어 (펼쳤으면 루프 4칸), 스크래치·라이브 드롭 대기 */
	private static void djHud(DrawContext context, MinecraftClient client) {
		GuitarStatePayload state = (SoundwaveClient.state.flags() & 256) != 0 ? SoundwaveClient.state
				: new GuitarStatePayload(0, 0, 256, 0, 0, 0);
		int passed = clientTicks - stateAge;
		int screenW = context.getScaledWindowWidth();
		int x = screenW / 2 + 97 + (client.player.getMainArm() == Arm.LEFT ? 29 : 0);
		int y = context.getScaledWindowHeight() - 46;
		boolean performance = DistortionGuitarItem.performance(client.player.getMainHandStack());
		Text mode = Text.translatable(performance ? "hud.soundwave.mode_performance" : "hud.soundwave.mode_battle",
				modeKey.getBoundKeyLocalizedText());
		context.drawTextWithShadow(client.textRenderer, mode, x, y - 11, performance ? 0xFF8FE8FF : 0xFFFF8A80);
		boolean on = client.player.getVehicle() instanceof DjStandEntity;
		int next = on && passed > DjConfig.PAD_KEEP ? 0 : state.chord();
		String layer = DjSounds.PAD_NAMES[Math.floorMod(next, DjSounds.PAD_NAMES.length)].toLowerCase(java.util.Locale.ROOT);
		Text line = on ? Text.translatable("hud.soundwave.dj_layer", Text.translatable("hud.soundwave.dj_" + layer))
				: Text.translatable("hud.soundwave.dj_deploy");
		context.drawTextWithShadow(client.textRenderer, line, x, y, next == 3 && on ? 0xFFFFFFFF : 0xFFD8E4F0);
		context.fill(x, y + 11, x + 4 * 9 + 3, y + 19, 0x90000000);
		for (int i = 0; i < 4; i++) {
			int color = on && i == Math.floorMod(next, 4) ? (i == 3 ? 0xFFFFF4A0 : 0xFFFFFFFF) : 0xFF3A3E48;
			context.fill(x + 2 + i * 9, y + 13, x + 10 + i * 9, y + 17, color);
		}
		int scratch = Math.max(0, state.pinch() - passed);
		int solo = Math.max(0, state.solo() - passed);
		int playing = Math.max(0, state.playing() - passed);
		Text scratchText = Text.translatable("hud.soundwave.dj_scratch").append(scratch > 0 ? " " + seconds(scratch) : " ✔");
		context.drawTextWithShadow(client.textRenderer, scratchText, x, y + 22, scratch > 0 ? 0xFF808890 : 0xFFE8F2FF);
		Text soloText = playing > 0 ? Text.translatable("hud.soundwave.dj_playing")
				: Text.translatable("hud.soundwave.dj_solo", soloKey.getBoundKeyLocalizedText())
						.append(solo > 0 ? " " + seconds(solo) : " ✔");
		int sx = x + client.textRenderer.getWidth(scratchText) + 8;
		boolean fits = sx + client.textRenderer.getWidth(soloText) <= screenW - 2;
		context.drawTextWithShadow(client.textRenderer, soloText, fits ? sx : x, fits ? y + 22 : y + 32,
				playing > 0 ? 0xFFFFF4A0 : solo > 0 ? 0xFF808890 : 0xFFFFD36A);
	}

	/** 보컬: 모드, 다음 음 (스탠드면 연타 4칸), 샤우트·피날레 대기 */
	private static void vocalHud(DrawContext context, MinecraftClient client) {
		GuitarStatePayload state = (SoundwaveClient.state.flags() & 512) != 0 ? SoundwaveClient.state
				: new GuitarStatePayload(0, 0, 512, 0, 0, 0);
		int passed = clientTicks - stateAge;
		int screenW = context.getScaledWindowWidth();
		int x = screenW / 2 + 97 + (client.player.getMainArm() == Arm.LEFT ? 29 : 0);
		int y = context.getScaledWindowHeight() - 46;
		boolean performance = DistortionGuitarItem.performance(client.player.getMainHandStack());
		Text mode = Text.translatable(performance ? "hud.soundwave.mode_performance" : "hud.soundwave.mode_battle",
				modeKey.getBoundKeyLocalizedText());
		context.drawTextWithShadow(client.textRenderer, mode, x, y - 11, performance ? 0xFF8FE8FF : 0xFFFF8A80);
		boolean on = client.player.getVehicle() instanceof VocalStandEntity;
		int next = on && passed > VocalConfig.NOTE_KEEP ? 0 : state.chord();
		Text line = Text.translatable("hud.soundwave.note", VocalSounds.NOTE_NAMES[Math.floorMod(next, VocalSounds.NOTE_NAMES.length)]);
		if (!on) {
			line = Text.translatable("hud.soundwave.vocal_deploy");
		}
		context.drawTextWithShadow(client.textRenderer, line, x, y, next == 3 && on ? 0xFFFFFFFF : 0xFFD8E4F0);
		context.fill(x, y + 11, x + 4 * 9 + 3, y + 19, 0x90000000);
		for (int i = 0; i < 4; i++) {
			int color = on && i == Math.floorMod(next, 4) ? (i == 3 ? 0xFFFFF4A0 : 0xFFFFFFFF) : 0xFF3A3E48;
			context.fill(x + 2 + i * 9, y + 13, x + 10 + i * 9, y + 17, color);
		}
		int shout = Math.max(0, state.pinch() - passed);
		int solo = Math.max(0, state.solo() - passed);
		int playing = Math.max(0, state.playing() - passed);
		Text shoutText = Text.translatable("hud.soundwave.vocal_shout").append(shout > 0 ? " " + seconds(shout) : " ✔");
		context.drawTextWithShadow(client.textRenderer, shoutText, x, y + 22, shout > 0 ? 0xFF808890 : 0xFFE8F2FF);
		Text soloText = playing > 0 ? Text.translatable("hud.soundwave.vocal_playing")
				: Text.translatable("hud.soundwave.vocal_solo", soloKey.getBoundKeyLocalizedText())
						.append(solo > 0 ? " " + seconds(solo) : " ✔");
		int sx = x + client.textRenderer.getWidth(shoutText) + 8;
		boolean fits = sx + client.textRenderer.getWidth(soloText) <= screenW - 2;
		context.drawTextWithShadow(client.textRenderer, soloText, fits ? sx : x, fits ? y + 22 : y + 32,
				playing > 0 ? 0xFFFFF4A0 : solo > 0 ? 0xFF808890 : 0xFFFFD36A);
	}

	/** 바이올린: 모드, 다음 음 (스피카토 4칸), 홀드 중이면 크레셴도 칸, 피치카토·카덴차 대기 */
	private static void violinHud(DrawContext context, MinecraftClient client) {
		GuitarStatePayload state = (SoundwaveClient.state.flags() & 64) != 0 ? SoundwaveClient.state
				: new GuitarStatePayload(0, 0, 64, 0, 0, 0);
		int passed = clientTicks - stateAge;
		int screenW = context.getScaledWindowWidth();
		int x = screenW / 2 + 97 + (client.player.getMainArm() == Arm.LEFT ? 29 : 0);
		int y = context.getScaledWindowHeight() - 46;
		boolean performance = DistortionGuitarItem.performance(client.player.getMainHandStack());
		Text mode = Text.translatable(performance ? "hud.soundwave.mode_performance" : "hud.soundwave.mode_battle",
				modeKey.getBoundKeyLocalizedText());
		context.drawTextWithShadow(client.textRenderer, mode, x, y - 11, performance ? 0xFF8FE8FF : 0xFFFF8A80);
		boolean charging = client.player.isUsingItem() && client.player.getActiveItem().isOf(SoundwaveMod.CONCERT_VIOLIN)
				&& client.player.getItemUseTime() >= ViolinConfig.TAP_TICKS;
		int next = passed > ViolinConfig.SPICCATO_KEEP ? 0 : Math.floorMod(state.chord(), 4);
		Text line = charging ? Text.translatable("hud.soundwave.violin_charge")
				: Text.translatable("hud.soundwave.note", ViolinSounds.SPICCATO_NAMES[next]);
		context.drawTextWithShadow(client.textRenderer, line, x, y, next == 3 && !charging ? 0xFFFFFFFF : 0xFFD8E4F0);
		if (charging) { // 크레셴도: 모은 단계 (10칸)
			int cells = ViolinConfig.CHARGE_MAX;
			int charge = Math.min(cells, state.tension());
			context.fill(x, y + 11, x + cells * 6 + 3, y + 19, 0x90000000);
			for (int i = 0; i < cells; i++) {
				int color = i >= charge ? 0xFF3A3E48 : charge >= cells ? 0xFFFFFFFF : 0xFFB8D8FF;
				context.fill(x + 2 + i * 6, y + 13, x + 7 + i * 6, y + 17, color);
			}
		} else {
			context.fill(x, y + 11, x + 4 * 9 + 3, y + 19, 0x90000000);
			for (int i = 0; i < 4; i++) {
				int color = i == next ? (i == 3 ? 0xFFFFF4A0 : 0xFFFFFFFF) : 0xFF3A3E48;
				context.fill(x + 2 + i * 9, y + 13, x + 10 + i * 9, y + 17, color);
			}
		}
		int pizz = Math.max(0, state.pinch() - passed);
		int solo = Math.max(0, state.solo() - passed);
		int playing = Math.max(0, state.playing() - passed);
		Text pizzText = Text.translatable("hud.soundwave.violin_pizz").append(pizz > 0 ? " " + seconds(pizz) : " ✔");
		context.drawTextWithShadow(client.textRenderer, pizzText, x, y + 22, pizz > 0 ? 0xFF808890 : 0xFFE8F2FF);
		Text soloText = playing > 0 ? Text.translatable("hud.soundwave.violin_playing")
				: Text.translatable("hud.soundwave.violin_solo", soloKey.getBoundKeyLocalizedText())
						.append(solo > 0 ? " " + seconds(solo) : " ✔");
		int sx = x + client.textRenderer.getWidth(pizzText) + 8;
		boolean fits = sx + client.textRenderer.getWidth(soloText) <= screenW - 2;
		context.drawTextWithShadow(client.textRenderer, soloText, fits ? sx : x, fits ? y + 22 : y + 32,
				playing > 0 ? 0xFFFFF4A0 : solo > 0 ? 0xFF808890 : 0xFFFFD36A);
	}

	/** 알토 색소폰: 모드, 다음 음 (스타카토 4칸), 홀드 중이면 오버블로우 칸, 블래스트·피날레 대기 */
	private static void altoHud(DrawContext context, MinecraftClient client) {
		GuitarStatePayload state = (SoundwaveClient.state.flags() & 128) != 0 ? SoundwaveClient.state
				: new GuitarStatePayload(0, 0, 128, 0, 0, 0);
		int passed = clientTicks - stateAge;
		int screenW = context.getScaledWindowWidth();
		int x = screenW / 2 + 97 + (client.player.getMainArm() == Arm.LEFT ? 29 : 0);
		int y = context.getScaledWindowHeight() - 46;
		boolean performance = DistortionGuitarItem.performance(client.player.getMainHandStack());
		Text mode = Text.translatable(performance ? "hud.soundwave.mode_performance" : "hud.soundwave.mode_battle",
				modeKey.getBoundKeyLocalizedText());
		context.drawTextWithShadow(client.textRenderer, mode, x, y - 11, performance ? 0xFF8FE8FF : 0xFFFF8A80);
		boolean charging = client.player.isUsingItem() && client.player.getActiveItem().isOf(SoundwaveMod.ALTO_SAXOPHONE)
				&& client.player.getItemUseTime() >= AltoSaxConfig.TAP_TICKS;
		int next = passed > AltoSaxConfig.STACCATO_KEEP ? 0 : Math.floorMod(state.chord(), 4);
		Text line = charging ? Text.translatable("hud.soundwave.alto_sax_charge")
				: Text.translatable("hud.soundwave.note", AltoSaxSounds.STACCATO_NAMES[next]);
		context.drawTextWithShadow(client.textRenderer, line, x, y, next == 3 && !charging ? 0xFFFFFFFF : 0xFFD8E4F0);
		if (charging) { // 오버블로우: 모은 단계 (10칸)
			int cells = AltoSaxConfig.CHARGE_MAX;
			int charge = Math.min(cells, state.tension());
			context.fill(x, y + 11, x + cells * 6 + 3, y + 19, 0x90000000);
			for (int i = 0; i < cells; i++) {
				int color = i >= charge ? 0xFF3A3E48 : charge >= cells ? 0xFFFFFFFF : 0xFFB8D8FF;
				context.fill(x + 2 + i * 6, y + 13, x + 7 + i * 6, y + 17, color);
			}
		} else {
			context.fill(x, y + 11, x + 4 * 9 + 3, y + 19, 0x90000000);
			for (int i = 0; i < 4; i++) {
				int color = i == next ? (i == 3 ? 0xFFFFF4A0 : 0xFFFFFFFF) : 0xFF3A3E48;
				context.fill(x + 2 + i * 9, y + 13, x + 10 + i * 9, y + 17, color);
			}
		}
		int blast = Math.max(0, state.pinch() - passed);
		int solo = Math.max(0, state.solo() - passed);
		int playing = Math.max(0, state.playing() - passed);
		Text blastText = Text.translatable("hud.soundwave.alto_sax_blast").append(blast > 0 ? " " + seconds(blast) : " ✔");
		context.drawTextWithShadow(client.textRenderer, blastText, x, y + 22, blast > 0 ? 0xFF808890 : 0xFFE8F2FF);
		Text soloText = playing > 0 ? Text.translatable("hud.soundwave.alto_sax_playing")
				: Text.translatable("hud.soundwave.alto_sax_solo", soloKey.getBoundKeyLocalizedText())
						.append(solo > 0 ? " " + seconds(solo) : " ✔");
		int sx = x + client.textRenderer.getWidth(blastText) + 8;
		boolean fits = sx + client.textRenderer.getWidth(soloText) <= screenW - 2;
		context.drawTextWithShadow(client.textRenderer, soloText, fits ? sx : x, fits ? y + 22 : y + 32,
				playing > 0 ? 0xFFFFF4A0 : solo > 0 ? 0xFF808890 : 0xFFFFD36A);
	}

	private static String seconds(int ticks) {
		return String.format("%.1fs", ticks / 20.0F);
	}
}
