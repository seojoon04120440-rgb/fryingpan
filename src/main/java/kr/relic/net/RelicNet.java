package kr.relic.net;

import kr.relic.RelicMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;

/** 서버와 클라이언트가 주고받는 신호 */
public final class RelicNet {
	private RelicNet() {
	}

	public static void register() {
		PayloadTypeRegistry.playC2S().register(SwingPayload.ID, SwingPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(UltimatePayload.ID, UltimatePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SkillStatePayload.ID, SkillStatePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ScreenFxPayload.ID, ScreenFxPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(StylePayload.ID, StylePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(MotionPayload.ID, MotionPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(DialoguePayload.ID, DialoguePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(CutscenePayload.ID, CutscenePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ShakePayload.ID, ShakePayload.CODEC);
	}

	/** 접속이 이 신호를 받을 수 있을 때만 보낸다 (게임 테스트의 가짜 플레이어 대비) */
	public static void send(ServerPlayerEntity player, CustomPayload payload) {
		if (ServerPlayNetworking.canSend(player, payload.getId())) {
			ServerPlayNetworking.send(player, payload);
		}
	}

	/** 이 엔티티를 보고 있는 다른 사람들에게 (본인 제외) */
	public static void sendToTracking(Entity entity, CustomPayload payload) {
		for (ServerPlayerEntity other : PlayerLookup.tracking(entity)) {
			if (other != entity) {
				send(other, payload);
			}
		}
	}

	/** 본인 + 보고 있는 사람들 */
	public static void sendToSelfAndTracking(ServerPlayerEntity player, CustomPayload payload) {
		send(player, payload);
		sendToTracking(player, payload);
	}

	/**
	 * 클라이언트 → 서버: 이 검으로 공격 키를 눌렀다.
	 * motion 은 클라이언트가 이미 재생한 모션(Motion 번호), miss 는 아무것도 맞히지 않았는가.
	 * 서버는 헛스윙 기록과, 다른 사람 화면에 같은 모션을 보여 주는 데 쓴다.
	 */
	public record SwingPayload(int motion, boolean miss) implements CustomPayload {
		public static final Id<SwingPayload> ID = new Id<>(RelicMod.id("swing"));
		public static final PacketCodec<RegistryByteBuf, SwingPayload> CODEC = PacketCodec.tuple(
				PacketCodecs.VAR_INT, SwingPayload::motion, PacketCodecs.BOOLEAN, SwingPayload::miss, SwingPayload::new);

		@Override
		public Id<? extends CustomPayload> getId() {
			return ID;
		}
	}

	/** 클라이언트 → 서버: 궁극기 키 (기본 X). second = 웅크리고 누름 (Lv.5 두 번째 궁극기) */
	public record UltimatePayload(boolean second) implements CustomPayload {
		public static final Id<UltimatePayload> ID = new Id<>(RelicMod.id("ultimate"));
		public static final PacketCodec<RegistryByteBuf, UltimatePayload> CODEC = PacketCodec.tuple(
				PacketCodecs.BOOLEAN, UltimatePayload::second, UltimatePayload::new);

		@Override
		public Id<? extends CustomPayload> getId() {
			return ID;
		}
	}

	/** 서버 → 본인: 남은 재사용 대기 (틱) [대시, 궁극기, 두 번째 궁극기] */
	public record SkillStatePayload(int dashCooldown, int ultCooldown, int ult2Cooldown) implements CustomPayload {
		public static final Id<SkillStatePayload> ID = new Id<>(RelicMod.id("skill_state"));
		public static final PacketCodec<RegistryByteBuf, SkillStatePayload> CODEC = PacketCodec.tuple(
				PacketCodecs.VAR_INT, SkillStatePayload::dashCooldown, PacketCodecs.VAR_INT, SkillStatePayload::ultCooldown,
				PacketCodecs.VAR_INT, SkillStatePayload::ult2Cooldown, SkillStatePayload::new);

		@Override
		public Id<? extends CustomPayload> getId() {
			return ID;
		}
	}

	/** 서버 → 클라이언트: 이 플레이어에게 모션 재생 (stop 이면 그 반복 모션을 멈춤) */
	public record MotionPayload(int entityId, int motion, boolean stop) implements CustomPayload {
		public static final Id<MotionPayload> ID = new Id<>(RelicMod.id("motion"));
		public static final PacketCodec<RegistryByteBuf, MotionPayload> CODEC = PacketCodec.tuple(
				PacketCodecs.VAR_INT, MotionPayload::entityId, PacketCodecs.VAR_INT, MotionPayload::motion,
				PacketCodecs.BOOLEAN, MotionPayload::stop, MotionPayload::new);

		@Override
		public Id<? extends CustomPayload> getId() {
			return ID;
		}
	}

	/**
	 * 서버 → 본인: 검의 대사 한 줄.
	 * stage 는 말한 검의 단계(색·잡음 효과), ticks 는 화면에 남는 시간, style 비트: 1 잡음(글리치), 2 크게(시스템 메시지),
	 * 4 번역 키 (text = "키" 또는 "키|인자의 번역 키": 서버는 모드 번역 파일이 없어 클라이언트가 번역한다)
	 */
	public record DialoguePayload(int stage, String speaker, String text, int ticks, int style) implements CustomPayload {
		public static final int GLITCH = 1;
		public static final int SYSTEM = 2;
		public static final int TRANSLATE = 4;
		public static final Id<DialoguePayload> ID = new Id<>(RelicMod.id("dialogue"));
		public static final PacketCodec<RegistryByteBuf, DialoguePayload> CODEC = PacketCodec.tuple(
				PacketCodecs.VAR_INT, DialoguePayload::stage, PacketCodecs.STRING, DialoguePayload::speaker,
				PacketCodecs.STRING, DialoguePayload::text,
				PacketCodecs.VAR_INT, DialoguePayload::ticks, PacketCodecs.VAR_INT, DialoguePayload::style,
				DialoguePayload::new);

		@Override
		public Id<? extends CustomPayload> getId() {
			return ID;
		}
	}

	/**
	 * 서버 → 본인: 컷신 시작/끝. kind 0 발도, 1 진화, -1 강제 종료.
	 * (x, y, z) 는 카메라가 바라볼 곳(꽂힌 검), yaw 는 검이 플레이어를 보는 방향.
	 */
	public record CutscenePayload(int kind, double x, double y, double z, float yaw) implements CustomPayload {
		public static final int DRAW = 0;
		public static final int EVOLVE = 1;
		public static final int STOP = -1;
		public static final Id<CutscenePayload> ID = new Id<>(RelicMod.id("cutscene"));
		public static final PacketCodec<RegistryByteBuf, CutscenePayload> CODEC = PacketCodec.tuple(
				PacketCodecs.VAR_INT, CutscenePayload::kind, PacketCodecs.DOUBLE, CutscenePayload::x,
				PacketCodecs.DOUBLE, CutscenePayload::y, PacketCodecs.DOUBLE, CutscenePayload::z,
				PacketCodecs.FLOAT, CutscenePayload::yaw, CutscenePayload::new);

		@Override
		public Id<? extends CustomPayload> getId() {
			return ID;
		}
	}

	/**
	 * 서버 → 본인: 화면 효과. kind: 0 섬광(가득 찼다가 사라짐), 1 가장자리 물들임(그동안 유지), 2 시간 정지(흑백 + 가장자리),
	 * 3 맥박(가장자리가 두근거림)
	 */
	public record ScreenFxPayload(int kind, int color, int ticks) implements CustomPayload {
		public static final int FLASH = 0;
		public static final int VIGNETTE = 1;
		public static final int TIMESTOP = 2;
		public static final int PULSE = 3;
		public static final Id<ScreenFxPayload> ID = new Id<>(RelicMod.id("screen_fx"));
		public static final PacketCodec<RegistryByteBuf, ScreenFxPayload> CODEC = PacketCodec.tuple(
				PacketCodecs.VAR_INT, ScreenFxPayload::kind, PacketCodecs.INTEGER, ScreenFxPayload::color,
				PacketCodecs.VAR_INT, ScreenFxPayload::ticks, ScreenFxPayload::new);

		@Override
		public Id<? extends CustomPayload> getId() {
			return ID;
		}
	}

	/** 서버 → 본인: 스타일 랭크 (0 D … 6 SSS), 다음 랭크까지 진행(0~1), 연속 타수 */
	public record StylePayload(int rank, float progress, int combo) implements CustomPayload {
		public static final Id<StylePayload> ID = new Id<>(RelicMod.id("style"));
		public static final PacketCodec<RegistryByteBuf, StylePayload> CODEC = PacketCodec.tuple(
				PacketCodecs.VAR_INT, StylePayload::rank, PacketCodecs.FLOAT, StylePayload::progress,
				PacketCodecs.VAR_INT, StylePayload::combo, StylePayload::new);

		@Override
		public Id<? extends CustomPayload> getId() {
			return ID;
		}
	}

	/** 서버 → 본인: 화면 흔들림 (세기 0~1, 길이 틱). 접근성의 '피해 기울임' 설정을 따른다 */
	public record ShakePayload(float strength, int ticks) implements CustomPayload {
		public static final Id<ShakePayload> ID = new Id<>(RelicMod.id("shake"));
		public static final PacketCodec<RegistryByteBuf, ShakePayload> CODEC = PacketCodec.tuple(
				PacketCodecs.FLOAT, ShakePayload::strength, PacketCodecs.VAR_INT, ShakePayload::ticks, ShakePayload::new);

		@Override
		public Id<? extends CustomPayload> getId() {
			return ID;
		}
	}
}
