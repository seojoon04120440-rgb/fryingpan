package kr.fryingpan;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public class FryingPanMod implements ModInitializer {
	public static final String MOD_ID = "fryingpan";

	public static Item FRYING_PAN;

	public static Identifier id(String path) {
		return Identifier.of(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, id("frying_pan"));
		// maxDamage 를 지정하지 않으므로 내구도가 없고, 절대 부서지지 않는다.
		Item.Settings settings = new Item.Settings()
				.registryKey(key)
				.maxCount(1)
				.attributeModifiers(attributes());
		FRYING_PAN = Registry.register(Registries.ITEM, key, new FryingPanItem(settings));

		ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> entries.add(FRYING_PAN));

		PayloadTypeRegistry.playC2S().register(SpecialAttackPayload.ID, SpecialAttackPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SpecialAttackPayload.ID,
				(payload, context) -> SpecialAttack.tryStart(context.player()));

		AttackEntityCallback.EVENT.register(WideSwing::onAttack);
		SpecialAttack.register();
		OffhandGuard.register();
	}

	private static AttributeModifiersComponent attributes() {
		return AttributeModifiersComponent.builder()
				.add(EntityAttributes.ATTACK_DAMAGE,
						new EntityAttributeModifier(Item.BASE_ATTACK_DAMAGE_MODIFIER_ID,
								PanConfig.ATTACK_DAMAGE - 1.0, EntityAttributeModifier.Operation.ADD_VALUE),
						AttributeModifierSlot.MAINHAND)
				.add(EntityAttributes.ATTACK_SPEED,
						new EntityAttributeModifier(Item.BASE_ATTACK_SPEED_MODIFIER_ID,
								PanConfig.ATTACK_SPEED - 4.0, EntityAttributeModifier.Operation.ADD_VALUE),
						AttributeModifierSlot.MAINHAND)
				.add(EntityAttributes.ENTITY_INTERACTION_RANGE,
						new EntityAttributeModifier(id("reach"),
								PanConfig.EXTRA_REACH, EntityAttributeModifier.Operation.ADD_VALUE),
						AttributeModifierSlot.MAINHAND)
				.build();
	}
}
