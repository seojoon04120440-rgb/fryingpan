package com.ares_spear;

import com.ares_spear.block.AresAltarBlock;
import com.ares_spear.block.AresAltarBlockEntity;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;

public final class ModBlocks {
    public static final AresAltarBlock ARES_ALTAR = Registry.register(Registries.BLOCK, AresSpearMod.id("ares_altar"),
            new AresAltarBlock(AbstractBlock.Settings.create()
                    .mapColor(MapColor.BLACK)
                    .strength(50.0f, 1200.0f)
                    .requiresTool()
                    .nonOpaque()
                    .luminance(state -> 9)
                    .sounds(BlockSoundGroup.POLISHED_DEEPSLATE)
                    .pistonBehavior(PistonBehavior.BLOCK)
                    .dropsNothing()));

    public static final BlockEntityType<AresAltarBlockEntity> ARES_ALTAR_ENTITY = Registry.register(
            Registries.BLOCK_ENTITY_TYPE, AresSpearMod.id("ares_altar"),
            FabricBlockEntityTypeBuilder.create(AresAltarBlockEntity::new, ARES_ALTAR).build());

    private ModBlocks() {}

    public static void register() {
        // static init
    }
}
