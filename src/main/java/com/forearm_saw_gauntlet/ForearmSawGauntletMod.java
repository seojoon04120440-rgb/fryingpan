package com.forearm_saw_gauntlet;

import com.forearm_saw_gauntlet.combat.GauntletCombat;
import com.forearm_saw_gauntlet.network.ModPackets;
import com.forearm_saw_gauntlet.registry.ModItems;
import com.forearm_saw_gauntlet.registry.ModParticles;
import com.forearm_saw_gauntlet.registry.ModSounds;
import net.fabricmc.api.ModInitializer;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ForearmSawGauntletMod implements ModInitializer {
	public static final String MOD_ID = "forearm_saw_gauntlet";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return new Identifier(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		ModSounds.register();
		ModParticles.register();
		ModItems.register();
		ModPackets.registerServer();
		GauntletCombat.register();
		LOGGER.info("Forearm Saw-Ribbon Gauntlet ready");
	}
}
