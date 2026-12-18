package com.ares_spear.client.render;

import com.ares_spear.AresSpearMod;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

/**
 * A smooth quad mesh written by tools/gen_mesh.py (binary, big endian):
 * int magic 'ARSM', int version, int parts; per part: utf name, byte layer, int quads,
 * quads * 4 * (x y z u v nx ny nz) floats. Coordinates are model pixels (1/16 block).
 */
public final class AresMesh {
    public final float[] data;
    public final int quads;

    private AresMesh(float[] data, int quads) {
        this.data = data;
        this.quads = quads;
    }

    public static AresMesh empty() {
        return new AresMesh(new float[0], 0);
    }

    public static AresMesh load(ResourceManager manager, Identifier id) {
        Optional<Resource> res = manager.getResource(id);
        if (res.isEmpty()) {
            AresSpearMod.LOGGER.error("[Ares] missing mesh {}", id);
            return empty();
        }
        try (InputStream in = res.get().getInputStream();
             DataInputStream din = new DataInputStream(new BufferedInputStream(in))) {
            int magic = din.readInt();
            if (magic != 0x4152534D) throw new IOException("bad magic");
            din.readInt(); // version
            int parts = din.readInt();
            float[] all = new float[0];
            int total = 0;
            for (int p = 0; p < parts; p++) {
                din.readUTF();
                din.readByte();
                int q = din.readInt();
                float[] next = new float[(total + q) * 32];
                System.arraycopy(all, 0, next, 0, all.length);
                for (int i = 0; i < q * 32; i++) next[total * 32 + i] = din.readFloat();
                all = next;
                total += q;
            }
            return new AresMesh(all, total);
        } catch (IOException e) {
            AresSpearMod.LOGGER.error("[Ares] could not read mesh {}", id, e);
            return empty();
        }
    }

    /** Emits every quad. The current matrix must already map pixels (scale 1/16 applied). */
    public void render(MatrixStack matrices, VertexConsumer vc, int light, int overlay, float r, float g, float b, float a) {
        MatrixStack.Entry entry = matrices.peek();
        Matrix4f pos = entry.getPositionMatrix();
        Matrix3f nrm = entry.getNormalMatrix();
        float[] d = data;
        int n = quads * 4;
        for (int v = 0; v < n; v++) {
            int o = v * 8;
            vc.vertex(pos, d[o], d[o + 1], d[o + 2])
                    .color(r, g, b, a)
                    .texture(d[o + 3], d[o + 4])
                    .overlay(overlay)
                    .light(light)
                    .normal(nrm, d[o + 5], d[o + 6], d[o + 7])
                    .next();
        }
    }
}
