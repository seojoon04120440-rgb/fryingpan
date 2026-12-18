package com.ares_spear;

import com.ares_spear.combat.AresCombatHandler;
import com.ares_spear.ritual.SuccessionRitual;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Spear of Ares: Heir of War.
 *
 * Server side entry point: registries, packets, the combat handler and the
 * succession ritual manager. Client-only code lives in {@code com.ares_spear.client}.
 */
public class AresSpearMod implements ModInitializer {
    public static final String MOD_ID = "ares_spear";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return new Identifier(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModSounds.register();
        ModBlocks.register();
        ModItems.register();
        ModPackets.registerServerReceivers();
        AresCombatHandler.register();
        ServerTickEvents.END_SERVER_TICK.register(SuccessionRitual::tickAll);
        LOGGER.info("[Ares] The war god's spear awaits an heir.");
    }
}
