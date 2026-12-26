package kr.hwando;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import kr.hwando.combat.HwandoManager;
import kr.hwando.net.HwandoNetworking;
import kr.hwando.registry.ModItems;
import kr.hwando.registry.ModSounds;
import net.fabricmc.api.ModInitializer;
import net.minecraft.util.Identifier;

public final class HwandoArt implements ModInitializer {
	public static final String MOD_ID = "hwando_art";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return new Identifier(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		ModSounds.register();
		ModItems.register();
		HwandoNetworking.registerServer();
		HwandoManager.register();
		LOGGER.info("환도를 찼습니다.");
	}
}
