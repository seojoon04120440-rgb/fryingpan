package kr.telekinesis.power;

import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.jetbrains.annotations.Nullable;

/** 코어 등급 + 숙련도로 무엇을 조종할 수 있는지 판정. */
public final class Unlocks {
	private Unlocks() {
	}

	public record Check(boolean allowed, @Nullable Text reason) {
		static final Check OK = new Check(true, null);
	}

	public static Check tool(ToolResonance res, CoreTier core, int level) {
		return switch (res) {
			case IRON -> Check.OK;
			case DIAMOND -> gate(TelekinesisBalance.DIAMOND_TOOLS, core, level);
			case NETHERITE -> gate(TelekinesisBalance.NETHERITE_TOOLS, core, level);
			case NONE -> new Check(false, Text.translatable("message.telekinesis.not_resonant"));
		};
	}

	public static Check grab(GrabKind kind, CoreTier core, int level) {
		return switch (kind) {
			case ITEM -> Check.OK;
			case MOB -> gate(TelekinesisBalance.MOB_GRAB, core, level);
			case PLAYER -> gate(TelekinesisBalance.PLAYER_GRAB, core, level);
		};
	}

	public static boolean allowed(TelekinesisBalance.Gate g, CoreTier core, int level) {
		return core.atLeast(g.core()) && level >= g.level();
	}

	private static Check gate(TelekinesisBalance.Gate g, CoreTier core, int level) {
		Text what = Text.translatable("unlock.telekinesis." + g.key());
		if (!core.atLeast(g.core())) {
			return new Check(false, Text.translatable("message.telekinesis.need_core", what, g.core().displayName())
					.formatted(Formatting.LIGHT_PURPLE));
		}
		if (level < g.level()) {
			return new Check(false, Text.translatable("message.telekinesis.need_level", what, g.level())
					.formatted(Formatting.LIGHT_PURPLE));
		}
		return Check.OK;
	}
}
