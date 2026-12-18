package com.ares_spear.client.anim;

import com.ares_spear.AresSpearMod;
import com.ares_spear.ModItems;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonConfiguration;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.EntityPose;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Two playerAnimator layers per player:
 *  - BASE (priority 1000): the stance while the spear is in hand - standing guard (spear_idle),
 *    the same upper body while walking (spear_walk, legs left to vanilla), and the reverse-grip
 *    overhead pose while charging the slam (slam_charge).
 *  - ACTION (priority 1100): one-shot moves (thrust, roar, slam, execution, ascension, ritual).
 * Moves that read well from the eyes are also shown in first person (third-person model arms).
 */
public final class AresAnimator {
    public static final Identifier BASE = AresSpearMod.id("base");
    public static final Identifier ACTION = AresSpearMod.id("action");

    /** moves that are also drawn in first person */
    private static final Set<String> FIRST_PERSON = Set.of("spear_thrust", "slam_air", "slam_impact", "ritual_claim");
    /** looping actions that must not outlive their move */
    private static final Map<String, Integer> MAX_TICKS = Map.of("slam_air", 70, "ritual_invoke", 64);

    private static final Map<UUID, String> currentBase = new HashMap<>();
    private static final Map<UUID, Action> currentAction = new HashMap<>();

    private record Action(String name, long startTick) {}

    private AresAnimator() {}

    public static void init() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(BASE, 1000, player -> new ModifierLayer<>());
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1100, player -> new ModifierLayer<>());
    }

    @SuppressWarnings("unchecked")
    private static ModifierLayer<IAnimation> layer(AbstractClientPlayerEntity player, Identifier id) {
        try {
            return (ModifierLayer<IAnimation>) PlayerAnimationAccess.getPlayerAssociatedData(player).get(id);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static KeyframeAnimationPlayer player(String name) {
        KeyframeAnimation anim = PlayerAnimationRegistry.getAnimation(AresSpearMod.id(name));
        if (anim == null) {
            AresSpearMod.LOGGER.warn("[Ares] missing player animation {}", name);
            return null;
        }
        KeyframeAnimationPlayer p = new KeyframeAnimationPlayer(anim);
        if (FIRST_PERSON.contains(name)) {
            p.setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL);
            p.setFirstPersonConfiguration(new FirstPersonConfiguration(true, true, true, false));
        }
        return p;
    }

    /** Plays a one-shot move on {@code player}. */
    public static void play(AbstractClientPlayerEntity player, String name) {
        ModifierLayer<IAnimation> l = layer(player, ACTION);
        if (l == null) return;
        KeyframeAnimationPlayer p = player(name);
        if (p == null) return;
        int fade = name.equals("spear_thrust") ? 1 : name.equals("slam_impact") ? 1 : 3;
        l.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(fade, Ease.INOUTSINE), p, true);
        long now = player.getWorld().getTime();
        currentAction.put(player.getUuid(), new Action(name, now));
    }

    public static void stopAction(AbstractClientPlayerEntity player) {
        ModifierLayer<IAnimation> l = layer(player, ACTION);
        if (l != null && l.getAnimation() != null) {
            l.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(5, Ease.INOUTSINE), null);
        }
        currentAction.remove(player.getUuid());
    }

    public static void tick(MinecraftClient mc) {
        if (mc.world == null) {
            currentBase.clear();
            currentAction.clear();
            return;
        }
        long now = mc.world.getTime();
        for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
            updateBase(p);
            Action act = currentAction.get(p.getUuid());
            if (act != null) {
                Integer max = MAX_TICKS.get(act.name);
                boolean holding = p.getMainHandStack().isOf(ModItems.SPEAR_OF_ARES);
                if ((max != null && now - act.startTick > max)
                        || (act.name.startsWith("slam") && !holding)
                        || (act.name.equals("ritual_invoke") && now - act.startTick > 58)) {
                    stopAction(p);
                }
            }
        }
        if (now % 200 == 0) {
            currentBase.keySet().removeIf(u -> mc.world.getPlayerByUuid(u) == null);
            currentAction.keySet().removeIf(u -> mc.world.getPlayerByUuid(u) == null);
        }
    }

    private static void updateBase(AbstractClientPlayerEntity p) {
        String want = null;
        boolean holding = p.getMainHandStack().isOf(ModItems.SPEAR_OF_ARES);
        if (holding && !p.isSpectator() && !p.isSleeping() && !p.hasVehicle() && !p.isFallFlying()
                && !p.isSwimming() && !p.isInSneakingPose() && p.getPose() == EntityPose.STANDING && !p.handSwinging) {
            if (p.isUsingItem()) {
                want = p.getActiveItem().isOf(ModItems.SPEAR_OF_ARES) ? "slam_charge" : null;
            } else {
                double dx = p.getX() - p.prevX, dz = p.getZ() - p.prevZ;
                want = (dx * dx + dz * dz) > 0.0009 ? "spear_walk" : "spear_idle";
            }
        }
        String have = currentBase.get(p.getUuid());
        if (java.util.Objects.equals(want, have)) return;
        ModifierLayer<IAnimation> l = layer(p, BASE);
        if (l == null) return;
        if (want == null) {
            l.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(p.handSwinging ? 2 : 6, Ease.INOUTSINE), null);
            currentBase.remove(p.getUuid());
            return;
        }
        KeyframeAnimationPlayer anim = player(want);
        if (anim == null) return;
        int fade = (have == null) ? 7 : want.equals("slam_charge") ? 4 : 8;
        l.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(fade, Ease.INOUTSINE), anim, true);
        currentBase.put(p.getUuid(), want);
    }
}
