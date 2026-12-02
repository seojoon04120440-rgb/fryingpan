package kr.fryingpan;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.EntityTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/**
 * 무기 부착물. 인벤토리에서 무기 위에 부착물을 올려 놓고 우클릭하면 끼워지고,
 * 빈 손으로 무기를 우클릭하면 빠집니다. 끼우면 무기 모델에도 작은 장식이 달립니다.
 */
public final class Attachments {
	private static final String KEY = "fp_attach";
	public static final List<String> IDS = List.of("egg", "salt", "chili", "herb", "garlic");
	private static final Map<UUID, Long> LAST_HEAL = new HashMap<>();

	private Attachments() {
	}

	public static Item itemOf(String id) {
		return switch (id) {
			case "egg" -> KitchenMaterials.CHARM_EGG;
			case "salt" -> KitchenMaterials.CHARM_SALT;
			case "chili" -> KitchenMaterials.CHARM_CHILI;
			case "herb" -> KitchenMaterials.CHARM_HERB;
			default -> KitchenMaterials.CHARM_GARLIC;
		};
	}

	/** 부착물 아이템이면 그 이름, 아니면 null */
	public static String idOfItem(ItemStack stack) {
		for (String id : IDS) {
			if (stack.isOf(itemOf(id))) {
				return id;
			}
		}
		return null;
	}

	/** 무기에 끼워진 부착물 (없으면 null) */
	public static String of(ItemStack weapon) {
		NbtComponent data = weapon.get(DataComponentTypes.CUSTOM_DATA);
		if (data == null) {
			return null;
		}
		var nbt = data.copyNbt();
		return nbt.contains(KEY) ? nbt.getString(KEY) : null;
	}

	public static boolean attach(ItemStack weapon, String id) {
		if (!KitchenWeapons.isWeapon(weapon) || of(weapon) != null) {
			return false;
		}
		weapon.apply(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT, data -> data.apply(nbt -> nbt.putString(KEY, id)));
		Identifier base = Registries.ITEM.getId(weapon.getItem());
		weapon.set(DataComponentTypes.ITEM_MODEL, Identifier.of(base.getNamespace(), base.getPath() + "__" + id));
		return true;
	}

	/** 빼고 부착물 이름을 돌려준다. 없으면 null */
	public static String detach(ItemStack weapon) {
		String id = of(weapon);
		if (id == null) {
			return null;
		}
		weapon.apply(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT, data -> data.apply(nbt -> nbt.remove(KEY)));
		weapon.set(DataComponentTypes.ITEM_MODEL, Registries.ITEM.getId(weapon.getItem()));
		return id;
	}

	/** 들어오는 피해에 부착물 효과를 더한다. */
	public static float modifyDamage(LivingEntity target, DamageSource source, float amount) {
		if (!(source.getAttacker() instanceof ServerPlayerEntity player) || target == player) {
			return amount;
		}
		String id = of(player.getMainHandStack());
		if (id == null || !KitchenWeapons.isWeapon(player.getMainHandStack())) {
			return amount;
		}
		switch (id) {
			case "egg" -> amount *= 1.10F;
			case "salt" -> target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 0, false, true, false));
			case "chili" -> target.setOnFireForTicks(60);
			case "herb" -> heal(player);
			default -> {
				if (target.getType().isIn(EntityTypeTags.UNDEAD)) {
					amount += 4.0F;
				}
			}
		}
		return amount;
	}

	/** 부착 화면의 칸 클릭: 같은 부착물이면 빼고, 다른 부착물이면 바꿔 끼운다. */
	public static void handleAction(ServerPlayerEntity player, int slot) {
		ItemStack weapon = player.getMainHandStack();
		if (slot < 0 || slot >= IDS.size() || !KitchenWeapons.isWeapon(weapon) || player.isSpectator()) {
			return;
		}
		String wanted = IDS.get(slot);
		String current = of(weapon);
		if (wanted.equals(current)) {
			detach(weapon);
			player.getInventory().offerOrDrop(new ItemStack(itemOf(wanted)));
			return;
		}
		Item item = itemOf(wanted);
		int index = -1;
		for (int i = 0; i < player.getInventory().size(); i++) {
			if (player.getInventory().getStack(i).isOf(item)) {
				index = i;
				break;
			}
		}
		if (index < 0) {
			return;
		}
		if (current != null) {
			detach(weapon);
			player.getInventory().offerOrDrop(new ItemStack(itemOf(current)));
		}
		attach(weapon, wanted);
		player.getInventory().getStack(index).decrement(1);
		player.getWorld().playSound(null, player.getBlockPos(), net.minecraft.sound.SoundEvents.ITEM_ARMOR_EQUIP_CHAIN.value(),
				net.minecraft.sound.SoundCategory.PLAYERS, 0.8F, 1.4F);
	}

	private static void heal(PlayerEntity player) {
		long now = player.getWorld().getTime();
		Long last = LAST_HEAL.get(player.getUuid());
		if (last == null || now - last >= 10) {
			LAST_HEAL.put(player.getUuid(), now);
			player.heal(0.5F);
		}
	}
}
