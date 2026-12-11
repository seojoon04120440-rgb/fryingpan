package kr.telekinesis.registry;

import kr.telekinesis.TelekinesisMod;
import kr.telekinesis.item.PsyCoreItem;
import kr.telekinesis.item.TelekineticBraceletItem;
import kr.telekinesis.power.CoreTier;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Rarity;

public final class ModItems {
	public static final TelekineticBraceletItem TELEKINETIC_BRACELET = new TelekineticBraceletItem(CoreTier.AMETHYST,
			new Item.Settings().maxCount(1).rarity(Rarity.UNCOMMON));
	public static final TelekineticBraceletItem DIAMOND_TELEKINETIC_BRACELET = new TelekineticBraceletItem(CoreTier.DIAMOND,
			new Item.Settings().maxCount(1).rarity(Rarity.RARE));
	public static final TelekineticBraceletItem NETHERITE_TELEKINETIC_BRACELET = new TelekineticBraceletItem(CoreTier.NETHERITE,
			new Item.Settings().maxCount(1).rarity(Rarity.EPIC).fireproof());

	public static final PsyCoreItem DIAMOND_PSY_CORE = new PsyCoreItem(CoreTier.DIAMOND,
			new Item.Settings().maxCount(16).rarity(Rarity.RARE));
	public static final PsyCoreItem NETHERITE_PSY_CORE = new PsyCoreItem(CoreTier.NETHERITE,
			new Item.Settings().maxCount(16).rarity(Rarity.EPIC).fireproof());

	private ModItems() {
	}

	public static void register() {
		reg("telekinetic_bracelet", TELEKINETIC_BRACELET);
		reg("diamond_telekinetic_bracelet", DIAMOND_TELEKINETIC_BRACELET);
		reg("netherite_telekinetic_bracelet", NETHERITE_TELEKINETIC_BRACELET);
		reg("diamond_psy_core", DIAMOND_PSY_CORE);
		reg("netherite_psy_core", NETHERITE_PSY_CORE);
	}

	private static void reg(String name, Item item) {
		Registry.register(Registries.ITEM, TelekinesisMod.id(name), item);
	}
}
