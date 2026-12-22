package com.kinetic_ripper.item;

import com.kinetic_ripper.RipperConfig;
import java.util.UUID;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

/** ItemStack NBT 에 저장되는 건틀릿 상태. 서버가 쓰고, 인벤토리 동기화로 클라이언트에도 전해진다. */
public final class RipperState {
	private static final String ROOT = "KineticRipper";

	/** RPM 이자 열 게이지 (0~100). */
	public float rpm;
	/** 다음에 나갈 콤보 단계 (0~2). */
	public int combo;
	public long lastActive;
	public boolean hookActive;
	@Nullable
	public Vec3d anchor;
	@Nullable
	public UUID anchorEntity;

	public static RipperState read(ItemStack stack) {
		RipperState state = new RipperState();
		NbtCompound nbt = stack.getSubNbt(ROOT);
		if (nbt == null) {
			return state;
		}
		state.rpm = MathHelper.clamp(nbt.getFloat("Rpm"), 0f, RipperConfig.RPM_MAX);
		state.combo = MathHelper.clamp(nbt.getInt("Combo"), 0, 2);
		state.lastActive = nbt.getLong("LastActive");
		state.hookActive = nbt.getBoolean("HookActive");
		if (nbt.contains("AnchorX")) {
			state.anchor = new Vec3d(nbt.getDouble("AnchorX"), nbt.getDouble("AnchorY"), nbt.getDouble("AnchorZ"));
		}
		if (nbt.containsUuid("AnchorEntity")) {
			state.anchorEntity = nbt.getUuid("AnchorEntity");
		}
		return state;
	}

	public void write(ItemStack stack) {
		NbtCompound nbt = new NbtCompound();
		nbt.putFloat("Rpm", rpm);
		nbt.putInt("Combo", combo);
		nbt.putLong("LastActive", lastActive);
		nbt.putBoolean("HookActive", hookActive);
		if (anchor != null) {
			nbt.putDouble("AnchorX", anchor.x);
			nbt.putDouble("AnchorY", anchor.y);
			nbt.putDouble("AnchorZ", anchor.z);
		}
		if (anchorEntity != null) {
			nbt.putUuid("AnchorEntity", anchorEntity);
		}
		stack.setSubNbt(ROOT, nbt);
	}

	public void clearHook() {
		hookActive = false;
		anchor = null;
		anchorEntity = null;
	}
}
