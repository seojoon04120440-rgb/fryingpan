package com.ares_spear.ritual;

import com.ares_spear.HeirState;
import com.ares_spear.ModBlocks;
import com.ares_spear.ModItems;
import com.ares_spear.ModPackets;
import com.ares_spear.ModSounds;
import com.ares_spear.block.AresAltarBlockEntity;
import com.ares_spear.combat.AresCombatHandler;
import com.ares_spear.combat.AresFx;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CampfireBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * The three-stage Succession Ritual.
 *
 *  tick  0..59   I. OMEN     rune circle unfolds, crimson rift gathers, monsters are thrown back,
 *                            dark and red particles spiral into the centre
 *  tick 60       II. DESCENT crimson lightning strikes the centre
 *  tick 60..92   ...         the ancient altar rises out of the ground with the spear planted in it,
 *                            the floor and four pillars form around it one block at a time
 *  later         III. SUCCESSION the heir pulls the spear out (AresAltarBlock#onUse -> claim)
 */
public final class SuccessionRitual {
    public static final int DESCEND_TICK = 60;
    public static final int END_TICK = 96;

    private static final List<SuccessionRitual> ACTIVE = new ArrayList<>();

    private final UUID owner;
    private final String ownerName;
    private final ServerWorld world;
    private final BlockPos center;
    private int age;

    private SuccessionRitual(ServerPlayerEntity player, BlockPos center) {
        this.owner = player.getUuid();
        this.ownerName = player.getGameProfile().getName();
        this.world = player.getServerWorld();
        this.center = center;
    }

    // ------------------------------------------------------------------ start
    public static boolean tryStart(ServerPlayerEntity player) {
        for (SuccessionRitual r : ACTIVE) {
            if (r.owner.equals(player.getUuid())) {
                player.sendMessage(Text.translatable("message.ares_spear.ritual_busy").formatted(Formatting.RED), true);
                return false;
            }
        }
        BlockPos center = findCenter(player);
        if (center == null) {
            player.sendMessage(Text.translatable("message.ares_spear.ritual_no_space").formatted(Formatting.RED), true);
            return false;
        }
        SuccessionRitual r = new SuccessionRitual(player, center);
        ACTIVE.add(r);
        Vec3d c = Vec3d.ofBottomCenter(center).add(0, 0.02, 0);
        ModPackets.vfx(r.world, ModPackets.FX_RUNE_CIRCLE, c, 4.5f, END_TICK + 20, 0);
        ModPackets.vfx(r.world, ModPackets.FX_RIFT, c, 7.0f, DESCEND_TICK, 0);
        r.world.playSound(null, center, ModSounds.RITUAL_OMEN, SoundCategory.PLAYERS, 2.0f, 1.0f);
        r.world.playSound(null, center, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 1.5f, 0.5f);
        ModPackets.playAnim(player, "ritual_invoke", true);
        AresCombatHandler.state(player).flag(HeirState.EV_RITUAL_START);
        player.sendMessage(Text.translatable("message.ares_spear.ritual_omen").formatted(Formatting.DARK_RED, Formatting.ITALIC), true);
        return true;
    }

    /** Ground in front of the player (3 blocks), searching a few blocks up and down. */
    private static BlockPos findCenter(ServerPlayerEntity player) {
        ServerWorld w = player.getServerWorld();
        Vec3d look = player.getRotationVector().multiply(1, 0, 1);
        if (look.lengthSquared() < 1e-4) look = new Vec3d(0, 0, 1);
        look = look.normalize();
        BlockPos base = BlockPos.ofFloored(player.getPos().add(look.multiply(3.2)));
        for (int dy = 2; dy >= -4; dy--) {
            BlockPos p = base.up(dy);
            BlockState at = w.getBlockState(p);
            BlockState above = w.getBlockState(p.up());
            BlockState below = w.getBlockState(p.down());
            if (at.isReplaceable() && above.isReplaceable() && !below.isReplaceable()
                    && below.isSideSolidFullSquare(w, p.down(), Direction.UP)) {
                return p;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ tick
    public static void tickAll(MinecraftServer server) {
        Iterator<SuccessionRitual> it = ACTIVE.iterator();
        while (it.hasNext()) {
            SuccessionRitual r = it.next();
            if (r.world.getServer() != server) continue;
            if (!r.world.isChunkLoaded(r.center)) {
                it.remove();
                continue;
            }
            r.tick();
            if (r.age > END_TICK) it.remove();
        }
    }

    private void tick() {
        age++;
        Vec3d c = Vec3d.ofBottomCenter(center);
        ServerPlayerEntity player = world.getServer().getPlayerManager().getPlayer(owner);
        if (age < DESCEND_TICK) {
            omen(c, player);
        } else if (age == DESCEND_TICK) {
            descend(c, player);
        } else {
            rise(c);
        }
    }

    private void omen(Vec3d c, ServerPlayerEntity player) {
        float t = age / (float) DESCEND_TICK;
        // particles spiral inward: dark smoke and crimson dust
        for (int i = 0; i < 3; i++) {
            double a = (age * 0.35) + i * (Math.PI * 2 / 3);
            double r = 4.2 * (1 - (age % 20) / 20.0) + 0.4;
            double x = c.x + Math.cos(a) * r, z = c.z + Math.sin(a) * r;
            world.spawnParticles(AresFx.CRIMSON, x, c.y + 0.15 + (1 - r / 4.6) * 1.6, z, 1, 0.02, 0.02, 0.02, 0);
            world.spawnParticles(ParticleTypes.LARGE_SMOKE, x, c.y + 0.2, z, 1, 0, 0.02, 0, 0.01);
        }
        // the rift: a crimson tear growing above the centre
        double h = 0.5 + t * 6.5;
        for (int i = 0; i < 4; i++) {
            double y = c.y + 0.5 + world.random.nextDouble() * h;
            world.spawnParticles(AresFx.CRIMSON_BIG, c.x + (world.random.nextDouble() - 0.5) * 0.15, y,
                    c.z + (world.random.nextDouble() - 0.5) * 0.15, 1, 0, 0, 0, 0);
        }
        if (age % 4 == 0) {
            world.spawnParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y + 1, c.z, 6, 2.5, 0.3, 2.5, 0.05);
        }
        // monsters are thrown out of the circle
        if (age % 10 == 0) {
            for (LivingEntity e : world.getEntitiesByClass(LivingEntity.class,
                    new net.minecraft.util.math.Box(center).expand(7), e -> e.isAlive() && !(e instanceof PlayerEntity))) {
                Vec3d d = e.getPos().subtract(c).multiply(1, 0, 1);
                if (d.lengthSquared() < 1e-4) d = new Vec3d(1, 0, 0);
                d = d.normalize();
                e.addVelocity(d.x * 0.9, 0.35, d.z * 0.9);
                e.velocityModified = true;
                if (e instanceof Monster) e.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 60, 0));
            }
            world.playSound(null, center, SoundEvents.ENTITY_WARDEN_HEARTBEAT, SoundCategory.PLAYERS, 1.2f, 0.5f + t * 0.6f);
        }
        if (age == 20 || age == 40) {
            world.playSound(null, center, SoundEvents.ENTITY_WITHER_AMBIENT, SoundCategory.PLAYERS, 0.6f, 0.4f + t * 0.3f);
        }
    }

    private void descend(Vec3d c, ServerPlayerEntity player) {
        // crimson lightning (cosmetic bolt so it never burns the area) + our own crimson bolt vfx
        LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(world);
        if (bolt != null) {
            bolt.refreshPositionAfterTeleport(c);
            bolt.setCosmetic(true);
            world.spawnEntity(bolt);
        }
        ModPackets.vfx(world, ModPackets.FX_CRIMSON_BOLT, c, 40f, 0, 0);
        ModPackets.vfx(world, ModPackets.FX_SHOCKWAVE, c.add(0, 0.05, 0), 0.5f, 7f, 14f);
        world.playSound(null, center, ModSounds.RITUAL_LIGHTNING, SoundCategory.WEATHER, 6.0f, 1.0f);
        world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 0.5, c.z, 1, 0, 0, 0, 0);
        world.spawnParticles(ParticleTypes.LAVA, c.x, c.y + 0.5, c.z, 30, 0.8, 0.3, 0.8, 0.2);
        world.spawnParticles(AresFx.CRIMSON_BIG, c.x, c.y + 3, c.z, 120, 0.3, 3, 0.3, 0.05);
        // the altar, planted with the spear, starts rising
        BlockState altar = ModBlocks.ARES_ALTAR.getDefaultState();
        world.setBlockState(center, altar, Block.NOTIFY_ALL);
        if (world.getBlockEntity(center) instanceof AresAltarBlockEntity be) {
            be.setHeir(owner, ownerName);
        }
        if (player != null) {
            AresCombatHandler.state(player).flag(HeirState.EV_RITUAL_DESCEND);
            ModPackets.playAnim(player, "ascension", true);
            player.sendMessage(Text.translatable("message.ares_spear.ritual_descend").formatted(Formatting.RED, Formatting.BOLD), true);
        }
    }

    private void rise(Vec3d c) {
        int t = age - DESCEND_TICK;
        // the floor forms ring by ring, then the four pillars
        if (t == 4) placeRing(1);
        if (t == 10) placeRing(2);
        int[][] pillars = {{-2, -2}, {2, -2}, {2, 2}, {-2, 2}};
        if (t >= 16 && t < 16 + 4 * 4 && (t - 16) % 4 == 0) {
            int[] p = pillars[(t - 16) / 4];
            buildPillar(center.add(p[0], 0, p[1]));
        }
        if (t % 3 == 0 && t < 30) {
            world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.POLISHED_BLACKSTONE.getDefaultState()),
                    c.x, c.y + 0.2, c.z, 20, 1.5, 0.1, 1.5, 0.15);
            world.playSound(null, center, SoundEvents.BLOCK_DEEPSLATE_BREAK, SoundCategory.BLOCKS, 1.0f, 0.5f);
        }
        if (t == AresAltarBlockEntity.RISE_TICKS) {
            world.playSound(null, center, SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.BLOCKS, 1.0f, 0.5f);
            ServerPlayerEntity player = world.getServer().getPlayerManager().getPlayer(owner);
            if (player != null) {
                player.sendMessage(Text.translatable("message.ares_spear.ritual_ready").formatted(Formatting.GOLD), true);
            }
        }
    }

    private void placeRing(int ring) {
        for (int dx = -ring; dx <= ring; dx++) {
            for (int dz = -ring; dz <= ring; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != ring && !(ring == 1 && dx == 0 && dz == 0)) continue;
                BlockPos p = center.add(dx, -1, dz);
                BlockState block;
                if (dx == 0 && dz == 0) block = Blocks.CRYING_OBSIDIAN.getDefaultState();
                else if (ring == 1) block = Blocks.POLISHED_BLACKSTONE.getDefaultState();
                else if (Math.abs(dx) == 2 && Math.abs(dz) == 2) block = Blocks.GILDED_BLACKSTONE.getDefaultState();
                else if (dx == 0 || dz == 0) block = Blocks.CHISELED_POLISHED_BLACKSTONE.getDefaultState();
                else block = Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState();
                replaceGround(p, block);
            }
        }
        if (ring == 1) replaceGround(center.down(), Blocks.CRYING_OBSIDIAN.getDefaultState());
    }

    private void replaceGround(BlockPos p, BlockState block) {
        BlockState old = world.getBlockState(p);
        if (old.hasBlockEntity() || old.getHardness(world, p) < 0 || old.getHardness(world, p) > 30) return;
        world.setBlockState(p, block, Block.NOTIFY_ALL);
        world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, block), p.getX() + 0.5, p.getY() + 1.05,
                p.getZ() + 0.5, 6, 0.3, 0.05, 0.3, 0.05);
    }

    private void buildPillar(BlockPos base) {
        BlockState[] parts = {
                Blocks.CHISELED_POLISHED_BLACKSTONE.getDefaultState(),
                Blocks.POLISHED_BLACKSTONE_BRICK_WALL.getDefaultState(),
                Blocks.CAMPFIRE.getDefaultState().with(CampfireBlock.LIT, true).with(CampfireBlock.SIGNAL_FIRE, false)
        };
        for (int i = 0; i < parts.length; i++) {
            BlockPos p = base.up(i);
            if (!world.getBlockState(p).isReplaceable()) return;
            world.setBlockState(p, parts[i], Block.NOTIFY_ALL);
        }
        world.playSound(null, base, SoundEvents.BLOCK_POLISHED_DEEPSLATE_PLACE, SoundCategory.BLOCKS, 1.2f, 0.6f);
        world.spawnParticles(ParticleTypes.FLAME, base.getX() + 0.5, base.getY() + 2.6, base.getZ() + 0.5, 10, 0.15, 0.2, 0.15, 0.03);
    }

    // ------------------------------------------------------------------ III. succession
    public static void claim(ServerPlayerEntity player, BlockPos pos, AresAltarBlockEntity altar) {
        ServerWorld world = player.getServerWorld();
        altar.takeSpear();
        Vec3d c = Vec3d.ofBottomCenter(pos).add(0, 1, 0);

        // the spear goes into the heir's hand
        ItemStack spear = new ItemStack(ModItems.SPEAR_OF_ARES);
        if (player.getMainHandStack().isEmpty()) {
            player.setStackInHand(Hand.MAIN_HAND, spear);
        } else if (!player.getInventory().insertStack(spear)) {
            player.dropItem(spear, false);
        }

        // shockwave: monsters are hurt and thrown, everyone else is pushed back
        for (Entity e : world.getOtherEntities(player, new net.minecraft.util.math.Box(pos).expand(8), Entity::isAlive)) {
            Vec3d d = e.getPos().subtract(c).multiply(1, 0, 1);
            double dist = Math.max(0.5, d.length());
            if (dist > 8) continue;
            d = d.normalize();
            double k = 1.0 - dist / 9.0;
            e.addVelocity(d.x * 1.4 * k, 0.5 * k + 0.15, d.z * 1.4 * k);
            e.velocityModified = true;
            if (e instanceof Monster && e instanceof LivingEntity le) {
                le.damage(world.getDamageSources().playerAttack(player), 10f * (float) k + 2f);
            }
        }
        world.playSound(null, pos, ModSounds.RITUAL_CLAIM, SoundCategory.PLAYERS, 3.0f, 1.0f);
        world.playSound(null, pos, SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.PLAYERS, 1.2f, 0.7f);
        ModPackets.vfx(world, ModPackets.FX_CLAIM, c, 0, 0, 0);
        ModPackets.vfx(world, ModPackets.FX_SHOCKWAVE, c.add(0, -0.9, 0), 0.5f, 9f, 16f);
        ModPackets.vfx(world, ModPackets.FX_SHOCKWAVE, c.add(0, -0.9, 0), 0.5f, 5f, 10f);
        world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        world.spawnParticles(AresFx.CRIMSON_BIG, c.x, c.y + 1.5, c.z, 160, 0.4, 2.5, 0.4, 0.1);
        world.spawnParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 60, 2.5, 0.2, 2.5, 0.08);

        ModPackets.playAnim(player, "ritual_claim", true);

        // initial awakening: the war god's blessing
        HeirState s = AresCombatHandler.state(player);
        s.rage = Math.max(s.rage, 60f);
        s.addRage(0);
        s.flag(HeirState.EV_CLAIM);
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 600, 1));
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 600, 1));
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 600, 0));
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 200, 1));
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 1200, 0));

        // the oath, and the news to every player nearby
        String name = player.getGameProfile().getName();
        player.networkHandler.sendPacket(new TitleFadeS2CPacket(10, 70, 25));
        player.networkHandler.sendPacket(new TitleS2CPacket(Text.translatable("title.ares_spear.heir").formatted(Formatting.DARK_RED, Formatting.BOLD)));
        player.networkHandler.sendPacket(new SubtitleS2CPacket(Text.translatable("title.ares_spear.heir_sub").formatted(Formatting.GOLD)));
        Text oath = Text.translatable("message.ares_spear.oath", name).formatted(Formatting.RED, Formatting.ITALIC);
        for (ServerPlayerEntity p : world.getServer().getPlayerManager().getPlayerList()) {
            if (p.getWorld() == world && p.squaredDistanceTo(c) < 128 * 128) {
                p.sendMessage(oath, false);
                if (p != player) {
                    p.sendMessage(Text.translatable("message.ares_spear.heir_announce", name).formatted(Formatting.GOLD, Formatting.BOLD), true);
                    p.playSound(SoundEvents.ENTITY_ENDER_DRAGON_GROWL, SoundCategory.PLAYERS, 0.6f, 1.3f);
                }
            }
        }
    }
}
