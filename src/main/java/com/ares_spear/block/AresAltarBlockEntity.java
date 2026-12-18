package com.ares_spear.block;

import com.ares_spear.ModBlocks;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.UUID;

/**
 * The altar raised by the Succession Ritual. Holds the planted spear and its destined heir.
 * {@code age} drives the rising animation (client) and the heartbeat ambience (server).
 */
public class AresAltarBlockEntity extends BlockEntity {
    public static final int RISE_TICKS = 34;

    private boolean hasSpear = true;
    @Nullable
    private UUID heir;
    private String heirName = "";
    public int age;
    /** client only: tick when the spear was pulled, for the release flash */
    public int claimedAt = -1;

    public AresAltarBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.ARES_ALTAR_ENTITY, pos, state);
    }

    public boolean hasSpear() {
        return hasSpear;
    }

    @Nullable
    public UUID heir() {
        return heir;
    }

    public String heirName() {
        return heirName;
    }

    public void setHeir(UUID uuid, String name) {
        this.heir = uuid;
        this.heirName = name;
        sync();
    }

    public void takeSpear() {
        this.hasSpear = false;
        sync();
    }

    public float riseProgress(float tickDelta) {
        return Math.min(1f, (age + tickDelta) / RISE_TICKS);
    }

    public void sync() {
        markDirty();
        if (world != null && !world.isClient) {
            world.updateListeners(pos, getCachedState(), getCachedState(), 3);
        }
    }

    public static void clientTick(World world, BlockPos pos, BlockState state, AresAltarBlockEntity be) {
        be.age++;
        if (be.hasSpear && world.random.nextInt(3) == 0) {
            double a = world.random.nextDouble() * Math.PI * 2;
            double r = 0.42;
            world.addParticle(new DustParticleEffect(new Vector3f(0.9f, 0.1f, 0.08f), 0.7f),
                    pos.getX() + 0.5 + Math.cos(a) * r, pos.getY() + 0.86, pos.getZ() + 0.5 + Math.sin(a) * r,
                    0, 0.02, 0);
        }
        if (be.age < RISE_TICKS) {
            // dust and debris thrown up while the altar breaks through the ground
            for (int i = 0; i < 3; i++) {
                world.addParticle(ParticleTypes.LARGE_SMOKE,
                        pos.getX() + world.random.nextDouble(), pos.getY() + 0.1, pos.getZ() + world.random.nextDouble(),
                        (world.random.nextDouble() - 0.5) * 0.1, 0.08, (world.random.nextDouble() - 0.5) * 0.1);
            }
        }
    }

    public static void serverTick(World world, BlockPos pos, BlockState state, AresAltarBlockEntity be) {
        be.age++;
        if (be.hasSpear && be.age > RISE_TICKS && be.age % 40 == 0 && world instanceof ServerWorld sw) {
            // heartbeat of the war god while the spear waits
            sw.playSound(null, pos, SoundEvents.ENTITY_WARDEN_HEARTBEAT, SoundCategory.BLOCKS, 0.7f, 0.6f);
            sw.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                    4, 0.25, 0.05, 0.25, 0.01);
        }
    }

    @Override
    protected void writeNbt(NbtCompound nbt) {
        super.writeNbt(nbt);
        nbt.putBoolean("HasSpear", hasSpear);
        if (heir != null) nbt.putUuid("Heir", heir);
        nbt.putString("HeirName", heirName);
        nbt.putInt("Age", Math.min(age, 100000));
    }

    @Override
    public void readNbt(NbtCompound nbt) {
        super.readNbt(nbt);
        hasSpear = !nbt.contains("HasSpear") || nbt.getBoolean("HasSpear");
        heir = nbt.containsUuid("Heir") ? nbt.getUuid("Heir") : null;
        heirName = nbt.getString("HeirName");
        int a = nbt.getInt("Age");
        // the client keeps its own counter for the rise animation; only adopt the server's when far off
        if (world == null || !world.isClient || Math.abs(a - age) > 10) age = a;
    }

    @Nullable
    @Override
    public Packet<ClientPlayPacketListener> toUpdatePacket() {
        return BlockEntityUpdateS2CPacket.create(this);
    }

    @Override
    public NbtCompound toInitialChunkDataNbt() {
        return createNbt();
    }
}
