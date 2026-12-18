package com.ares_spear.combat;

import com.ares_spear.HeirState;
import com.ares_spear.ModItems;
import com.ares_spear.ModPackets;
import com.ares_spear.ModSounds;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.block.BlockState;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Everything the heir does in a fight, server authoritative.
 *
 * - Extended Thrust: 6.5 block line, pierces every target on the line, shield guard break + stagger,
 *   crimson slash trail, +9 bloodlust.
 * - Execution: a kill at bloodlust 50+ (or stage 3) bursts crimson, +22 bloodlust; every kill counts
 *   toward the kill combo, which also stretches the time before bloodlust drains.
 * - Bloodlust stages 1-3 with buffs, aura and (stage 3) aggro pressure on nearby monsters.
 * - War's Roar: radius 12, monsters are slowed, glow and are turned against each other (re-asserted
 *   every tick while the confusion lasts), red spark links between the confused pairs.
 * - Meteor Slam: leap -> dive (no fall damage) -> impact shockwave -> 3 ticks later the outer ring
 *   launches everything in it into the air.
 */
public final class AresCombatHandler {
    public static final double THRUST_RANGE = 6.5;
    public static final double ROAR_RADIUS = 12.0;

    private static final Map<UUID, HeirState> STATES = new HashMap<>();
    private static final List<Scheduled> TASKS = new ArrayList<>();
    private static final Map<UUID, Confusion> CONFUSED = new HashMap<>();

    private record Scheduled(MinecraftServer server, int[] ticks, Runnable run) {}

    private static final class Confusion {
        final ServerWorld world;
        final UUID target;
        final UUID heir;
        int ticks;

        Confusion(ServerWorld world, UUID target, UUID heir, int ticks) {
            this.world = world;
            this.target = target;
            this.heir = heir;
            this.ticks = ticks;
        }
    }

    private AresCombatHandler() {}

    public static HeirState state(ServerPlayerEntity player) {
        return STATES.computeIfAbsent(player.getUuid(), u -> new HeirState());
    }

    public static boolean holdsSpear(PlayerEntity player) {
        return player.getMainHandStack().isOf(ModItems.SPEAR_OF_ARES);
    }

    public static void schedule(MinecraftServer server, int delay, Runnable run) {
        TASKS.add(new Scheduled(server, new int[]{delay}, run));
    }

