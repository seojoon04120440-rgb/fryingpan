package kr.soundwave.client;

import kr.soundwave.Instruments;
import kr.soundwave.SoundwaveMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.Identifier;
import org.joml.Vector3f;

/**
 * 3인칭: 기타를 든 사람은 스트랩으로 몸 앞에 기타를 메고 있다 (손에 든 아이템은 그리지 않는다).
 * 스트랩은 저음 쪽 뿔 끝 → 왼쪽 어깨 위 → 등을 가로질러 → 오른쪽 허리 → 바디 아래 끝으로 이어진다.
 * F(손 바꾸기)로 기타를 왼손 칸에 넣으면 긱백에 넣어 백팩처럼 두 어깨끈으로 등에 멘다.
 */
final class GuitarFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
	private static final Identifier STRAP = SoundwaveMod.id("textures/entity/guitar_strap.png");
	private static final float STRAP_WIDTH = 1.3F;

	GuitarFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
		super(context);
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			PlayerEntityRenderState state, float limbAngle, float limbDistance) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (state.invisible || client.world == null || !(client.world.getEntityById(state.id) instanceof PlayerEntity player)
				|| player.isSpectator()) {
			return;
		}
		if (player.getMainHandStack().isOf(SoundwaveMod.FULL_DRUM_KIT)
				&& player instanceof net.minecraft.client.network.AbstractClientPlayerEntity drummer) {
			// 드럼: 두 손에 스틱 (세트는 펼쳤을 때 DrumKitRenderer 가 그린다)
			dev.kosmx.playerAnim.api.layered.AnimationStack anim = DrumSticks.stack(drummer);
			float tickDelta = client.getRenderTickCounter().getTickDelta(false);
			DrumSticks.render(matrices, vertexConsumers, light, drummer, anim, this.getContextModel().rightArm, true, tickDelta);
			DrumSticks.render(matrices, vertexConsumers, light, drummer, anim, this.getContextModel().leftArm, false, tickDelta);
		}
		if (player.getMainHandStack().isOf(SoundwaveMod.STAGE_SYNTH) && !(player.getVehicle() instanceof kr.soundwave.SynthStandEntity)
				&& player instanceof net.minecraft.client.network.AbstractClientPlayerEntity keys) {
			// 신디사이저 (펼치지 않았을 때): 왼손에 미니 건반
			SynthProps.renderMini(matrices, vertexConsumers, light, keys, DrumSticks.stack(keys),
					this.getContextModel().leftArm, client.getRenderTickCounter().getTickDelta(false));
		}
		if (player.getMainHandStack().isOf(SoundwaveMod.CONCERT_VIOLIN) && GuitarAnimations.holding(player)
				&& player instanceof net.minecraft.client.network.AbstractClientPlayerEntity violinist) {
			// 바이올린: 턱 아래 왼쪽 가슴 위에 바이올린, 오른손에 활
			ViolinProps.render(matrices, vertexConsumers, light, violinist, DrumSticks.stack(violinist),
					this.getContextModel().body, this.getContextModel().rightArm, this.getContextModel().leftArm,
					client.getRenderTickCounter().getTickDelta(false));
		}
		if (player.getMainHandStack().isOf(SoundwaveMod.ALTO_SAXOPHONE) && GuitarAnimations.holding(player)
				&& player instanceof net.minecraft.client.network.AbstractClientPlayerEntity saxophonist) {
			// 알토 색소폰: 넥 스트랩에 걸고 입에 문다
			SaxProps.render(matrices, vertexConsumers, light, saxophonist, DrumSticks.stack(saxophonist),
					this.getContextModel().body, client.getRenderTickCounter().getTickDelta(false));
		}
		if (player.getOffHandStack().isOf(SoundwaveMod.ALTO_SAXOPHONE) && !player.isSleeping()
				&& player instanceof net.minecraft.client.network.AbstractClientPlayerEntity saxCarrier) {
			if (Instruments.isInstrument(player.getMainHandStack())) {
				matrices.push();
				this.getContextModel().body.rotate(matrices);
				backpackStraps(matrices, vertexConsumers, light);
				SaxProps.renderCaseOnBack(matrices, vertexConsumers, light, saxCarrier);
				matrices.pop();
			} else {
				SaxProps.renderCaseInHand(matrices, vertexConsumers, light, saxCarrier, this.getContextModel().leftArm);
			}
		}
		if (player.getOffHandStack().isOf(SoundwaveMod.CONCERT_VIOLIN) && !player.isSleeping()
				&& player instanceof net.minecraft.client.network.AbstractClientPlayerEntity carrier) {
			// F 로 왼손 칸에 넣은 바이올린: 하드케이스를 왼손에 (오른손이 악기라 왼손이 바쁘면 등에)
			if (Instruments.isInstrument(player.getMainHandStack())) {
				matrices.push();
				this.getContextModel().body.rotate(matrices);
				backpackStraps(matrices, vertexConsumers, light);
				ViolinProps.renderCaseOnBack(matrices, vertexConsumers, light, carrier);
				matrices.pop();
			} else {
				ViolinProps.renderCaseInHand(matrices, vertexConsumers, light, carrier, this.getContextModel().leftArm);
			}
		}
		if (player.getMainHandStack().isOf(SoundwaveMod.DJ_CONTROLLER) && !(player.getVehicle() instanceof kr.soundwave.DjStandEntity)
				&& GuitarAnimations.holding(player) && player instanceof net.minecraft.client.network.AbstractClientPlayerEntity dj) {
			// DJ (펼치지 않았을 때): 왼손에 8x8 런치패드
			DjProps.renderPad(matrices, vertexConsumers, light, dj, DrumSticks.stack(dj), this.getContextModel().leftArm,
					client.getRenderTickCounter().getTickDelta(false));
		}
		if (player.getMainHandStack().isOf(SoundwaveMod.VOCAL_MIC) && !(player.getVehicle() instanceof kr.soundwave.VocalStandEntity)
				&& GuitarAnimations.holding(player) && player instanceof net.minecraft.client.network.AbstractClientPlayerEntity singer) {
			// 보컬 (스탠드를 세우지 않았을 때): 오른손에 마이크
			VocalProps.renderMic(matrices, vertexConsumers, light, singer, DrumSticks.stack(singer),
					this.getContextModel().rightArm, client.getRenderTickCounter().getTickDelta(false));
		}
		Rig worn = Rig.of(player.getMainHandStack());
		Rig bagged = Rig.of(player.getOffHandStack());
		if (worn == null && bagged == null) {
			return;
		}
		matrices.push();
		this.getContextModel().body.rotate(matrices);
		if (bagged != null) { // F 로 왼손 칸에 넣은 악기: 긱백에 넣어 등에 멘다.
			backpackStraps(matrices, vertexConsumers, light);
			place(matrices, vertexConsumers, light, player, bagged.bag(), GuitarPose.BAG_AT, GuitarPose.bagAxes(),
					GuitarPose.BAG_SCALE, bagged.bagAnchor, bagged.bagShrink);
		}
		if (worn != null) {
			// 자세히 보기 중에는 악기를 들어 올려 굴리고 돌린다.
			float tick = GuitarAnimations.inspectTick(player.getId());
			float[] pose = tick < 0 ? null
					: GuitarPose.sample(worn.bass ? GuitarPose.BASS_INSPECT_KEYS : GuitarPose.INSPECT_KEYS, tick);
			strap(matrices, vertexConsumers, light, worn, pose);
			place(matrices, vertexConsumers, light, player, worn.display(), GuitarPose.wornAt(pose),
					pose == null ? GuitarPose.wornAxes() : GuitarPose.inspectAxes(pose), GuitarPose.WORN_SCALE,
					GuitarPose.ANCHOR, worn.shrink);
		}
		matrices.pop();
	}

	private static void place(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			PlayerEntity player, ItemStack stack, Vector3f at, Vector3f[] axes, float scale, Vector3f anchor, float shrink) {
		matrices.push();
		matrices.translate(at.x / 16.0F, at.y / 16.0F, at.z / 16.0F);
		matrices.multiply(GuitarPose.rotation(axes[0], axes[1], axes[2]));
		GuitarPose.placeModel(matrices, scale, anchor, shrink);
		MinecraftClient.getInstance().getEntityRenderDispatcher().getHeldItemRenderer().renderItem(player, stack,
				ModelTransformationMode.NONE, false, matrices, vertexConsumers, light);
		matrices.pop();
	}

	/** 긱백의 두 어깨끈: 등 위 → 어깨 위(패딩) → 가슴 앞 → 겨드랑이 → 등 아래 */
	private static void backpackStraps(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {
		for (int side = -1; side <= 1; side += 2) {
			float s = side;
			Vector3f[] points = {new Vector3f(2.3F * s, 0.8F, 2.35F), new Vector3f(2.3F * s, -0.3F, 0.0F),
					new Vector3f(2.5F * s, 1.0F, -2.3F), new Vector3f(3.0F * s, 7.8F, -2.3F),
					new Vector3f(4.3F * s, 9.4F, 0.0F), new Vector3f(3.2F * s, 10.6F, 2.35F)};
			Vector3f[] normals = {new Vector3f(0, -0.7F, 0.7F), new Vector3f(0, -0.7F, -0.7F), new Vector3f(0, 0, -1),
					new Vector3f(0.7F * s, 0, -0.7F), new Vector3f(0.7F * s, 0, 0.7F)};
			float[] widths = {1.9F, 1.9F, 1.7F, 1.0F, 1.0F};
			ribbon(matrices, vertexConsumers, light, points, normals, widths);
		}
	}

	/** 검은 나일론 스트랩: 몸 표면을 따라가는 띠 */
	private static void strap(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, Rig rig,
			float[] pose) {
		Vector3f horn = GuitarPose.worn(rig.horn, pose);
		Vector3f tail = GuitarPose.worn(rig.tail, pose);
		Vector3f[] points = {horn, new Vector3f(2.8F, -0.1F, -2.25F), new Vector3f(2.8F, -0.35F, 0.0F),
				new Vector3f(2.8F, -0.1F, 2.25F), new Vector3f(-4.25F, 12.3F, 2.25F), new Vector3f(-4.3F, 13.0F, 0.0F),
				tail};
		Vector3f[] normals = {new Vector3f(0, 0, -1), new Vector3f(0, -1, 0), new Vector3f(0, -1, 0),
				new Vector3f(0, 0, 1), new Vector3f(-1, 0, 0), new Vector3f(-0.7F, 0, -0.7F)};
		float[] widths = new float[normals.length];
		java.util.Arrays.fill(widths, STRAP_WIDTH);
		ribbon(matrices, vertexConsumers, light, points, normals, widths);
	}

	/** {점, 그 점에서 다음 점까지 띠가 붙는 몸 표면의 바깥 방향, 띠 폭} 으로 띠를 그린다. */
	static void ribbon(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			Vector3f[] points, Vector3f[] normals, float[] widths) {
		VertexConsumer consumer = vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(STRAP));
		MatrixStack.Entry entry = matrices.peek();
		for (int i = 0; i < normals.length; i++) {
			Vector3f a = points[i];
			Vector3f b = points[i + 1];
			Vector3f n = new Vector3f(normals[i]).normalize();
			Vector3f dir = new Vector3f(b).sub(a);
			if (dir.lengthSquared() < 1.0E-4F) {
				continue;
			}
			Vector3f side = new Vector3f(dir).cross(n);
			if (side.lengthSquared() < 1.0E-6F) {
				continue;
			}
			side.normalize().mul(widths[i] / 2.0F);
			Vector3f lift = new Vector3f(n).mul(0.12F);
			Vector3f a0 = new Vector3f(a).add(lift).sub(side);
			Vector3f a1 = new Vector3f(a).add(lift).add(side);
			Vector3f b1 = new Vector3f(b).add(lift).add(side);
			Vector3f b0 = new Vector3f(b).add(lift).sub(side);
			float v1 = Math.min(1.0F, dir.length() / 16.0F + 0.2F);
			vertex(consumer, entry, light, a0, 0.0F, 0.0F, n);
			vertex(consumer, entry, light, a1, 1.0F, 0.0F, n);
			vertex(consumer, entry, light, b1, 1.0F, v1, n);
			vertex(consumer, entry, light, b0, 0.0F, v1, n);
		}
	}

	private static void vertex(VertexConsumer consumer, MatrixStack.Entry entry, int light, Vector3f p, float u, float v,
			Vector3f n) {
		consumer.vertex(entry, p.x / 16.0F, p.y / 16.0F, p.z / 16.0F).color(-1).texture(u, v)
				.overlay(OverlayTexture.DEFAULT_UV).light(light).normal(entry, n.x, n.y, n.z);
	}
}
