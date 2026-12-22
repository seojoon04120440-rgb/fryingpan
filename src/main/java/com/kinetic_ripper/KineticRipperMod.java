package com.kinetic_ripper;

import com.kinetic_ripper.combat.RipperCombat;
import com.kinetic_ripper.network.ModPackets;
import com.kinetic_ripper.registry.ModEntities;
import com.kinetic_ripper.registry.ModItems;
import com.kinetic_ripper.registry.ModParticles;
import com.kinetic_ripper.registry.ModSounds;
import net.fabricmc.api.ModInitializer;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class KineticRipperMod implements ModInitializer {
	public static final String MOD_ID = "kinetic_ripper";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return new Identifier(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		ModSounds.register();
		ModParticles.register();
		ModEntities.register();
		ModItems.register();
		ModPackets.registerServer();
		RipperCombat.register();
		LOGGER.info("Kinetic Ripper ready");
	}
}