    // ------------------------------------------------------------------ registration
    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(AresCombatHandler::tick);

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (source.getAttacker() instanceof ServerPlayerEntity player && holdsSpear(player) && entity != player) {
                onKill(player, entity);
            }
        });

        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayerEntity player && source.isOf(DamageTypes.FALL)) {
                HeirState s = STATES.get(player.getUuid());
                return s == null || (s.noFallTicks <= 0 && !s.slamming());
            }
            return true;
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> STATES.remove(handler.player.getUuid()));
    }

    // ------------------------------------------------------------------ main tick
    private static void tick(MinecraftServer server) {
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            tickPlayer(player, state(player));
        }
        Iterator<Scheduled> it = TASKS.iterator();
        List<Runnable> due = new ArrayList<>();
        while (it.hasNext()) {
            Scheduled t = it.next();
            if (t.server != server) continue;
            if (--t.ticks[0] <= 0) {
                due.add(t.run);
                it.remove();
            }
        }
        due.forEach(Runnable::run);
        tickConfusion();
    }

    private static void tickPlayer(ServerPlayerEntity player, HeirState s) {
        boolean holding = holdsSpear(player);
        if (s.thrustCd > 0) s.thrustCd--;
        if (s.roarCd > 0) { s.roarCd--; if (s.roarCd % 10 == 0) s.dirty = true; }
        if (s.slamCd > 0) { s.slamCd--; if (s.slamCd % 10 == 0) s.dirty = true; }
        if (s.ascendCd > 0) s.ascendCd--;
        if (s.noFallTicks > 0) s.noFallTicks--;

        // combo and bloodlust drain
        if (s.comboTimer > 0 && --s.comboTimer == 0) {
            s.combo = 0;
            s.dirty = true;
        }
        if (s.grace > 0) {
            s.grace--;
        } else if (s.rage > 0) {
            s.rage = Math.max(0, s.rage - (holding ? 0.32f : 0.8f));
            if (player.age % 5 == 0) s.dirty = true;
        }

        int newStage = HeirState.stageOf(s.rage);
        if (newStage != s.stage) {
            if (newStage == 3 && s.stage < 3 && holding) ascend(player, s);
            s.stage = newStage;
            s.dirty = true;
        }

        if (holding) {
            applyStageBuffs(player, s);
            aura(player, s);
            if (s.stage == 3 && player.age % 20 == 0) aggroPressure(player);
        }

        if (s.slamming()) tickSlam(player, s);

        s.lastPos = player.getPos();
        if (++s.syncTimer >= 10 || s.dirty) {
            s.syncTimer = 0;
            ModPackets.sendState(player, s);
        }
    }

    private static void applyStageBuffs(ServerPlayerEntity player, HeirState s) {
        if (player.age % 10 != 0) return;
        if (s.stage >= 2) {
            int amp = s.stage == 3 ? 1 : 0;
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 40, amp, true, false, true));
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 40, amp, true, false, true));
        }
        if (s.stage == 3) {
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 40, 0, true, false, true));
        }
    }

    /** Visible to everyone: stage 1 rune pulse, stage 2 embers + afterimage trail, stage 3 helix aura. */
    private static void aura(ServerPlayerEntity player, HeirState s) {
        ServerWorld w = player.getServerWorld();
        Vec3d p = player.getPos();
        s.auraTick++;
        switch (s.stage) {
            case 1 -> {
                if (s.auraTick % 20 == 0) AresFx.ring(w, AresFx.CRIMSON_SMALL, p.add(0, 0.1, 0), 0.8, 14, 0.0);
            }
            case 2 -> {
                if (s.auraTick % 3 == 0) {
                    w.spawnParticles(AresFx.EMBER_FADE, p.x, p.y + 1.0, p.z, 2, 0.3, 0.5, 0.3, 0.01);
                }
                Vec3d moved = p.subtract(s.lastPos);
                if (moved.horizontalLengthSquared() > 0.02) {
                    // afterimage: a fading crimson silhouette left behind where the heir just was
                    for (int i = 0; i < 4; i++) {
                        w.spawnParticles(AresFx.BLOOD_FADE, s.lastPos.x, s.lastPos.y + 0.2 + i * 0.45, s.lastPos.z,
                                1, 0.12, 0.05, 0.12, 0);
                    }
                }
            }
            case 3 -> {
                double a = s.auraTick * 0.35;
                for (int k = 0; k < 2; k++) {
                    double ang = a + k * Math.PI;
                    double y = (s.auraTick % 20) / 20.0 * 2.0;
                    w.spawnParticles(AresFx.CRIMSON, p.x + Math.cos(ang) * 0.75, p.y + y, p.z + Math.sin(ang) * 0.75,
                            1, 0, 0, 0, 0);
                }
                if (s.auraTick % 4 == 0) w.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y + 0.1, p.z, 2, 0.35, 0.0, 0.35, 0.01);
                if (s.auraTick % 2 == 0) w.spawnParticles(AresFx.EMBER_FADE, p.x, p.y + 1.2, p.z, 1, 0.35, 0.6, 0.35, 0.02);
                Vec3d moved = p.subtract(s.lastPos);
                if (moved.horizontalLengthSquared() > 0.02) {
                    for (int i = 0; i < 5; i++) {
                        w.spawnParticles(AresFx.BLOOD_FADE, s.lastPos.x, s.lastPos.y + 0.1 + i * 0.4, s.lastPos.z,
                                1, 0.15, 0.05, 0.15, 0);
                    }
                }
            }
            default -> {
            }
        }
    }

    /** Stage 3: monsters around the heir are pulled into the fight and shaken. */
    private static void aggroPressure(ServerPlayerEntity player) {
        ServerWorld w = player.getServerWorld();
        for (MobEntity mob : w.getEntitiesByClass(MobEntity.class, player.getBoundingBox().expand(10),
                m -> m instanceof Monster && m.isAlive())) {
            if (CONFUSED.containsKey(mob.getUuid())) continue;
            if (mob.getTarget() == null && mob.canSee(player)) mob.setTarget(player);
            mob.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 40, 0, true, false));
        }
    }

    private static void ascend(ServerPlayerEntity player, HeirState s) {
        if (s.ascendCd > 0) return;
        s.ascendCd = 300;
        ServerWorld w = player.getServerWorld();
        Vec3d p = player.getPos();
        for (Entity e : w.getOtherEntities(player, player.getBoundingBox().expand(5), e -> isEnemy(player, e))) {
            Vec3d d = e.getPos().subtract(p).multiply(1, 0, 1);
            if (d.lengthSquared() < 1e-4) d = new Vec3d(1, 0, 0);
            d = d.normalize();
            e.addVelocity(d.x * 1.1, 0.45, d.z * 1.1);
            e.velocityModified = true;
            if (e instanceof LivingEntity le) le.damage(player.getDamageSources().playerAttack(player), 6f);
        }
        w.playSound(null, player.getBlockPos(), ModSounds.BLOODLUST_ASCENSION, SoundCategory.PLAYERS, 2.0f, 1.0f);
        w.spawnParticles(AresFx.CRIMSON_BIG, p.x, p.y + 1, p.z, 80, 0.6, 1.0, 0.6, 0.15);
        w.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y + 0.2, p.z, 40, 1.5, 0.1, 1.5, 0.05);
        ModPackets.vfx(w, ModPackets.FX_ASCENSION, p, 0, 0, 0);
        ModPackets.vfx(w, ModPackets.FX_SHOCKWAVE, p.add(0, 0.05, 0), 0.5f, 5.5f, 10f);
        ModPackets.playAnim(player, "ascension", true);
        s.flag(HeirState.EV_ASCENSION);
    }

    // ------------------------------------------------------------------ targets
    public static boolean isEnemy(ServerPlayerEntity player, Entity e) {
        if (e == player || !e.isAlive() || e.isSpectator() || !(e instanceof LivingEntity)) return false;
        if (e instanceof TameableEntity t && player.getUuid().equals(t.getOwnerUuid())) return false;
        if (e instanceof PlayerEntity other) return player.shouldDamagePlayer(other) && !other.isCreative();
        return !(e instanceof net.minecraft.entity.decoration.ArmorStandEntity);
    }

    // ------------------------------------------------------------------ extended thrust
    public static void tryThrust(ServerPlayerEntity player) {
        if (!holdsSpear(player) || player.isSpectator()) return;
        HeirState s = state(player);
        if (s.thrustCd > 0 || s.slamming()) return;
        s.thrustCd = HeirState.THRUST_COOLDOWN;
        ServerWorld w = player.getServerWorld();
        ItemStack stack = player.getMainHandStack();

        Vec3d eye = player.getEyePos();
        Vec3d look = player.getRotationVec(1f);
        Vec3d end = eye.add(look.multiply(THRUST_RANGE));
        BlockHitResult wall = w.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, player));
        if (wall.getType() == HitResult.Type.BLOCK) end = wall.getPos();

        final Vec3d from = eye, to = end;
        List<LivingEntity> hits = new ArrayList<>();
        for (Entity e : w.getOtherEntities(player, new Box(from, to).expand(1.0), e -> isEnemy(player, e))) {
            Box b = e.getBoundingBox().expand(0.35);
            if (b.contains(from) || b.raycast(from, to).isPresent()) hits.add((LivingEntity) e);
        }
        hits.sort(Comparator.comparingDouble(e -> e.squaredDistanceTo(from)));

        float base = (float) player.getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE);
        float stageMul = s.stage == 3 ? 1.25f : s.stage == 2 ? 1.1f : 1f;
        boolean crit = player.fallDistance > 0 && !player.isOnGround() && !player.isClimbing() && !player.isTouchingWater();
        int fire = EnchantmentHelper.getFireAspect(player);
        int kb = EnchantmentHelper.getKnockback(player);
        float pierce = 1f;
        boolean guardBroken = false;
        for (LivingEntity target : hits) {
            float dmg = (base + EnchantmentHelper.getAttackDamage(stack, target.getGroup())) * stageMul * pierce;
            if (crit) dmg *= 1.5f;
            if (target instanceof PlayerEntity tp && tp.isBlocking()) {
                // guard break: the shield is torn down before the spear lands
                tp.disableShield(true);
                tp.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 3));
                tp.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 30, 1));
                w.playSound(null, tp.getBlockPos(), ModSounds.GUARD_BREAK, SoundCategory.PLAYERS, 1.4f, 1.0f);
                w.playSound(null, tp.getBlockPos(), SoundEvents.ITEM_SHIELD_BREAK, SoundCategory.PLAYERS, 1.0f, 0.8f);
                w.spawnParticles(ParticleTypes.CRIT, tp.getX(), tp.getBodyY(0.6), tp.getZ(), 25, 0.3, 0.4, 0.3, 0.4);
                guardBroken = true;
            }
            if (fire > 0) target.setOnFireFor(fire * 4);
            boolean damaged = target.damage(player.getDamageSources().playerAttack(player), dmg);
            if (damaged) {
                // stagger
                target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 12, 3, true, false));
                double k = 0.45 + kb * 0.4;
                target.takeKnockback(k, -look.x, -look.z);
                player.onAttacking(target);
                w.spawnParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getBodyY(0.55), target.getZ(), 1, 0, 0, 0, 0);
                w.spawnParticles(AresFx.BLOOD_FADE, target.getX(), target.getBodyY(0.6), target.getZ(), 12, 0.2, 0.3, 0.2, 0.08);
                if (crit) w.spawnParticles(ParticleTypes.CRIT, target.getX(), target.getBodyY(0.6), target.getZ(), 12, 0.3, 0.3, 0.3, 0.3);
            }
            pierce *= 0.85f;
        }
        player.resetLastAttackedTicks();
        player.addExhaustion(0.1f);

        // crimson slash trail along the line (server particles for everyone, vfx beam for the others)
        Vec3d handStart = eye.add(0, -0.25, 0).add(look.multiply(0.6));
        AresFx.line(w, AresFx.CRIMSON_SMALL, handStart, to, 0.35);
        ModPackets.vfx(w, ModPackets.FX_THRUST_TRAIL, handStart, (float) to.x, (float) to.y, (float) to.z, player);
        w.playSound(player, player.getBlockPos(), ModSounds.SPEAR_THRUST, SoundCategory.PLAYERS, 1.0f, 0.95f + w.random.nextFloat() * 0.1f);
        ModPackets.playAnim(player, "spear_thrust", false);
        if (!hits.isEmpty()) {
            s.addRage(9f);
            if (hits.size() >= 2) s.addRage(3f * (hits.size() - 1));
        }
        if (guardBroken) s.flag(HeirState.EV_GUARD_BREAK);
        s.dirty = true;
    }

    // ------------------------------------------------------------------ kills, execution, combo
    private static void onKill(ServerPlayerEntity player, LivingEntity victim) {
        HeirState s = state(player);
        s.combo++;
        s.comboTimer = 120;
        boolean execution = s.rage >= 50f || s.stage == 3;
        if (execution) {
            ServerWorld w = player.getServerWorld();
            Vec3d p = victim.getPos().add(0, victim.getHeight() * 0.5, 0);
            w.spawnParticles(AresFx.BLOOD_FADE, p.x, p.y, p.z, 60, 0.4, 0.5, 0.4, 0.25);
            w.spawnParticles(AresFx.CRIMSON_BIG, p.x, p.y, p.z, 30, 0.2, 0.2, 0.2, 0.4);
            w.spawnParticles(ParticleTypes.EXPLOSION, p.x, p.y, p.z, 2, 0.2, 0.2, 0.2, 0);
            w.spawnParticles(ParticleTypes.LAVA, p.x, p.y, p.z, 8, 0.3, 0.3, 0.3, 0.1);
            w.playSound(null, victim.getBlockPos(), ModSounds.EXECUTION_BURST, SoundCategory.PLAYERS, 1.6f, 1.0f);
            ModPackets.vfx(w, ModPackets.FX_EXECUTION, p, 0, 0, 0);
            // the burst wounds whatever stands next to the victim
            for (Entity e : w.getOtherEntities(victim, victim.getBoundingBox().expand(3.5), e -> isEnemy(player, e))) {
                if (e instanceof LivingEntity le) {
                    le.damage(player.getDamageSources().playerAttack(player), 4f + s.combo * 0.5f);
                    Vec3d d = e.getPos().subtract(victim.getPos()).normalize();
                    e.addVelocity(d.x * 0.6, 0.3, d.z * 0.6);
                    e.velocityModified = true;
                }
            }
            if (s.combo % 3 == 0) ModPackets.playAnim(player, "execution", true);
            s.addRage(22f);
            s.flag(HeirState.EV_EXECUTION);
        } else {
            s.addRage(12f);
        }
        s.grace = Math.max(s.grace, s.graceTicks());
        s.dirty = true;
    }

    // ------------------------------------------------------------------ war's roar
    public static void tryRoar(ServerPlayerEntity player) {
        if (!holdsSpear(player) || player.isSpectator()) return;
        HeirState s = state(player);
        if (s.roarCd > 0 || s.slamming()) return;
        s.roarCd = HeirState.ROAR_COOLDOWN;
        ServerWorld w = player.getServerWorld();
        Vec3d p = player.getPos();

        List<MobEntity> mobs = w.getEntitiesByClass(MobEntity.class, player.getBoundingBox().expand(ROAR_RADIUS),
                m -> m instanceof Monster && m.isAlive() && m.squaredDistanceTo(player) <= ROAR_RADIUS * ROAR_RADIUS);
        for (MobEntity m : mobs) {
            m.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 70, 1));
            m.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 160, 0));
            m.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 120, 0));
            w.spawnParticles(ParticleTypes.ANGRY_VILLAGER, m.getX(), m.getEyeY() + 0.4, m.getZ(), 1, 0, 0, 0, 0);
        }
        // turn them against each other: each one hunts its nearest neighbour
        for (MobEntity m : mobs) {
            if (isBoss(m)) continue;
            MobEntity best = null;
            double bd = Double.MAX_VALUE;
            for (MobEntity o : mobs) {
                if (o == m) continue;
                double dd = o.squaredDistanceTo(m);
                if (dd < bd) { bd = dd; best = o; }
            }
            if (best != null) {
                m.setTarget(best);
                m.setAttacker(best);
                CONFUSED.put(m.getUuid(), new Confusion(w, best.getUuid(), player.getUuid(), 140));
            }
        }

        w.playSound(null, player.getBlockPos(), ModSounds.WARS_ROAR, SoundCategory.PLAYERS, 3.0f, 1.0f);
        w.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_RAVAGER_ROAR, SoundCategory.PLAYERS, 1.2f, 0.7f);
        ModPackets.vfx(w, ModPackets.FX_ROAR_RING, p.add(0, 0.05, 0), (float) ROAR_RADIUS, 0, 0);
        ModPackets.vfx(w, ModPackets.FX_SHOCKWAVE, p.add(0, 1.2, 0), 0.5f, (float) ROAR_RADIUS, 12f);
        w.spawnParticles(AresFx.CRIMSON_BIG, p.x, p.y + 1.6, p.z, 40, 0.3, 0.3, 0.3, 0.3);
        ModPackets.playAnim(player, "wars_roar", true);
        if (!mobs.isEmpty()) s.addRage(10f + Math.min(10, mobs.size()) * 1.5f);
        s.flag(HeirState.EV_ROAR);
    }

    private static boolean isBoss(LivingEntity e) {
        return e instanceof WitherEntity || e instanceof EnderDragonEntity || e instanceof WardenEntity;
    }

    private static void tickConfusion() {
        Iterator<Map.Entry<UUID, Confusion>> it = CONFUSED.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Confusion> en = it.next();
            Confusion c = en.getValue();
            Entity self = c.world.getEntity(en.getKey());
            Entity tgt = c.world.getEntity(c.target);
            if (--c.ticks <= 0 || !(self instanceof MobEntity mob) || !mob.isAlive()
                    || !(tgt instanceof LivingEntity target) || !target.isAlive()) {
                if (self instanceof MobEntity mob && mob.isAlive() && tgt instanceof LivingEntity && mob.getTarget() == tgt) {
                    mob.setTarget(null);
                }
                it.remove();
                continue;
            }
            if (mob.getTarget() != target) mob.setTarget(target);
            // red spark link between the pair
            if (c.ticks % 3 == 0) {
                Vec3d a = mob.getPos().add(0, mob.getHeight() * 0.7, 0);
                Vec3d b = target.getPos().add(0, target.getHeight() * 0.7, 0);
                if (a.squaredDistanceTo(b) < 20 * 20) {
                    AresFx.line(c.world, AresFx.CRIMSON_SMALL, a, b, 0.45);
                    if (c.ticks % 9 == 0) ModPackets.vfx(c.world, ModPackets.FX_SPARK_LINK, a, (float) b.x, (float) b.y, (float) b.z);
                    c.world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, b.x, b.y, b.z, 1, 0.1, 0.1, 0.1, 0.05);
                }
            }
        }
    }

    // ------------------------------------------------------------------ meteor slam
    public static void tryStartSlam(ServerPlayerEntity player, float charge) {
        if (!holdsSpear(player) || player.isSpectator()) return;
        HeirState s = state(player);
        if (s.slamCd > 0 || s.slamming()) return;
        s.slamCd = HeirState.SLAM_COOLDOWN;
        s.slamCharge = MathHelper.clamp(charge, 0.3f, 1f);
        s.slamTicks = 0;
        ServerWorld w = player.getServerWorld();
        if (player.isOnGround()) {
            Vec3d look = player.getRotationVector().multiply(1, 0, 1);
            if (look.lengthSquared() > 1e-4) look = look.normalize().multiply(0.55);
            player.setVelocity(look.x, 1.15 + 0.15 * s.slamCharge, look.z);
            player.velocityModified = true;
            s.slamPhase = HeirState.SLAM_LEAP;
            w.playSound(null, player.getBlockPos(), SoundEvents.ITEM_TRIDENT_RIPTIDE_1, SoundCategory.PLAYERS, 1.0f, 0.8f);
            w.spawnParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.1, player.getZ(), 14, 0.4, 0.05, 0.4, 0.05);
        } else {
            s.slamPhase = HeirState.SLAM_DIVE;
        }
        ModPackets.playAnim(player, "slam_air", true);
        player.fallDistance = 0;
        s.dirty = true;
    }

    private static void tickSlam(ServerPlayerEntity player, HeirState s) {
        ServerWorld w = player.getServerWorld();
        s.slamTicks++;
        player.fallDistance = 0;
        if (s.slamPhase == HeirState.SLAM_LEAP) {
            if (s.slamTicks >= 8 || (s.slamTicks > 3 && player.getVelocity().y < 0.1)) {
                s.slamPhase = HeirState.SLAM_DIVE;
                w.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_PHANTOM_SWOOP, SoundCategory.PLAYERS, 1.2f, 0.6f);
            }
            return;
        }
        // dive: the heir is driven down like a meteor
        Vec3d v = player.getVelocity();
        player.setVelocity(v.x * 0.9, -2.3, v.z * 0.9);
        player.velocityModified = true;
        w.spawnParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 0.5, player.getZ(), 4, 0.2, 0.4, 0.2, 0.01);
        w.spawnParticles(AresFx.EMBER_FADE, player.getX(), player.getY() + 1.0, player.getZ(), 4, 0.25, 0.6, 0.25, 0.0);
        boolean landed = player.isOnGround() || groundBelow(player, 0.6);
        if (landed || s.slamTicks > 60 || player.isTouchingWater()) {
            impact(player, s);
        }
    }

    private static boolean groundBelow(ServerPlayerEntity player, double dist) {
        Vec3d a = player.getPos();
        BlockHitResult r = player.getWorld().raycast(new RaycastContext(a, a.add(0, -dist, 0),
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.ANY, player));
        return r.getType() == HitResult.Type.BLOCK;
    }

    private static void impact(ServerPlayerEntity player, HeirState s) {
        s.slamPhase = HeirState.SLAM_NONE;
        s.noFallTicks = 20;
        player.fallDistance = 0;
        player.setVelocity(0, 0, 0);
        player.velocityModified = true;
        ServerWorld w = player.getServerWorld();
        Vec3d c = player.getPos();
        float radius = 4.0f + 1.2f * s.slamCharge;
        float stageMul = s.stage == 3 ? 1.3f : s.stage == 2 ? 1.15f : 1f;

        // 1st shockwave: the crater
        int hit = 0;
        for (Entity e : w.getOtherEntities(player, new Box(c, c).expand(radius, 2.5, radius), e -> isEnemy(player, e))) {
            double dist = e.getPos().subtract(c).horizontalLength();
            if (dist > radius) continue;
            LivingEntity le = (LivingEntity) e;
            float dmg = (12f + 4f * s.slamCharge) * stageMul * (float) (1.0 - 0.4 * dist / radius);
            le.damage(player.getDamageSources().playerAttack(player), dmg);
            Vec3d d = e.getPos().subtract(c).multiply(1, 0, 1);
            d = d.lengthSquared() < 1e-4 ? new Vec3d(0, 0, 0) : d.normalize();
            e.setVelocity(e.getVelocity().add(d.x * 0.8, 0.6, d.z * 0.8));
            e.velocityModified = true;
            hit++;
        }
        BlockPos below = player.getBlockPos().down();
        BlockState ground = w.getBlockState(below);
        if (ground.isAir()) ground = net.minecraft.block.Blocks.STONE.getDefaultState();
        w.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 0.2, c.z, 1, 0, 0, 0, 0);
        w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, ground), c.x, c.y + 0.2, c.z, 120, radius * 0.4, 0.2, radius * 0.4, 0.3);
        w.spawnParticles(ParticleTypes.LAVA, c.x, c.y + 0.3, c.z, 20, 1.0, 0.2, 1.0, 0.3);
        w.spawnParticles(AresFx.CRIMSON_BIG, c.x, c.y + 0.4, c.z, 60, radius * 0.3, 0.3, radius * 0.3, 0.2);
        AresFx.ring(w, ParticleTypes.FLAME, c.add(0, 0.15, 0), 0.6, 36, 0.05);
        w.playSound(null, player.getBlockPos(), ModSounds.METEOR_SLAM, SoundCategory.PLAYERS, 3.0f, 1.0f);
        ModPackets.vfx(w, ModPackets.FX_SHOCKWAVE, c.add(0, 0.06, 0), 0.4f, radius, 9f);
        ModPackets.playAnim(player, "slam_impact", true);
        s.flag(HeirState.EV_SLAM_IMPACT);
        if (hit > 0) s.addRage(Math.min(18f, 6f * hit));

        // 2nd shockwave, 3 ticks later: the outer ring launches everything airborne
        final float r1 = radius, r2 = radius + 4.0f;
        final ServerWorld world = w;
        schedule(player.getServer(), 3, () -> {
            if (player.isRemoved()) return;
            int hit2 = 0;
            for (Entity e : world.getOtherEntities(player, new Box(c, c).expand(r2, 3.0, r2), e -> isEnemy(player, e))) {
                double dist = e.getPos().subtract(c).horizontalLength();
                if (dist > r2) continue;
                LivingEntity le = (LivingEntity) e;
                if (dist >= r1 * 0.85) le.damage(player.getDamageSources().playerAttack(player), 7f * stageMul);
                Vec3d d = e.getPos().subtract(c).multiply(1, 0, 1);
                d = d.lengthSquared() < 1e-4 ? new Vec3d(0, 0, 0) : d.normalize();
                e.setVelocity(e.getVelocity().multiply(0.3, 0, 0.3).add(d.x * 0.5, 0.95, d.z * 0.5));
                e.velocityModified = true;
                hit2++;
            }
            AresFx.ring(world, ParticleTypes.CLOUD, c.add(0, 0.2, 0), r1, 48, 0.08);
            AresFx.ring(world, AresFx.CRIMSON, c.add(0, 0.3, 0), r1 + 1.0, 48, 0.12);
            world.playSound(null, BlockPos.ofFloored(c), SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.PLAYERS, 1.6f, 0.55f);
            ModPackets.vfx(world, ModPackets.FX_SHOCKWAVE, c.add(0, 0.08, 0), r1, r2, 8f);
            if (hit2 > 0) state(player).addRage(Math.min(10f, 3f * hit2));
        });
        s.dirty = true;
    }
}
