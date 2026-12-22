package com.kinetic_ripper.client.fx;

import com.kinetic_ripper.client.ClientRipperState;
import com.kinetic_ripper.item.KineticRipperItem;
import com.kinetic_ripper.registry.ModSounds;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;

/** 톱날이 도는 동안 이어지는 회전음. RPM 이 오르면 소리가 커지고 높아진다. */
public class SawLoopSound extends MovingSoundInstance {
	private static final Map<Integer, SawLoopSound> PLAYING = new HashMap<>();
	private final PlayerEntity player;

	private SawLoopSound(PlayerEntity player) {
		super(ModSounds.SAW_REV, SoundCategory.PLAYERS, Random.create());
		this.player = player;
		this.repeat = true;
		this.repeatDelay = 0;
		this.volume = 0.01f;
		this.pitch = 0.7f;
		follow();
	}

	public static void tickAll(MinecraftClient client, ClientWorld world) {
		PLAYING.values().removeIf(MovingSoundInstance::isDone);
		for (PlayerEntity player : world.getPlayers()) {
			if (KineticRipperItem.isHeld(player) && ClientRipperState.of(player).rpm > 4f && !PLAYING.containsKey(player.getId())) {
				SawLoopSound sound = new SawLoopSound(player);
				PLAYING.put(player.getId(), sound);
				client.getSoundManager().play(sound);
			}
		}
	}

	public static void clear() {
		PLAYING.clear();
	}

	private void follow() {
		this.x = this.player.getX();
		this.y = this.player.getY() + 1;
		this.z = this.player.getZ();
	}

	@Override
	public void tick() {
		ClientRipperState state = ClientRipperState.of(this.player);
		if (this.player.isRemoved() || !this.player.isAlive() || !KineticRipperItem.isHeld(this.player) || state.rpm <= 0.5f) {
			setDone();
			return;
		}
		follow();
		float level = state.rpm / 100f;
		boolean overdrive = state.overdrive > 0;
		this.volume = MathHelper.lerp(0.2f, this.volume, overdrive ? 0.42f : 0.05f + level * 0.22f);
		this.pitch = MathHelper.lerp(0.2f, this.pitch, overdrive ? 1.55f : 0.7f + level * 0.6f);
	}

	@Override
	public boolean shouldAlwaysPlay() {
		return true;
	}
}
