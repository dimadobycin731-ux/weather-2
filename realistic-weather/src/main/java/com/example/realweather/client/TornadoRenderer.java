package com.example.realweather.client;

import com.example.realweather.EfScale;
import com.example.realweather.VortexMath;
import com.example.realweather.WeatherMod;
import com.example.realweather.entity.StormCellEntity;
import com.example.realweather.entity.TornadoEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Procedural tornado: a streaky condensation funnel that descends from the wall cloud, narrows and kinks while roping out,
 * a dark dust/debris column at its base, a rolling debris hump on the ground, a wall-cloud collar up to the cloud base and -
 * for multi-vortex tornadoes - thin suction vortices orbiting the parent (positions come from the shared VortexMath).
 */
public class TornadoRenderer extends EntityRenderer<TornadoEntity> {
    private static final ResourceLocation FUNNEL = new ResourceLocation(WeatherMod.MODID, "textures/effect/funnel.png");
    private static final ResourceLocation CLOUD = new ResourceLocation(WeatherMod.MODID, "textures/effect/cloud.png");
    private static final float CLOUD_BASE = StormCellEntity.CLOUD_BASE;

    public TornadoRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public boolean shouldRender(TornadoEntity t, Frustum frustum, double camX, double camY, double camZ) {
        return true;   // huge object: never cull by the (tiny) entity box
    }

    @Override
    public ResourceLocation getTextureLocation(TornadoEntity t) {
        return FUNNEL;
    }

    private record Funnel(float cx, float cz, float yBot, float yTop, float h, float rBot, float rTop, float alpha,
                          float prog, float dustScale, float leanBack, float rope, float wobble, float seedOff) {}

