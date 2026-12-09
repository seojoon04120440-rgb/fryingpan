package kr.chainsaw;

import java.util.UUID;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockPos;

/** 서버와 클라이언트가 주고받는 신호 */
public final class CsmNet {
	private CsmNet() {
	}

	static void register() {
		PayloadTypeRegistry.playC2S().register(TransformPayload.ID, TransformPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(SpinPayload.ID, SpinPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(FormSyncPayload.ID, FormSyncPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(FormAnimPayload.ID, FormAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(FormStatePayload.ID, FormStatePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(CutscenePayload.ID, CutscenePayload.CODEC);
	}

	/** 클라이언트 → 서버: 시동줄 키(변신/해제) */
	public record TransformPayload() implements CustomPayload {
		public static final TransformPayload INSTANCE = new TransformPayload();
		public static final Id<TransformPayload> ID = new Id<>(ChainsawMod.id("transform"));
		public static final PacketCodec<RegistryByteBuf, TransformPayload> CODEC = PacketCodec.unit(INSTANCE);

		@Override
		public Id<? extends CustomPayload> getId() {
			return ID;
		}
	}

	/** 클라이언트 → 서버: 변신 중 빈손 우클릭 (회전 베기) */
	public record SpinPayload() implements CustomPayload {
		public static final SpinPayload INSTANCE = new SpinPayload();
		public static final Id<SpinPayload> ID = new Id<>(ChainsawMod.id("spin"));
		public static final PacketCodec<RegistryByteBuf, SpinPayload> CODEC = PacketCodec.unit(INSTANCE);

		@Override
		public Id<? extends CustomPayload> getId() {
			return ID;
		}
	}

	/** 서버 → 클라이언트: 이 플레이어가 변신했는지 (모습 바꾸기용) */
	public record FormSyncPayload(UUID player, int on) implements CustomPayload {
		public static final Id<FormSyncPayload> ID = new Id<>(ChainsawMod.id("form_sync"));
		public static final PacketCodec<RegistryByteBuf, FormSyncPayload> CODEC = PacketCodec.tuple(
				Uuids.PACKET_CODEC, FormSyncPayload::player, PacketCodecs.VAR_INT, FormSyncPayload::on,
				FormSyncPayload::new);

		@Override
		public Id<? extends CustomPayload> getId() {
			return ID;
		}
	}

	/** 서버 → 클라이언트: 변신한 모습의 동작 (Form.ANIMS 의 번호) */
	public record FormAnimPayload(int entityId, int anim) implements CustomPayload {
		public static final Id<FormAnimPayload> ID = new Id<>(ChainsawMod.id("form_anim"));
		public static final PacketCodec<RegistryByteBuf, FormAnimPayload> CODEC = PacketCodec.tuple(
				PacketCodecs.VAR_INT, FormAnimPayload::entityId, PacketCodecs.VAR_INT, FormAnimPayload::anim,
				FormAnimPayload::new);

		@Override
		public Id<? extends CustomPayload> getId() {
			return ID;
		}
	}

	/** 서버 → 본인: 계약 단계, 피 게이지, 변신 여부, 회전 베기 남은 틱 */
	public record FormStatePayload(int stage, int blood, int transformed, int spinCooldown) implements CustomPayload {
		public static final Id<FormStatePayload> ID = new Id<>(ChainsawMod.id("form_state"));
		public static final PacketCodec<RegistryByteBuf, FormStatePayload> CODEC = PacketCodec.tuple(
				PacketCodecs.VAR_INT, FormStatePayload::stage, PacketCodecs.VAR_INT, FormStatePayload::blood,
				PacketCodecs.VAR_INT, FormStatePayload::transformed, PacketCodecs.VAR_INT, FormStatePayload::spinCooldown,
				FormStatePayload::new);

		@Override
		public Id<? extends CustomPayload> getId() {
			return ID;
		}
	}

	/** 서버 → 본인: 각성 컷신 시작 (쓰레기통 위치, 쓰레기통이 보는 방향 Direction.getId) */
	public record CutscenePayload(BlockPos can, int facing) implements CustomPayload {
		public static final Id<CutscenePayload> ID = new Id<>(ChainsawMod.id("cutscene"));
		public static final PacketCodec<RegistryByteBuf, CutscenePayload> CODEC = PacketCodec.tuple(
				BlockPos.PACKET_CODEC, CutscenePayload::can, PacketCodecs.VAR_INT, CutscenePayload::facing,
				CutscenePayload::new);

		@Override
		public Id<? extends CustomPayload> getId() {
			return ID;
		}
	}
}
