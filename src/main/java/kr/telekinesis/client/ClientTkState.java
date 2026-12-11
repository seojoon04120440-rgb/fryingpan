package kr.telekinesis.client;

import kr.telekinesis.power.CoreTier;
import kr.telekinesis.power.TelekinesisBalance;
import org.jetbrains.annotations.Nullable;

/** 서버에서 받은 내 염력 상태 (HUD 용). */
public final class ClientTkState {
	public static int xp;
	public static float strain;
	public static float displayStrain;
	public static int maxStrain = 300;
	public static int overloadTicks;
	@Nullable
	public static CoreTier core;
	public static int levelUpFlash;
	private static int lastLevel = 1;

	private ClientTkState() {
	}

	public static void update(int xp, float strain, int maxStrain, int overload, int core) {
		ClientTkState.xp = xp;
		ClientTkState.strain = strain;
		ClientTkState.maxStrain = maxStrain;
		ClientTkState.overloadTicks = overload;
		ClientTkState.core = CoreTier.byOrdinal(core);
		int lv = level();
		if (lv > lastLevel) levelUpFlash = 40;
		lastLevel = lv;
	}

	public static int level() {
		return TelekinesisBalance.levelForXp(xp);
	}

	public static void tick() {
		displayStrain += (strain - displayStrain) * 0.35f;
		if (overloadTicks > 0) overloadTicks--;
		if (levelUpFlash > 0) levelUpFlash--;
	}

	public static void reset() {
		xp = 0;
		strain = 0;
		displayStrain = 0;
		overloadTicks = 0;
		core = null;
		levelUpFlash = 0;
		lastLevel = 1;
	}
}
