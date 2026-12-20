package com.example.realweather.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Draws a profile (ring radius / height / centre offset / colour) revolved around the Y axis, with turbulence and twist. */
public final class Revolve {
    /** One revolved profile. */
    public static final class Prof {
        final float[] rho, y, ox, oz, r, g, b, a;
        int n;

        public Prof(int cap) {
            rho = new float[cap]; y = new float[cap]; ox = new float[cap]; oz = new float[cap];
            r = new float[cap]; g = new float[cap]; b = new float[cap]; a = new float[cap];
        }

        public void add(float rho_, float y_, float ox_, float oz_, float r_, float g_, float b_, float a_) {
            rho[n] = Math.max(0F, rho_);
            y[n] = y_;
            ox[n] = ox_;
            oz[n] = oz_;
            r[n] = Mth.clamp(r_, 0F, 1F);
            g[n] = Mth.clamp(g_, 0F, 1F);
            b[n] = Mth.clamp(b_, 0F, 1F);
            a[n] = Mth.clamp(a_, 0F, 1F);
            n++;
        }
    }

    private final Matrix4f mat;
    private final Matrix3f nrm;
    private final int light;
    private final int seg;
    private final float ref;
    private final float time;

    /** @param ref reference size used to normalise the height in the turbulence function; @param time animation time in ticks */
    public Revolve(PoseStack.Pose pose, int light, int seg, float ref, float time) {
        this.mat = pose.pose();
        this.nrm = pose.normal();
        this.light = light;
        this.seg = seg;
        this.ref = Math.max(1F, ref);
        this.time = time;
    }

    private float turb(float x, float yn, float z, float s) {
        float t = time * 0.02F;
        return Mth.sin(x * 3.1F + yn * 1.7F + t + s) * 0.5F
                + Mth.sin(z * 4.3F - yn * 2.3F - t * 1.4F + s * 1.7F) * 0.3F
                + Mth.sin((x + z) * 6.1F + yn * 3.1F + t * 2.1F + s * 2.3F) * 0.2F;
    }

    /**
     * @param rot   rotation of the whole mesh around its axis (radians; negative = counter-clockwise seen from above)
     * @param twist extra rotation per block of height (upper parts lag behind -> spiral look)
     */
    public void draw(VertexConsumer vc, Prof p, float amp, float uTiles, float vTiles, float uScroll, float vScroll,
                     float rot, float twist, float turbSeed) {
        int n = p.n;
        if (n < 2) {
            return;
        }
        int cols = seg + 1;
        float[] vx = new float[n * cols];
        float[] vy = new float[n * cols];
        float[] vz = new float[n * cols];
        for (int i = 0; i < n; i++) {
            float yn = p.y[i] / ref * 9F;
            for (int j = 0; j < cols; j++) {
                float a = (j % seg) * Mth.TWO_PI / seg + rot + twist * p.y[i];
                float ca = Mth.cos(a);
                float sa = Mth.sin(a);
                float rr = p.rho[i] * (1F + amp * turb(ca, yn, sa, turbSeed));
                int idx = i * cols + j;
                vx[idx] = p.ox[i] + ca * rr;
                vy[idx] = p.y[i];
                vz[idx] = p.oz[i] + sa * rr;
            }
        }
        for (int i = 0; i < n - 1; i++) {
            float v0 = i / (float) (n - 1) * vTiles + vScroll;
            float v1 = (i + 1) / (float) (n - 1) * vTiles + vScroll;
            for (int j = 0; j < seg; j++) {
                float u0 = j / (float) seg * uTiles + uScroll;
                float u1 = (j + 1) / (float) seg * uTiles + uScroll;
                float am = (j + 0.5F) * Mth.TWO_PI / seg + rot;
                float nx = Mth.cos(am);
                float nz = Mth.sin(am);
                int a0 = i * cols + j;
                int a1 = a0 + 1;
                int b0 = (i + 1) * cols + j;
                int b1 = b0 + 1;
                vert(vc, vx[a0], vy[a0], vz[a0], p, i, u0, v0, nx, nz);
                vert(vc, vx[b0], vy[b0], vz[b0], p, i + 1, u0, v1, nx, nz);
                vert(vc, vx[b1], vy[b1], vz[b1], p, i + 1, u1, v1, nx, nz);
                vert(vc, vx[a1], vy[a1], vz[a1], p, i, u1, v0, nx, nz);
            }
        }
    }

    private void vert(VertexConsumer vc, float x, float y, float z, Prof p, int ring, float u, float v, float nx, float nz) {
        vc.vertex(mat, x, y, z)
                .color(p.r[ring], p.g[ring], p.b[ring], p.a[ring])
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(nrm, nx, 0.3F, nz)
                .endVertex();
    }
}
