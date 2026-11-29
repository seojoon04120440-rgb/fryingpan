package kr.fryingpan;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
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
	public static Item CULINARY_TORCH;
	public static Item HAND_MIXER;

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

		RegistryKey<Item> torchKey = RegistryKey.of(RegistryKeys.ITEM, id("culinary_torch"));
		CULINARY_TORCH = Registry.register(Registries.ITEM, torchKey,
				new CulinaryTorchItem(new Item.Settings().registryKey(torchKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)
						.attributeModifiers(weaponAttributes(TorchConfig.ATTACK_DAMAGE, TorchConfig.ATTACK_SPEED))));

		RegistryKey<Item> mixerKey = RegistryKey.of(RegistryKeys.ITEM, id("hand_mixer"));
		HAND_MIXER = Registry.register(Registries.ITEM, mixerKey,
				new HandMixerItem(new Item.Settings().registryKey(mixerKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)
						.attributeModifiers(weaponAttributes(MixerConfig.ATTACK_DAMAGE, MixerConfig.ATTACK_SPEED))));

		ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> {
			entries.add(FRYING_PAN);
			entries.add(ROLLING_PIN);
			entries.add(CULINARY_TORCH);
			entries.add(HAND_MIXER);
		});

		PayloadTypeRegistry.playC2S().register(SpecialAttackPayload.ID, SpecialAttackPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SpecialAttackPayload.ID,
				(payload, context) -> {
					// F 키 하나로 들고 있는 무기의 특수공격이 나간다.
					SpecialAttack.tryStart(context.player());
					PinPress.tryStart(context.player());
					TorchBomb.tryStart(context.player());
					MixerSkills.tryTurbo(context.player());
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
		TorchBomb.register();
		MixerSkills.register();
		// 토치로 때리면 먼저 불을 붙인다. (한 방에 잡아도 구운 고기가 나오게)
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (!world.isClient && !player.isSpectator() && player.getMainHandStack().isOf(CULINARY_TORCH)
					&& entity instanceof LivingEntity target && !player.isTeammate(target)
					&& (!(target instanceof PlayerEntity other) || player.shouldDamagePlayer(other))) {
				target.setOnFireFor(TorchConfig.MELEE_BURN_SECONDS);
			}
			return ActionResult.PASS;
		});
		SpecialAttack.register();
		OffhandGuard.register();
	}

	private static AttributeModifiersComponent weaponAttributes(double damage, double speed) {
		return AttributeModifiersComponent.builder()
				.add(EntityAttributes.ATTACK_DAMAGE,
						new EntityAttributeModifier(Item.BASE_ATTACK_DAMAGE_MODIFIER_ID,
								damage - 1.0, EntityAttributeModifier.Operation.ADD_VALUE),
						AttributeModifierSlot.MAINHAND)
				.add(EntityAttributes.ATTACK_SPEED,
						new EntityAttributeModifier(Item.BASE_ATTACK_SPEED_MODIFIER_ID,
								speed - 4.0, EntityAttributeModifier.Operation.ADD_VALUE),
						AttributeModifierSlot.MAINHAND)
				.build();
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
