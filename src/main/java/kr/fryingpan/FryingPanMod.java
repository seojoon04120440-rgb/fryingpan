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
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;

public class FryingPanMod implements ModInitializer {
	public static final String MOD_ID = "fryingpan";

	public static Item FRYING_PAN;
	public static Item ROLLING_PIN;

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
				.enchantable(PanConfig.ENCHANTABILITY)
				.attributeModifiers(attributes());
		FRYING_PAN = Registry.register(Registries.ITEM, key, new FryingPanItem(settings));

		RegistryKey<Item> pinKey = RegistryKey.of(RegistryKeys.ITEM, id("rolling_pin"));
		ROLLING_PIN = Registry.register(Registries.ITEM, pinKey,
				new RollingPinItem(new Item.Settings().registryKey(pinKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> {
			entries.add(FRYING_PAN);
			entries.add(ROLLING_PIN);
		});

		PayloadTypeRegistry.playC2S().register(SpecialAttackPayload.ID, SpecialAttackPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SpecialAttackPayload.ID,
				(payload, context) -> {
					// F 키 하나로 들고 있는 무기의 특수공격이 나간다.
					SpecialAttack.tryStart(context.player());
					PinPress.tryStart(context.player());
				});
		PayloadTypeRegistry.playC2S().register(RollPayload.ID, RollPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(RollPayload.ID,
				(payload, context) -> GiantRoll.tryStart(context.player()));

		PayloadTypeRegistry.playS2C().register(SpinPayload.ID, SpinPayload.CODEC);
		AttackEntityCallback.EVENT.register(WideSwing::onAttack);
		// 밀대는 직접 때리지 않고, 굴러가는 대왕 밀대만 피해를 준다.
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
				player.getMainHandStack().isOf(ROLLING_PIN) ? ActionResult.FAIL : ActionResult.PASS);
		ShieldBlock.register();
		GiantPins.register();
		GiantRoll.register();
		PinPress.register();
		PinSpin.register();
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
