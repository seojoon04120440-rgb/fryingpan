package kr.hwando.client;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import kr.hwando.HwandoBridge;
import kr.hwando.client.hud.StaminaHud;
import kr.hwando.client.render.FirstPersonAnimator;
import kr.hwando.combat.HwandoConfig;
import kr.hwando.item.HwandoItem;
import kr.hwando.net.HwandoNetworking;
import kr.hwando.registry.ModSounds;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.hit.HitResult;

/** 서버가 알려 준 상태 + 발도만은 누르는 순간 먼저 보여 주는 예측. */
public final class ClientHwando implements HwandoBridge.Client {
	public static final ClientHwando INSTANCE = new ClientHwando();

	/** 발도를 먼저 보여 준 뒤, 그 전에 출발한 "납도" 상태를 무시하는 시간. */
	private static final int PREDICT_TICKS = 15;

	/** 칼을 뽑아 들고 있는 다른 플레이어. */
	private final Set<UUID> drawnOthers = new HashSet<>();

	private float stamina = HwandoConfig.MAX_STAMINA;
	private boolean exhausted;
	private boolean sheathed = true;
	private int predictTicks;
	private int attackGate;

	private ClientHwando() {
	}

	public float stamina() {
		return this.stamina;
	}

	public boolean exhausted() {
		return this.exhausted;
	}

	public boolean sheathed() {
		return this.sheathed;
	}

	public boolean isSheathed(PlayerEntity player) {
		ClientPlayerEntity self = MinecraftClient.getInstance().player;
		if (self != null && player.getUuid().equals(self.getUuid())) {
			return this.sheathed;
		}
		return !this.drawnOthers.contains(player.getUuid());
	}

	@Override
	public boolean isExhausted(PlayerEntity player) {
		return this.exhausted && player == MinecraftClient.getInstance().player;
	}

	@Override
	public void onGuardStart(PlayerEntity player) {
		if (player == MinecraftClient.getInstance().player) {
			this.predictDraw(player);
		}
	}

	public void receiveState(MinecraftClient client, UUID uuid, boolean nowSheathed, boolean nowExhausted, float nowStamina) {
		if (client.player == null || !uuid.equals(client.player.getUuid())) {
			if (nowSheathed) {
				this.drawnOthers.remove(uuid);
			} else {
				this.drawnOthers.add(uuid);
			}
			return;
		}
		this.stamina = nowStamina;
		if (nowExhausted && !this.exhausted) {
			StaminaHud.INSTANCE.shake();
		}
		this.exhausted = nowExhausted;
		if (nowSheathed && this.predictTicks > 0) {
			return;
		}
		if (nowSheathed && !this.sheathed && HwandoItem.isHwando(client.player.getMainHandStack())) {
			this.play(client.player, ModSounds.SHEATHE, 0.8F, 1.0F);
		}
		this.sheathed = nowSheathed;
	}

	public void tick(MinecraftClient client) {
		if (this.predictTicks > 0) {
			this.predictTicks--;
		}
		if (this.attackGate > 0) {
			this.attackGate--;
		}
		if (!HwandoItem.isHwando(client.player.getMainHandStack())) {
			// 서버와 같은 규칙: 다른 것을 들면 칼은 칼집에 있다. 뽑자마자 바꿔 들어도 어긋나지 않게 직접 맞춘다.
			this.sheathed = true;
			this.predictTicks = 0;
		}
	}

	/** 좌클릭 순간. false 면 이번 공격을 막는다. */
	public boolean onAttack(MinecraftClient client, HitResult target) {
		ClientPlayerEntity player = client.player;
		if (this.exhausted) {
			StaminaHud.INSTANCE.shake();
			return false;
		}
		if (target.getType() == HitResult.Type.BLOCK) {
			boolean wasSheathed = this.sheathed;
			this.predictDraw(player);
			FirstPersonAnimator.INSTANCE.slash();
			if (wasSheathed) {
				send(HwandoNetworking.INPUT_DRAW);
			}
			return true;
		}
		if (this.attackGate > 0) {
			return false;
		}
		this.attackGate = HwandoConfig.ATTACK_INTERVAL;
		this.predictDraw(player);
		FirstPersonAnimator.INSTANCE.slash();
		this.play(player, ModSounds.SLASH, 0.8F, 0.95F + player.getRandom().nextFloat() * 0.12F);
		if (target.getType() == HitResult.Type.MISS) {
			send(HwandoNetworking.INPUT_SWING);
		}
		return true;
	}

	private void predictDraw(PlayerEntity player) {
		this.predictTicks = PREDICT_TICKS;
		if (this.sheathed) {
			this.sheathed = false;
			this.play(player, ModSounds.DRAW, 0.9F, 1.0F);
		}
	}

	private void play(PlayerEntity player, SoundEvent sound, float volume, float pitch) {
		player.getWorld().playSound(player, player.getX(), player.getY() + 1.0, player.getZ(), sound, SoundCategory.PLAYERS, volume, pitch);
	}

	private static void send(byte input) {
		if (ClientPlayNetworking.canSend(HwandoNetworking.INPUT)) {
			PacketByteBuf buf = PacketByteBufs.create();
			buf.writeByte(input);
			ClientPlayNetworking.send(HwandoNetworking.INPUT, buf);
		}
	}

	public void reset() {
		this.drawnOthers.clear();
		this.stamina = HwandoConfig.MAX_STAMINA;
		this.exhausted = false;
		this.sheathed = true;
		this.predictTicks = 0;
		this.attackGate = 0;
		FirstPersonAnimator.INSTANCE.reset();
	}
}
