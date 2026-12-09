package kr.chainsaw;

import net.fabricmc.api.ModInitializer;
import net.minecraft.util.Identifier;

/** 체인소맨 모드: 포치타와 지내다 배신당해 쓰러지면, 쓰레기통 속에서 계약하고 깨어난다. */
public final class ChainsawMod implements ModInitializer {
	public static final String MOD_ID = "chainsawman";

	public static Identifier id(String path) {
		return Identifier.of(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		CsmSounds.register();
		CsmContent.register();
		Contract.register();
		CsmNet.register();
		Betrayal.register();
		Form.register();
		CsmCommands.register();
	}
}
