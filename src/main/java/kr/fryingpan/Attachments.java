package kr.fryingpan;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.EntityTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;

/**
 * 무기 부착물. 슬롯 네 칸(조준경·날끝·손잡이·양념)에 하나씩 끼울 수 있고, 일부는 특정 전설 무기 전용입니다.
 * 인벤토리에서 무기 위에 부착물을 올려 놓고 우클릭하거나 U키 화면에서 끼우고, 빈 손으로 무기를 우클릭하면 하나씩 빠집니다.
 * 끼운 부착물은 모델에도 작은 장식으로 달립니다. (custom_model_data 문자열 4개 + 무기별 합성 모델)
 */
public final class Attachments {
	private static final String KEY = "fp_att";
	private static final String OLD_KEY = "fp_attach"; // 2.7.0 저장 형식 (한 개만 끼웠음)
	public static final int OPTIC = 0;
	public static final int MUZZLE = 1;
	public static final int GRIP = 2;
	public static final int SEASONING = 3;
	public static final int SLOTS = 4;

	/** weapon 이 null 이면 모든 주방 무기, 아니면 그 무기 전용 */
	public record Def(String id, int slot, String weapon) {
		public Item item() {
			return KitchenMaterials.CHARMS.get(id);
		}
	}

	public static final List<Def> ALL = List.of(
			new Def("scope", OPTIC, null), new Def("reddot", OPTIC, null), new Def("nightscope", OPTIC, null),
			new Def("forge_lens", OPTIC, "purgatory_cleaver"), new Def("monocle", OPTIC, "gluttony_silverware"),
			new Def("suppressor", MUZZLE, null), new Def("brake", MUZZLE, null), new Def("flash", MUZZLE, null),
			new Def("whetstone", MUZZLE, "purgatory_cleaver"), new Def("polish", MUZZLE, "gluttony_silverware"),
			new Def("grip_light", GRIP, null), new Def("grip_stable", GRIP, null), new Def("grip_weight", GRIP, null),
			new Def("bellows", GRIP, "purgatory_cleaver"), new Def("napkin", GRIP, "gluttony_silverware"),
			new Def("egg", SEASONING, null), new Def("salt", SEASONING, null), new Def("chili", SEASONING, null),
			new Def("herb", SEASONING, null), new Def("garlic", SEASONING, null));

	private static final Identifier SPEED_ID = FryingPanMod.id("attach_speed");
	private static final Identifier KNOCK_ID = FryingPanMod.id("attach_knock");
	private static final Map<UUID, Long> LAST_HEAL = new HashMap<>();
	private static final Set<UUID> NIGHT = new HashSet<>();
	private static final Set<UUID> FIREPROOF = new HashSet<>();

