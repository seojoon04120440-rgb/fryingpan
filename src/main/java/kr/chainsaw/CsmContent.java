package kr.chainsaw;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.text.Text;
import net.minecraft.world.biome.BiomeKeys;

/** 엔티티, 블록, 아이템 등록 */
public final class CsmContent {
	public static EntityType<PochitaEntity> POCHITA;
	public static EntityType<YakuzaEntity> YAKUZA;
	public static EntityType<ZombieDevilEntity> ZOMBIE_DEVIL;

	public static Block TRASH_CAN;
	public static BlockEntityType<TrashCanBlockEntity> TRASH_CAN_ENTITY;

	public static Item JAM_TOAST;
	public static Item TRASH_CAN_ITEM;

	public static final RegistryKey<ItemGroup> GROUP = RegistryKey.of(RegistryKeys.ITEM_GROUP, ChainsawMod.id("main"));

	private CsmContent() {
	}

	static void register() {
		POCHITA = entity("pochita", EntityType.Builder.<PochitaEntity>create(PochitaEntity::new, SpawnGroup.CREATURE)
				.dimensions(0.7F, 0.8F).eyeHeight(0.6F).maxTrackingRange(10));
		FabricDefaultAttributeRegistry.register(POCHITA, PochitaEntity.createAttributes());

		YAKUZA = entity("yakuza", EntityType.Builder.<YakuzaEntity>create(YakuzaEntity::new, SpawnGroup.MISC)
				.dimensions(0.6F, 1.95F).eyeHeight(1.74F).maxTrackingRange(8));
		FabricDefaultAttributeRegistry.register(YAKUZA, HostileEntity.createHostileAttributes()
				.add(EntityAttributes.MAX_HEALTH, 20.0)
				.add(EntityAttributes.MOVEMENT_SPEED, 0.25));

		ZOMBIE_DEVIL = entity("zombie_devil", EntityType.Builder.<ZombieDevilEntity>create(ZombieDevilEntity::new, SpawnGroup.MONSTER)
				.dimensions(0.6F, 1.95F).eyeHeight(1.74F).maxTrackingRange(10));
		FabricDefaultAttributeRegistry.register(ZOMBIE_DEVIL, ZombieEntity.createZombieAttributes()
				.add(EntityAttributes.MAX_HEALTH, ZombieDevilEntity.HEALTH)
				.add(EntityAttributes.ATTACK_DAMAGE, 9.0)
				.add(EntityAttributes.ARMOR, 8.0)
				.add(EntityAttributes.MOVEMENT_SPEED, 0.24)
				.add(EntityAttributes.KNOCKBACK_RESISTANCE, 0.8)
				.add(EntityAttributes.FOLLOW_RANGE, 64.0)
				.add(EntityAttributes.SCALE, 1.7));

		RegistryKey<Block> canKey = RegistryKey.of(RegistryKeys.BLOCK, ChainsawMod.id("trash_can"));
		TRASH_CAN = Registry.register(Registries.BLOCK, canKey, new TrashCanBlock(AbstractBlock.Settings.create()
				.registryKey(canKey).mapColor(MapColor.DARK_GREEN).strength(2.0F, 6.0F)
				.sounds(BlockSoundGroup.METAL).nonOpaque()));
		TRASH_CAN_ENTITY = Registry.register(Registries.BLOCK_ENTITY_TYPE, ChainsawMod.id("trash_can"),
				FabricBlockEntityTypeBuilder.create(TrashCanBlockEntity::new, TRASH_CAN).build());

		RegistryKey<Item> toastKey = RegistryKey.of(RegistryKeys.ITEM, ChainsawMod.id("jam_toast"));
		JAM_TOAST = Registry.register(Registries.ITEM, toastKey, new Item(new Item.Settings().registryKey(toastKey)
				.food(new FoodComponent.Builder().nutrition(6).saturationModifier(0.7F).build())));
		RegistryKey<Item> canItemKey = RegistryKey.of(RegistryKeys.ITEM, ChainsawMod.id("trash_can"));
		TRASH_CAN_ITEM = Registry.register(Registries.ITEM, canItemKey,
				new BlockItem(TRASH_CAN, new Item.Settings().registryKey(canItemKey).useBlockPrefixedTranslationKey()));

		Registry.register(Registries.ITEM_GROUP, GROUP, FabricItemGroup.builder()
				.icon(() -> new ItemStack(JAM_TOAST))
				.displayName(Text.translatable("itemGroup.chainsawman"))
				.entries((context, entries) -> {
					entries.add(JAM_TOAST);
					entries.add(TRASH_CAN_ITEM);
				})
				.build());

		// 포치타는 평원·숲·초원에서 드물게 다친 채 나타난다.
		BiomeModifications.addSpawn(BiomeSelectors.includeByKey(BiomeKeys.PLAINS, BiomeKeys.SUNFLOWER_PLAINS,
				BiomeKeys.FOREST, BiomeKeys.BIRCH_FOREST, BiomeKeys.MEADOW, BiomeKeys.TAIGA, BiomeKeys.SAVANNA),
				SpawnGroup.CREATURE, POCHITA, 4, 1, 1);
	}

	private static <T extends net.minecraft.entity.Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
		RegistryKey<EntityType<?>> key = RegistryKey.of(RegistryKeys.ENTITY_TYPE, ChainsawMod.id(name));
		return Registry.register(Registries.ENTITY_TYPE, key, builder.build(key));
	}

}