    @Override
    public void render(TornadoEntity t, float entityYaw, float partial, PoseStack pose, MultiBufferSource buffers, int packedLight) {
        float age = t.getAge() + partial;
        int life = t.getLife();
        EfScale ef = t.efScale();
        float prog = TornadoEntity.funnelProgress(age);
        float inten = TornadoEntity.intensity(age, life);
        float rope = TornadoEntity.ropeFactor(age, life);
        float alphaAll = VortexMath.smooth(0F, 60F, age) * (1F - VortexMath.smooth(life - 80F, life, age));
        if (alphaAll <= 0.01F) {
            return;
        }
        int q = WeatherClientConfig.QUALITY.get();
        int seg = q <= 1 ? 18 : (q == 2 ? 26 : 36);
        int rings = q <= 1 ? 12 : (q == 2 ? 18 : 26);
        float rc = ef.coreRadius;
        float height = ef.height;
        float seed = (t.getSeed() & 0xFFFF) / 65536F * Mth.TWO_PI;
        float heading = t.getHeadingRad();
        float hx = Mth.cos(heading);
        float hz = -Mth.sin(heading);
        int light = LightTexture.pack(2, 11);
        Revolve rev = new Revolve(pose.last(), light, seg, height, age);

        // ---- wall cloud, ceiling and the debris hump (cloud texture)
        Revolve.Prof ceiling = new Revolve.Prof(10);
        for (int i = 0; i < 10; i++) {
            float u = i / 9F;
            ceiling.add(u * rc * 7F, CLOUD_BASE + 2F - 5F * (1F - u), 0F, 0F, 0.16F, 0.17F, 0.20F,
                    0.85F * (1F - VortexMath.smooth(0.55F, 1F, u)) * alphaAll);
        }
        Revolve.Prof collar = new Revolve.Prof(8);
        float rTop = rc * 2.2F;
        for (int i = 0; i < 8; i++) {
            float u = i / 7F;
            float y = height * 0.97F + (CLOUD_BASE + 3F - height * 0.97F) * u;
            collar.add(rTop * (1F + 0.9F * u * u), y, 0F, 0F, 0.20F, 0.21F, 0.24F, 0.8F * alphaAll * (0.3F + 0.7F * VortexMath.smooth(0F, 0.4F, u)));
        }
        Revolve.Prof hump = new Revolve.Prof(10);
        float humpH = Math.min(0.25F * height, 3F * rc);
        float outer = rc * 2.4F;
        for (int i = 0; i < 10; i++) {
            float u = i / 9F;
            hump.add(rc * 0.2F + (outer - rc * 0.2F) * u, 0.5F + humpH * Mth.sin(Mth.PI * u * 0.85F) * (1F - 0.4F * u), 0F, 0F,
                    0.34F, 0.28F, 0.21F, 0.5F * inten * alphaAll * (1F - 0.55F * u));
        }
        rev.draw(buffers.getBuffer(RenderType.entityTranslucent(CLOUD)), ceiling, 0.05F, 5F, 1F, 0F, 0F, -age * 0.0010F, 0F, seed);
        rev.draw(buffers.getBuffer(RenderType.entityTranslucent(CLOUD)), collar, 0.10F, 4F, 2F, 0F, -age * 0.002F, -age * 0.0025F, 0F, seed + 1.1F);
        rev.draw(buffers.getBuffer(RenderType.entityTranslucent(CLOUD)), hump, 0.30F, 5F, 1F, 0F, 0F, -age * 0.012F, 0F, seed + 2.2F);

        // ---- the funnels (funnel texture): suction vortices first, then the parent
        var vc = buffers.getBuffer(RenderType.entityTranslucent(FUNNEL));
        int subs = t.getSubs();
        for (int i = 0; i < subs; i++) {
            float s = VortexMath.subStrength(t.getSeed(), i, age, TornadoEntity.FUNNEL_TICKS);
            if (s < 0.05F) {
                continue;
            }
            float hs = height * (0.55F + 0.25F * s);
            float sr = (float) VortexMath.subRadius(t.getSeed(), i, rc);
            Funnel f = new Funnel((float) VortexMath.subOffX(t.getSeed(), i, age, rc), (float) VortexMath.subOffZ(t.getSeed(), i, age, rc),
                    0F, hs, hs, sr * 0.9F, sr * 1.7F, 0.8F * s * alphaAll, 1F, 0.5F, 0.05F * hs, 0F, sr * 0.3F, seed + i * 1.7F);
            rev.draw(vc, funnel(f, Math.max(8, rings - 6), age, hx, hz), 0.12F, 2F, 3F, 0F, -age * 0.014F, -age * 0.30F, 0.010F, seed + 5F + i);
        }
        float yBot = height * (1F - prog);
        if (height - yBot > 1F) {
            float rBot = rc * (0.45F + 0.07F * ef.ordinal());
            Funnel f = new Funnel(0F, 0F, yBot, height, height, rBot, rTop, 0.85F * alphaAll, prog, 0.30F,
                    0.18F * height + rope * 0.35F * height, rope, rc * 0.25F, seed);
            rev.draw(vc, funnel(f, rings, age, hx, hz), 0.10F, 3F, 3F, 0F, -age * 0.010F, -age * 0.22F, 0.012F, seed + 9F);
        }
    }

    private static Revolve.Prof funnel(Funnel f, int rings, float age, float hx, float hz) {
        Revolve.Prof p = new Revolve.Prof(rings);
        for (int i = 0; i < rings; i++) {
            float t01 = i / (float) (rings - 1);
            float y = f.yBot + (f.yTop - f.yBot) * t01;
            float yn = Mth.clamp(y / f.h, 0F, 1F);
            float r = f.rBot + (f.rTop - f.rBot) * (float) Math.pow(yn, 1.7D);
            float taper = f.prog >= 0.92F ? 1F : 0.12F + 0.88F * VortexMath.smooth(0F, 0.25F, t01);
            r *= taper * (1F - 0.65F * f.rope);
            float lean = -f.leanBack * (float) Math.pow(yn, 1.6D);
            float wob = Mth.sin(yn * 6F + age * 0.03F + f.seedOff) * f.wobble * (0.5F + f.rope);
            float ox = f.cx + hx * lean - hz * wob;
            float oz = f.cz + hz * lean + hx * wob;
            float dust = (float) Math.exp(-y / (f.dustScale * f.h));
            float cr = Mth.lerp(dust, 0.76F, 0.30F);
            float cg = Mth.lerp(dust, 0.78F, 0.25F);
            float cb = Mth.lerp(dust, 0.80F, 0.19F);
            p.add(r, y, ox, oz, cr, cg, cb, f.alpha * (0.35F + 0.65F * VortexMath.smooth(0F, 0.15F, t01)));
        }
        return p;
    }
}
