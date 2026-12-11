package kr.telekinesis.client.render;

import kr.telekinesis.entity.TelekineticToolEntity;
import kr.telekinesis.power.TelekinesisBalance;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

import java.util.Optional;

/**
 * 원격 도구 렌더러. 발광(최대 밝기)으로 그리고 상태에 따라 움직인다.
 * <ul>
 *   <li>채굴: 블록을 향해 정렬한 뒤 손잡이를 축으로 뒤로 젖혔다 내려찍는 곡괭이질</li>
 *   <li>비행/회수: 진행 방향으로 세로 회전 (부메랑처럼)</li>
 *   <li>대기: 천천히 떠다니며 흔들림</li>
 *   <li>왼쪽 호위 검: 주인과 같은 방향으로 칼끝을 세우고 대기</li>
 * </ul>
 */
public class TelekineticToolRenderer extends EntityRenderer<TelekineticToolEntity> {
	private final ItemRenderer itemRenderer;

	public TelekineticToolRenderer(EntityRendererFactory.Context ctx) {
		super(ctx);
		this.itemRenderer = ctx.getItemRenderer();
		this.shadowRadius = 0.15f;
		this.shadowOpacity = 0.4f;
	}

	@Override
	public void render(TelekineticToolEntity e, float yaw, float td, MatrixStack ms,
					   VertexConsumerProvider vcp, int light) {
		ItemStack stack = e.getStack();
		if (stack.isEmpty()) return;
		float t = e.age + td;
		TelekinesisBalance.PowerStats st = TelekinesisBalance.byTier(e.getTier());

		ms.push();
		ms.translate(0, e.getHeight() * 0.5, 0);

		byte state = e.getState();
		Optional<BlockPos> target = e.getTargetPos();
		Vec3d aim = null;
		int period = st.swingPeriod();
		if (state == TelekineticToolEntity.STATE_MINING && target.isPresent()) {
			aim = Vec3d.ofCenter(target.get());
		} else if (state == TelekineticToolEntity.STATE_ATTACK) {
			Entity victim = e.getWorld().getEntityById(e.getTargetEntityId());
			if (victim != null) aim = victim.getLerpedPos(td).add(0, victim.getHeight() * 0.55, 0);
			period = st.attackPeriod();
		}
		if (aim != null) {
			Vec3d me = e.getLerpedPos(td).add(0, e.getHeight() * 0.5, 0);
			Vec3d d = aim.subtract(me);
			float yawR = (float) Math.atan2(d.x, d.z);
			float pitchR = (float) -Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z));
			ms.multiply(RotationAxis.POSITIVE_Y.rotation(yawR));
			ms.multiply(RotationAxis.POSITIVE_X.rotation(pitchR));
			// 아이템 평면을 진행 방향(+Z)을 포함하도록 세움: 아이템 +X(머리 쪽) → +Z
			ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-90));
			float phase = ((t % period) / period);
			float swing = swingAngle(phase);
			// 손잡이 끝(아래쪽 모서리)을 축으로 휘두른다
			ms.translate(0, -0.28, -0.28);
			ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(swing));
			ms.translate(0, 0.28, 0.28);
		} else {
			Vec3d v = e.getVelocity();
			double sp = v.length();
			Entity owner = e.getWorld().getEntityById(e.getOwnerId());
			if (e.isEscort() && owner != null && state != TelekineticToolEntity.STATE_RETURN && sp < 0.22) {
				// 왼쪽 호위: 주인과 같은 방향을 보며 칼끝을 앞으로 비스듬히 세운 자세
				ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-owner.getYaw(td)));
				ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-90));
				ms.translate(0, MathHelper.sin(t * 0.12f) * 0.04f, 0);
				ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-15f));
				ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-8f + MathHelper.sin(t * 0.09f) * 5f));
				ms.scale(0.95f, 0.95f, 0.95f);
				this.itemRenderer.renderItem(stack, ModelTransformationMode.FIXED,
						LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV, ms, vcp, e.getWorld(), e.getId());
				ms.pop();
				super.render(e, yaw, td, ms, vcp, light);
				return;
			}
			float yawR = sp > 0.02 ? (float) Math.atan2(v.x, v.z) : t * 0.04f;
			ms.multiply(RotationAxis.POSITIVE_Y.rotation(yawR));
			ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-90));
			if (state == TelekineticToolEntity.STATE_RETURN || sp > 0.22) {
				ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(t * 36f)); // 세로 회전
			} else {
				ms.translate(0, MathHelper.sin(t * 0.15f) * 0.06f, 0);
				ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-30 + MathHelper.sin(t * 0.1f) * 12f));
			}
		}

		ms.scale(0.95f, 0.95f, 0.95f);
		this.itemRenderer.renderItem(stack, ModelTransformationMode.FIXED,
				LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV, ms, vcp, e.getWorld(), e.getId());
		ms.pop();
		super.render(e, yaw, td, ms, vcp, light);
	}

	/**
	 * 0..1 위상에 대한 휘두르기 각도(도).
	 * 0~0.6 천천히 뒤로 젖힘 → 0.6~0.75 빠르게 내려찍음 → 0.75~1 복귀.
	 * (+ 일수록 머리가 블록 쪽으로)
	 */
	private static float swingAngle(float p) {
		final float rest = 10f, back = -65f, strike = 50f;
		if (p < 0.6f) {
			float k = p / 0.6f;
			k = k * k * (3 - 2 * k);
			return MathHelper.lerp(k, rest, back);
		}
		if (p < 0.75f) {
			float k = (p - 0.6f) / 0.15f;
			return MathHelper.lerp(k * k, back, strike);
		}
		float k = (p - 0.75f) / 0.25f;
		return MathHelper.lerp(1 - (1 - k) * (1 - k), strike, rest);
	}

	@Override
	public Identifier getTexture(TelekineticToolEntity entity) {
		return SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE;
	}
}