	private Attachments() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTicks() % 10 == 0) {
				for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
					refreshPassives(player);
				}
			}
		});
	}

	// ------------------------------------------------------------ 정의 찾기

	public static Def def(String id) {
		for (Def def : ALL) {
			if (def.id().equals(id)) {
				return def;
			}
		}
		return null;
	}

	/** 부착물 아이템이면 그 정의, 아니면 null */
	public static Def defOfItem(ItemStack stack) {
		for (Def def : ALL) {
			if (stack.isOf(def.item())) {
				return def;
			}
		}
		return null;
	}

	/** 그 무기에 끼울 수 있는 부착물인가 (일반 부착물이거나 그 무기 전용) */
	public static boolean fits(Def def, ItemStack weapon) {
		return KitchenWeapons.isWeapon(weapon)
				&& (def.weapon() == null || Registries.ITEM.getId(weapon.getItem()).getPath().equals(def.weapon()));
	}

	// ------------------------------------------------------------ 저장

	/** 무기에 끼워진 부착물 네 칸 (빈 칸은 null) */
	public static String[] all(ItemStack weapon) {
		String[] out = new String[SLOTS];
		NbtComponent data = weapon.get(DataComponentTypes.CUSTOM_DATA);
		if (data == null) {
			return out;
		}
		NbtCompound nbt = data.copyNbt();
		if (nbt.contains(KEY)) {
			NbtCompound slots = nbt.getCompound(KEY);
			for (int i = 0; i < SLOTS; i++) {
				Def def = def(slots.getString(Integer.toString(i)));
				if (def != null && def.slot() == i) {
					out[i] = def.id();
				}
			}
		}
		if (nbt.contains(OLD_KEY)) {
			Def def = def(nbt.getString(OLD_KEY));
			if (def != null && out[def.slot()] == null) {
				out[def.slot()] = def.id();
			}
		}
		return out;
	}

	public static String get(ItemStack weapon, int slot) {
		return all(weapon)[slot];
	}

	public static boolean any(ItemStack weapon) {
		for (String id : all(weapon)) {
			if (id != null) {
				return true;
			}
		}
		return false;
	}

	private static boolean any(String[] values) {
		for (String id : values) {
			if (id != null) {
				return true;
			}
		}
		return false;
	}

	private static boolean has(String[] values, String id) {
		for (String value : values) {
			if (id.equals(value)) {
				return true;
			}
		}
		return false;
	}

	private static void write(ItemStack weapon, String[] values) {
		weapon.apply(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT, data -> data.apply(nbt -> {
			nbt.remove(OLD_KEY);
			NbtCompound slots = new NbtCompound();
			for (int i = 0; i < SLOTS; i++) {
				if (values[i] != null) {
					slots.putString(Integer.toString(i), values[i]);
				}
			}
			if (slots.isEmpty()) {
				nbt.remove(KEY);
			} else {
				nbt.put(KEY, slots);
			}
		}));
		sync(weapon, values);
	}

	/** 합성 모델과 custom_model_data 문자열을 부착 상태에 맞춘다. */
	private static void sync(ItemStack weapon, String[] values) {
		Identifier base = Registries.ITEM.getId(weapon.getItem());
		boolean any = any(values);
		Identifier model = any ? Identifier.of(base.getNamespace(), base.getPath() + "__att") : base;
		if (!model.equals(weapon.get(DataComponentTypes.ITEM_MODEL))) {
			weapon.set(DataComponentTypes.ITEM_MODEL, model);
		}
		CustomModelDataComponent old = weapon.get(DataComponentTypes.CUSTOM_MODEL_DATA);
		List<Float> floats = old == null ? List.of() : old.floats();
		List<Boolean> flags = old == null ? List.of() : old.flags();
		List<Integer> colors = old == null ? List.of() : old.colors();
		List<String> strings = List.of();
		if (any) {
			strings = List.of(text(values[OPTIC]), text(values[MUZZLE]), text(values[GRIP]), text(values[SEASONING]));
		}
		if (old != null && old.strings().equals(strings)) {
			return;
		}
		if (floats.isEmpty() && flags.isEmpty() && colors.isEmpty() && strings.isEmpty()) {
			weapon.remove(DataComponentTypes.CUSTOM_MODEL_DATA);
		} else {
			weapon.set(DataComponentTypes.CUSTOM_MODEL_DATA, new CustomModelDataComponent(floats, flags, strings, colors));
		}
	}

	private static String text(String id) {
		return id == null ? "-" : id;
	}

	/**
	 * 무기마다 custom_model_data 를 자기 상태(식기 모습·불의 세기 등)로 덮어쓰므로, 서버가 인벤토리 틱마다
	 * 부착물 문자열을 다시 맞춰 준다. (2.7.0 의 옛 모델 이름도 여기서 새 형식으로 바꾼다.)
	 */
	public static void keep(ItemStack stack) {
		Identifier model = stack.get(DataComponentTypes.ITEM_MODEL);
		if (model == null || !model.getPath().contains("__") || !model.getNamespace().equals(FryingPanMod.MOD_ID)
				|| !KitchenWeapons.isWeapon(stack)) {
			return;
		}
		sync(stack, all(stack));
	}

	// ------------------------------------------------------------ 끼우기와 빼기

	/** 끼운다. 이미 그 칸이 차 있거나 그 무기에 맞지 않으면 false */
	public static boolean attach(ItemStack weapon, String id) {
		Def def = def(id);
		if (def == null || !fits(def, weapon)) {
			return false;
		}
		String[] values = all(weapon);
		if (values[def.slot()] != null) {
			return false;
		}
		values[def.slot()] = def.id();
		write(weapon, values);
		return true;
	}

	/** 그 칸의 부착물을 빼고 이름을 돌려준다. 없으면 null */
	public static String detach(ItemStack weapon, int slot) {
		String[] values = all(weapon);
		String id = slot >= 0 && slot < SLOTS ? values[slot] : null;
		if (id == null) {
			return null;
		}
		values[slot] = null;
		write(weapon, values);
		return id;
	}

	/** 뒤쪽 칸부터 하나 빼서 이름을 돌려준다. 없으면 null */
	public static String detachAny(ItemStack weapon) {
		for (int slot = SLOTS - 1; slot >= 0; slot--) {
			String id = detach(weapon, slot);
			if (id != null) {
				return id;
			}
		}
		return null;
	}

	/** 부착 화면의 칸 클릭: 같은 부착물이면 빼고, 같은 칸의 다른 부착물이면 바꿔 끼운다. */
	public static void handleAction(ServerPlayerEntity player, int index) {
		ItemStack weapon = player.getMainHandStack();
		if (index < 0 || index >= ALL.size() || !KitchenWeapons.isWeapon(weapon) || player.isSpectator()) {
			return;
		}
		Def wanted = ALL.get(index);
		if (!fits(wanted, weapon)) {
			return;
		}
		String current = get(weapon, wanted.slot());
		if (wanted.id().equals(current)) {
			detach(weapon, wanted.slot());
			player.getInventory().offerOrDrop(new ItemStack(wanted.item()));
			return;
		}
		int found = -1;
		for (int i = 0; i < player.getInventory().size(); i++) {
			if (player.getInventory().getStack(i).isOf(wanted.item())) {
				found = i;
				break;
			}
		}
		if (found < 0) {
			return;
		}
		if (current != null) {
			detach(weapon, wanted.slot());
			player.getInventory().offerOrDrop(new ItemStack(def(current).item()));
		}
		attach(weapon, wanted.id());
		player.getInventory().getStack(found).decrement(1);
		player.getWorld().playSound(null, player.getBlockPos(), net.minecraft.sound.SoundEvents.ITEM_ARMOR_EQUIP_CHAIN.value(),
				net.minecraft.sound.SoundCategory.PLAYERS, 0.8F, 1.4F);
	}

	// ------------------------------------------------------------ 효과

	/** 들어오는 피해에 부착물 효과를 더한다. */
	public static float modifyDamage(LivingEntity target, DamageSource source, float amount) {
		if (!(source.getAttacker() instanceof ServerPlayerEntity player) || target == player) {
			return amount;
		}
		ItemStack weapon = player.getMainHandStack();
		if (!KitchenWeapons.isWeapon(weapon)) {
			return amount;
		}
		String[] equipped = all(weapon);
		if (!any(equipped)) {
			return amount;
		}
		boolean direct = source.isOf(DamageTypes.PLAYER_ATTACK); // 스킬의 지속 피해가 되먹임되지 않게 전용 효과는 직접 타격에만
		for (String id : equipped) {
			if (id == null) {
				continue;
			}
			switch (id) {
				case "egg" -> amount *= 1.10F;
				case "salt" -> target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 0, false, true, false));
				case "chili" -> target.setOnFireForTicks(60);
				case "herb" -> heal(player);
				case "garlic" -> {
					if (target.getType().isIn(EntityTypeTags.UNDEAD)) {
						amount += 4.0F;
					}
				}
				case "scope" -> {
					if (player.distanceTo(target) >= 6.0F) {
						amount *= 1.20F;
					}
				}
				case "reddot" -> {
					amount *= 1.05F;
					target.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 60, 0, false, false, false));
				}
				case "suppressor" -> {
					if (target instanceof MobEntity mob && mob.getTarget() != player) { // 아직 나를 모르는 적: 기습
						amount *= 1.35F;
					}
				}
				case "brake" -> {
					if (direct) {
						target.takeKnockback(0.5, player.getX() - target.getX(), player.getZ() - target.getZ());
					}
				}
				case "flash" -> target.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 40, 0, false, true, false));
				case "grip_weight" -> amount *= 1.10F;
				case "forge_lens" -> {
					if (direct) {
						PurgatorySkills.addHeat(player, 3);
					}
				}
				case "whetstone" -> {
					if (direct && target.getWorld() instanceof ServerWorld world) {
						PurgatorySkills.addScorch(world, player, player.getMainHandStack(), target, 1);
					}
				}
				case "monocle" -> {
					if (direct) {
						GluttonySkills.addStacks(player, 1);
					}
				}
				case "polish" -> {
					if (direct && target.getWorld() instanceof ServerWorld world) {
						GluttonySkills.addBleed(world, player, player.getMainHandStack(), target, 1);
					}
				}
				case "napkin" -> {
					if (direct && !player.hasStatusEffect(StatusEffects.ABSORPTION)) { // 최대 흡수 체력은 효과가 정한다.
						player.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 100, 0, false, true, true));
					}
				}
				default -> {
				}
			}
		}
		return amount;
	}

	/** 들고 있는 동안만 켜지는 효과: 이동 속도, 넉백 저항, 야간 시야, 화염 저항 */
	public static void refreshPassives(ServerPlayerEntity player) {
		ItemStack weapon = player.getMainHandStack();
		String[] equipped = KitchenWeapons.isWeapon(weapon) ? all(weapon) : new String[SLOTS];
		double speed = has(equipped, "grip_light") ? 0.08 : has(equipped, "grip_weight") ? -0.04 : 0.0;
		setModifier(player, EntityAttributes.MOVEMENT_SPEED, SPEED_ID, speed, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		setModifier(player, EntityAttributes.KNOCKBACK_RESISTANCE, KNOCK_ID, has(equipped, "grip_stable") ? 0.5 : 0.0,
				EntityAttributeModifier.Operation.ADD_VALUE);
		effect(player, StatusEffects.NIGHT_VISION, has(equipped, "nightscope"), NIGHT);
		effect(player, StatusEffects.FIRE_RESISTANCE, has(equipped, "bellows"), FIREPROOF);
	}

	private static void setModifier(PlayerEntity player, RegistryEntry<EntityAttribute> attribute, Identifier id, double value,
			EntityAttributeModifier.Operation operation) {
		EntityAttributeInstance instance = player.getAttributeInstance(attribute);
		if (instance == null) {
			return;
		}
		EntityAttributeModifier current = instance.getModifier(id);
		if (value == 0.0) {
			if (current != null) {
				instance.removeModifier(id);
			}
		} else if (current == null || current.value() != value) {
			instance.removeModifier(id);
			instance.addTemporaryModifier(new EntityAttributeModifier(id, value, operation));
		}
	}

	private static void effect(PlayerEntity player, RegistryEntry<StatusEffect> effect, boolean wanted, Set<UUID> tracked) {
		if (wanted) {
			player.addStatusEffect(new StatusEffectInstance(effect, 300, 0, true, false, false));
			tracked.add(player.getUuid());
		} else if (tracked.remove(player.getUuid())) {
			player.removeStatusEffect(effect);
		}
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
