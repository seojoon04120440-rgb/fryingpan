package com.ares_spear.combat;

import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/** Server-side particle helpers (everyone nearby sees them). */
public final class AresFx {
    public static final Vector3f RED = new Vector3f(0.86f, 0.06f, 0.1f);
    public static final Vector3f DEEP_RED = new Vector3f(0.45f, 0.0f, 0.04f);
    public static final Vector3f EMBER = new Vector3f(1.0f, 0.45f, 0.12f);
    public static final Vector3f GOLD = new Vector3f(1.0f, 0.78f, 0.3f);

    public static final DustParticleEffect CRIMSON = new DustParticleEffect(RED, 1.0f);
    public static final DustParticleEffect CRIMSON_BIG = new DustParticleEffect(RED, 1.8f);
    public static final DustParticleEffect CRIMSON_SMALL = new DustParticleEffect(RED, 0.6f);
    public static final DustParticleEffect GOLD_DUST = new DustParticleEffect(GOLD, 0.9f);
    public static final DustColorTransitionParticleEffect EMBER_FADE = new DustColorTransitionParticleEffect(EMBER, DEEP_RED, 1.3f);
    public static final DustColorTransitionParticleEffect BLOOD_FADE = new DustColorTransitionParticleEffect(RED, new Vector3f(0.08f, 0.0f, 0.0f), 1.6f);

    private AresFx() {}

    public static void line(ServerWorld w, ParticleEffect p, Vec3d a, Vec3d b, double step) {
        Vec3d d = b.subtract(a);
        double len = d.length();
        if (len < 1e-3) return;
        Vec3d u = d.multiply(1.0 / len);
        for (double t = 0; t <= len; t += step) {
            Vec3d q = a.add(u.multiply(t));
            w.spawnParticles(p, q.x, q.y, q.z, 1, 0, 0, 0, 0);
        }
    }

    public static void ring(ServerWorld w, ParticleEffect p, Vec3d c, double r, int n, double vy) {
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            w.spawnParticles(p, c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r, 0, Math.cos(a) * 0.2, vy, Math.sin(a) * 0.2, 1.0);
        }
    }
}
