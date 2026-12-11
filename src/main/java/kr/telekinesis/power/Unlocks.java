package kr.telekinesis.power;

import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.jetbrains.annotations.Nullable;

/** 코어 등급으로 무엇을 조종할 수 있는지 판정. */
public final class Unlocks {
	private Unlocks() {
	}

	public record Check(boolean allowed, @Nullable Text reason) {
		static final Check OK = new Check(true, null);
	}

	public static Check tool(ToolResonance res, CoreTier core) {
		return switch (res) {
			case IRON -> Check.OK;
			case DIAMOND -> gate(TelekinesisBalance.DIAMOND_TOOLS, core);
			case NETHERITE -> gate(TelekinesisBalance.NETHERITE_TOOLS, core);
			case NONE -> new Check(false, Text.translatable("message.telekinesis.not_resonant"));
		};
	}

	public static Check grab(GrabKind kind, CoreTier core) {
		return switch (kind) {
			case ITEM -> Check.OK;
			case MOB -> gate(TelekinesisBalance.MOB_GRAB, core);
			case PLAYER -> gate(TelekinesisBalance.PLAYER_GRAB, core);
		};
	}

	private static Check gate(TelekinesisBalance.Gate g, CoreTier core) {
		if (core.atLeast(g.core())) return Check.OK;
		Text what = Text.translatable("unlock.telekinesis." + g.key());
		return new Check(false, Text.translatable("message.telekinesis.need_core", what, g.core().displayName())
				.formatted(Formatting.LIGHT_PURPLE));
	}
}
