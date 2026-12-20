package com.example.realweather.client;

import com.example.realweather.VortexMath;
import com.example.realweather.WeatherMod;
import com.example.realweather.entity.StormCellEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The supercell: a huge dark, slowly rotating cloud deck with a lowered, ragged underside (mammatus-like patches). */
public class StormCellRenderer extends EntityRenderer<StormCellEntity> {
    private static final ResourceLocation CLOUD = new ResourceLocation(WeatherMod.MODID, "textures/effect/cloud.png");

    public StormCellRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public boolean shouldRender(StormCellEntity cell, Frustum frustum, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public ResourceLocation getTextureLocation(StormCellEntity cell) {
        return CLOUD;
    }

    @Override
    public void render(StormCellEntity cell, float entityYaw, float partial, PoseStack pose, MultiBufferSource buffers, int packedLight) {
        float inten = cell.getIntensity();
        if (inten < 0.03F) {
            return;
        }
        float age = cell.getAge() + partial;
        float radius = cell.getRadius();
        float seed = (cell.getSeed() & 0xFFFF) / 65536F * Mth.TWO_PI;
        int q = WeatherClientConfig.QUALITY.get();
        int seg = q <= 1 ? 28 : (q == 2 ? 44 : 64);
        float base = StormCellEntity.CLOUD_BASE;
        int light = LightTexture.pack(0, 9);
        Revolve rev = new Revolve(pose.last(), light, seg, radius, age);

        // main deck: lowered in the middle (the mesocyclone), fading out towards a ragged edge
        int n = q <= 1 ? 9 : 14;
        Revolve.Prof deck = new Revolve.Prof(n);
        for (int i = 0; i < n; i++) {
            float u = i / (float) (n - 1);
            float y = base - 14F * (0.6F + 0.4F * inten) * (1F - u * u) + 3F * Mth.sin(u * 9F + seed);
            float shade = Mth.lerp(u, 0.10F, 0.30F);
            deck.add(radius * u, y, 0F, 0F, shade, shade + 0.01F, shade + 0.04F,
                    (0.55F + 0.4F * inten) * (1F - VortexMath.smooth(0.7F, 1F, u)));
        }
        rev.draw(buffers.getBuffer(RenderType.entityTranslucent(CLOUD)), deck, 0.06F, 7F, 2F, 0F, 0F, -age * 0.0008F, 0F, seed);

        // patchy low layer
        int m = q <= 1 ? 6 : 9;
        Revolve.Prof low = new Revolve.Prof(m);
        for (int i = 0; i < m; i++) {
            float u = i / (float) (m - 1);
            float y = base - 16F - 12F * (1F - u) + 2F * Mth.sin(u * 14F + seed * 2F);
            low.add(radius * 0.62F * u, y, 0F, 0F, 0.08F, 0.09F, 0.12F, 0.5F * inten * (1F - VortexMath.smooth(0.6F, 1F, u)));
        }
        rev.draw(buffers.getBuffer(RenderType.entityTranslucent(CLOUD)), low, 0.15F, 9F, 1F, 0F, 0F, age * 0.0012F, 0F, seed + 3F);
    }
}
