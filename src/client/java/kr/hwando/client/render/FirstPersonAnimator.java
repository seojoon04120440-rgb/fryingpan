package kr.hwando.client.render;

import kr.hwando.client.ClientHwando;
import kr.hwando.combat.HwandoManager;
import kr.hwando.item.HwandoItem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;

/** 1인칭 동작의 시계. 틱마다 값을 옮기고, 그릴 때 앞뒤 틱 사이를 보간한다. */
public final class FirstPersonAnimator {
	public static final FirstPersonAnimator INSTANCE = new FirstPersonAnimator();

	private final HwandoPose.Input input = new HwandoPose.Input();

	private boolean held;
	private float draw;
	private float prevDraw;
	private float guard;
	private float prevGuard;
	private float recoil;
	private float prevRecoil;
	private float tired;
	private float prevTired;
	private float lowered = 1.0F;
	private float prevLowered = 1.0F;
	private int slash = -1;
	private int slashAge;
	private int nextSlash;
	private int age;

	/** 자루 끝 끈의 흔들림. 앞뒤, 좌우. */
	private float swingX;
	private float prevSwingX;
	private float swingZ;
	private float prevSwingZ;
	private float speedX;
	private float speedZ;
	private float lastYaw;
	private float lastPitch;

	private FirstPersonAnimator() {
	}

	/** 베기 시작. 칼집에 있었으면 발도와 이어지는 베기가 나간다. */
	public void slash() {
		if (this.draw < HwandoPose.SLIDE_END && this.slash != HwandoPose.DRAW_SLASH) {
			this.slash = HwandoPose.DRAW_SLASH;
			this.nextSlash = 0;
			this.draw = 1.0F;
			this.prevDraw = 1.0F;
		} else if (this.slash >= 0 && this.slashAge < 6) {
			return;
		} else {
			this.slash = this.nextSlash;
			this.nextSlash = (this.nextSlash + 1) % HwandoPose.DRAW_SLASH;
		}
		this.slashAge = 0;
		this.speedX += 0.22F;
		this.speedZ += this.slash == 1 ? -0.30F : 0.30F;
	}

	public void guardHit() {
		this.recoil = 1.0F;
		this.speedX -= 0.25F;
	}

	public void tick(MinecraftClient client) {
		ClientPlayerEntity player = client.player;
		this.age++;
		this.prevDraw = this.draw;
		this.prevGuard = this.guard;
		this.prevRecoil = this.recoil;
		this.prevTired = this.tired;
		this.prevLowered = this.lowered;

		boolean holding = HwandoItem.isHwando(player.getMainHandStack());
		if (holding && !this.held) {
			// 막 바꿔 들었다: 아래에서 올라온다.
			this.lowered = 1.0F;
			this.prevLowered = 1.0F;
			this.slash = -1;
			this.draw = ClientHwando.INSTANCE.sheathed() ? 0.0F : 1.0F;
			this.prevDraw = this.draw;
		}
		this.held = holding;
		if (holding) {
			this.lowered = Math.max(0.0F, this.lowered - 0.2F);
		}

		if (this.slash >= 0) {
			this.slashAge++;
			if (this.slashAge >= HwandoPose.slashLength(this.slash)) {
				this.slash = -1;
			}
		} else if (holding && client.interactionManager != null && client.interactionManager.isBreakingBlock()
				&& client.crosshairTarget != null && client.crosshairTarget.getType() == HitResult.Type.BLOCK) {
			this.slash();
		}

		if (ClientHwando.INSTANCE.sheathed()) {
			// 5틱 동안 칼끝을 칼집에 맞추고 3틱에 밀어 넣는다. 8틱 = 0.4초, 찰칵 소리와 맞춘 값.
			this.draw = this.draw > HwandoPose.SLIDE_END + 0.001F ? Math.max(HwandoPose.SLIDE_END, this.draw - 0.1F)
					: Math.max(0.0F, this.draw - 0.5F / 3.0F);
		} else {
			// 2틱에 뽑고 4틱에 정면으로.
			this.draw = this.draw < HwandoPose.SLIDE_END ? this.draw + 0.25F : Math.min(1.0F, this.draw + 0.125F);
		}

		boolean guarding = HwandoManager.isGuarding(player) && this.draw >= HwandoPose.SLIDE_END;
		this.guard = MathHelper.clamp(this.guard + (guarding ? 0.34F : -0.17F), 0.0F, 1.0F);
		this.recoil = this.recoil < 0.02F ? 0.0F : this.recoil * 0.62F;
		this.tired = MathHelper.clamp(this.tired + (ClientHwando.INSTANCE.exhausted() ? 0.15F : -0.12F), 0.0F, 1.0F);

		this.tickTassel(player);
	}

	private void tickTassel(ClientPlayerEntity player) {
		this.prevSwingX = this.swingX;
		this.prevSwingZ = this.swingZ;
		float turn = MathHelper.wrapDegrees(player.getYaw() - this.lastYaw);
		float nod = player.getPitch() - this.lastPitch;
		this.lastYaw = player.getYaw();
		this.lastPitch = player.getPitch();
		this.speedZ += MathHelper.clamp(turn * 0.010F, -0.25F, 0.25F);
		this.speedX += MathHelper.clamp(nod * 0.010F, -0.25F, 0.25F);
		if (player.isOnGround() && player.isSprinting()) {
			this.speedX += MathHelper.sin(this.age * 1.1F) * 0.05F;
		}
		this.speedX = (this.speedX - this.swingX * 0.22F) * 0.84F;
		this.speedZ = (this.speedZ - this.swingZ * 0.22F) * 0.84F;
		this.swingX = MathHelper.clamp(this.swingX + this.speedX, -1.2F, 1.2F);
		this.swingZ = MathHelper.clamp(this.swingZ + this.speedZ, -1.2F, 1.2F);
	}

	/** 이번 프레임의 상태. */
	public HwandoPose.Input sample(float tickDelta) {
		HwandoPose.Input in = this.input;
		in.draw = MathHelper.lerp(tickDelta, this.prevDraw, this.draw);
		in.guard = MathHelper.lerp(tickDelta, this.prevGuard, this.guard);
		in.recoil = MathHelper.lerp(tickDelta, this.prevRecoil, this.recoil);
		in.tired = MathHelper.lerp(tickDelta, this.prevTired, this.tired);
		in.lowered = MathHelper.lerp(tickDelta, this.prevLowered, this.lowered);
		in.slash = this.slash;
		in.slashTime = this.slashAge + tickDelta;
		in.age = this.age + tickDelta;
		return in;
	}

	public float tasselX(float tickDelta) {
		return MathHelper.lerp(tickDelta, this.prevSwingX, this.swingX);
	}

	public float tasselZ(float tickDelta) {
		return MathHelper.lerp(tickDelta, this.prevSwingZ, this.swingZ);
	}

	public void reset() {
		this.held = false;
		this.draw = 0.0F;
		this.prevDraw = 0.0F;
		this.guard = 0.0F;
		this.prevGuard = 0.0F;
		this.recoil = 0.0F;
		this.tired = 0.0F;
		this.slash = -1;
		this.nextSlash = 0;
	}
}
