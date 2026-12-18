package com.ares_spear.test;

import com.ares_spear.AresSpearMod;
import com.ares_spear.HeirState;
import com.ares_spear.ModBlocks;
import com.ares_spear.ModItems;
import com.ares_spear.block.AresAltarBlockEntity;
import com.ares_spear.combat.AresCombatHandler;
import com.ares_spear.ritual.SuccessionRitual;
import com.mojang.authlib.GameProfile;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.data.gson.AnimationSerializing;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.io.DataInputStream;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;

/**
 * Server game tests (./gradlew runGametest). They run the real ritual, combat and data loading
 * on a headless server; rendering is not covered.
 */
public class AresGameTests implements FabricGameTest {
    private static final String[] ANIMS = {"spear_idle", "spear_walk", "spear_thrust", "wars_roar", "slam_charge", "slam_air",
            "slam_impact", "execution", "ascension", "ritual_invoke", "ritual_claim"};

    private static ServerPlayerEntity heir(TestContext ctx, String name, BlockPos rel, float yaw) {
        FakePlayer p = FakePlayer.get(ctx.getWorld(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        Vec3d abs = Vec3d.ofBottomCenter(ctx.getAbsolutePos(rel));
        p.refreshPositionAndAngles(abs.x, abs.y, abs.z, yaw, 0f);
        p.setHeadYaw(yaw);
        return p;
    }

    private static void floor(TestContext ctx) {
        for (int x = -2; x <= 10; x++) {
            for (int z = -2; z <= 10; z++) {
                ctx.setBlockState(x, 0, z, Blocks.STONE);
                for (int y = 1; y <= 4; y++) ctx.setBlockState(x, y, z, Blocks.AIR);
            }
        }
    }

    @GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 220)
    public void ritualRaisesAltarAndHeirClaimsSpear(TestContext ctx) {
        floor(ctx);
        ServerPlayerEntity p = heir(ctx, "ares_ritual", new BlockPos(4, 1, 1), 0f); // facing +Z
        ctx.assertTrue(SuccessionRitual.tryStart(p), "ritual should start on open ground");
        ctx.assertTrue(!SuccessionRitual.tryStart(p), "a second ritual must be refused while one runs");
        ctx.runAtTick(SuccessionRitual.END_TICK + 10, () -> {
            BlockPos center = ctx.getAbsolutePos(new BlockPos(4, 1, 4));
            ctx.assertTrue(ctx.getWorld().getBlockState(center).isOf(ModBlocks.ARES_ALTAR), "altar must stand at the ritual centre");
            if (!(ctx.getWorld().getBlockEntity(center) instanceof AresAltarBlockEntity be)) {
                ctx.throwGameTestException("altar block entity missing");
                return;
            }
            ctx.assertTrue(be.hasSpear(), "the spear must be planted in the altar");
            ctx.assertTrue(p.getUuid().equals(be.heir()), "the ritual caster is the destined heir");
            ctx.assertTrue(ctx.getWorld().getBlockState(center.add(2, 0, 2)).isOf(Blocks.CHISELED_POLISHED_BLACKSTONE),
                    "pillars must be built");
            SuccessionRitual.claim(p, center, be);
            ctx.assertTrue(p.getMainHandStack().isOf(ModItems.SPEAR_OF_ARES), "heir must receive the spear");
            ctx.assertTrue(!be.hasSpear(), "the altar must be empty after the claim");
            ctx.assertTrue(AresCombatHandler.state(p).rage >= 60f, "claim grants the initial awakening");
            ctx.complete();
        });
    }

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void thrustPiercesEveryTargetOnTheLine(TestContext ctx) {
        floor(ctx);
        ServerPlayerEntity p = heir(ctx, "ares_thrust", new BlockPos(3, 1, 0), 0f);
        p.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.SPEAR_OF_ARES));
        ZombieEntity a = ctx.spawnEntity(EntityType.ZOMBIE, 3, 1, 2);
        ZombieEntity b = ctx.spawnEntity(EntityType.ZOMBIE, 3, 1, 5);
        a.setAiDisabled(true);
        b.setAiDisabled(true);
        float rage0 = AresCombatHandler.state(p).rage;
        AresCombatHandler.tryThrust(p);
        ctx.assertTrue(a.getHealth() < a.getMaxHealth(), "first target on the line must be hit");
        ctx.assertTrue(b.getHealth() < b.getMaxHealth(), "the thrust must pierce to the second target (4.5 blocks)");
        ctx.assertTrue(AresCombatHandler.state(p).rage > rage0, "a hit feeds bloodlust");
        float hb = b.getHealth();
        AresCombatHandler.tryThrust(p);
        ctx.assertTrue(b.getHealth() == hb, "the thrust cooldown must stop an instant second thrust");
        ctx.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void roarTurnsMonstersOnEachOther(TestContext ctx) {
        floor(ctx);
        ServerPlayerEntity p = heir(ctx, "ares_roar", new BlockPos(4, 1, 4), 0f);
        p.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.SPEAR_OF_ARES));
        ZombieEntity[] z = {
                ctx.spawnEntity(EntityType.ZOMBIE, 1, 1, 1),
                ctx.spawnEntity(EntityType.ZOMBIE, 7, 1, 1),
                ctx.spawnEntity(EntityType.ZOMBIE, 4, 1, 7)};
        AresCombatHandler.tryRoar(p);
        for (ZombieEntity e : z) {
            ctx.assertTrue(e.hasStatusEffect(StatusEffects.GLOWING), "roar makes monsters glow");
            ctx.assertTrue(e.hasStatusEffect(StatusEffects.SLOWNESS), "roar binds monsters");
            ctx.assertTrue(e.getTarget() instanceof ZombieEntity && e.getTarget() != e, "each monster must hunt another monster");
        }
        ctx.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void spearNeverLosesDurability(TestContext ctx) {
        ItemStack s = new ItemStack(ModItems.SPEAR_OF_ARES);
        ctx.assertTrue(!s.getItem().isDamageable(), "spear must not be damageable");
        ctx.assertTrue(!s.isDamageable(), "stack must not be damageable");
        ServerPlayerEntity p = heir(ctx, "ares_dura", new BlockPos(1, 1, 1), 0f);
        s.setDamage(50);
        s.getItem().inventoryTick(s, ctx.getWorld(), p, 0, true);
        ctx.assertTrue(s.getDamage() == 0, "any damage is repaired at once");
        ctx.assertTrue(HeirState.stageOf(0) == 0 && HeirState.stageOf(10) == 1 && HeirState.stageOf(40) == 2
                && HeirState.stageOf(80) == 3 && HeirState.stageOf(100) == 3, "bloodlust stage thresholds");
        ctx.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void playerMotionsAndMeshesLoad(TestContext ctx) {
        for (String name : ANIMS) {
            try (InputStream in = AresSpearMod.class.getResourceAsStream("/assets/ares_spear/player_animation/" + name + ".json")) {
                ctx.assertTrue(in != null, "missing motion " + name);
                List<KeyframeAnimation> list = AnimationSerializing.deserializeAnimation(in);
                ctx.assertTrue(!list.isEmpty(), "motion did not parse: " + name);
                Object n = list.get(0).extraData.get("name");
                ctx.assertTrue(name.equals(String.valueOf(n).replace("\"", "")), "motion name must match its id: " + name + " / " + n);
            } catch (Exception e) {
                ctx.throwGameTestException("motion " + name + " failed: " + e);
            }
        }
        for (String[] mesh : new String[][]{{"spear", "1500"}, {"altar", "200"}}) {
            try (InputStream in = AresSpearMod.class.getResourceAsStream("/assets/ares_spear/meshes/" + mesh[0] + ".bin");
                 DataInputStream din = new DataInputStream(in)) {
                ctx.assertTrue(din.readInt() == 0x4152534D, "mesh magic " + mesh[0]);
                din.readInt();
                int parts = din.readInt();
                int quads = 0;
                for (int i = 0; i < parts; i++) {
                    din.readUTF();
                    din.readByte();
                    int q = din.readInt();
                    quads += q;
                    ctx.assertTrue(din.skipBytes(q * 32 * 4) == q * 32 * 4, "mesh truncated " + mesh[0]);
                }
                ctx.assertTrue(quads >= Integer.parseInt(mesh[1]), "mesh too small " + mesh[0] + ": " + quads);
            } catch (Exception e) {
                ctx.throwGameTestException("mesh " + mesh[0] + " failed: " + e);
            }
        }
        ctx.complete();
    }
}
