package com.example.realweather.client;

import com.example.realweather.EfScale;
import com.example.realweather.VortexMath;
import com.example.realweather.entity.TornadoEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/** Client-only extras: the roar, dust and debris particles around the base and the camera shake. */
public final class WeatherClientFX {
    private static final Map<Integer, TornadoSound> SOUNDS = new HashMap<>();
    /** id -> {x, y, z, coreRadius, intensity, lastSeenTick} */
    private static final Map<Integer, double[]> TORNADOES = new HashMap<>();

    private WeatherClientFX() {}

    public static void tickTornado(TornadoEntity t) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        long now = mc.level.getGameTime();
        float age = t.getAge();
        float inten = TornadoEntity.intensity(age, t.getLife());
        EfScale ef = t.efScale();
        TORNADOES.put(t.getId(), new double[]{t.getX(), t.getY(), t.getZ(), ef.coreRadius, inten, now});
        if (now % 60L == 0L) {
            TORNADOES.values().removeIf(a -> now - (long) a[5] > 60L);
            SOUNDS.values().removeIf(s -> s.isStopped());
        }

        double dist = mc.player.distanceTo(t);
        if (WeatherClientConfig.ROAR.get() && dist < 300D && TornadoEntity.funnelProgress(age) > 0.2F) {
            TornadoSound s = SOUNDS.get(t.getId());
            if (s == null || s.isStopped()) {
                s = new TornadoSound(t);
                SOUNDS.put(t.getId(), s);
                mc.getSoundManager().play(s);
            }
        }

        if (inten > 0.05F && dist < 220D) {
            double density = WeatherClientConfig.PARTICLES.get();
            int n = (int) Math.ceil((2 + ef.ordinal()) * inten * density);
            double rc = ef.coreRadius;
            RandomSource rnd = t.getRandom();
            dust(mc.level, rnd, t.getX(), t.getY(), t.getZ(), rc, n);
            for (int i = 0; i < t.getSubs(); i++) {
                float s = VortexMath.subStrength(t.getSeed(), i, age, TornadoEntity.FUNNEL_TICKS);
                if (s < 0.1F) {
                    continue;
                }
                double sx = t.getX() + VortexMath.subOffX(t.getSeed(), i, age, rc);
                double sz = t.getZ() + VortexMath.subOffZ(t.getSeed(), i, age, rc);
                dust(mc.level, rnd, sx, t.getY(), sz, VortexMath.subRadius(t.getSeed(), i, rc) * 1.3D, Math.max(1, (int) Math.ceil(n * 0.5D * s)));
            }
        }
    }

    private static void dust(Level level, RandomSource rnd, double cx, double cy, double cz, double rc, int n) {
        for (int i = 0; i < n; i++) {
            double a = rnd.nextDouble() * Math.PI * 2D;
            double r = rc * (0.25D + rnd.nextDouble() * 1.3D);
            double x = cx + Math.cos(a) * r;
            double z = cz - Math.sin(a) * r;
            double tx = -Math.sin(a) * 0.45D;     // counter-clockwise tangent
            double tz = -Math.cos(a) * 0.45D;
            double up = 0.22D + rnd.nextDouble() * 0.2D;
            BlockState st = level.getBlockState(BlockPos.containing(x, cy - 0.5D, z));
            ParticleOptions opt = st.isAir() ? ParticleTypes.CLOUD : new BlockParticleOption(ParticleTypes.BLOCK, st);
            level.addParticle(opt, x, cy + 0.3D, z, tx, up, tz);
            if (rnd.nextInt(4) == 0) {
                level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, cy + 1D, z, tx * 0.2D, 0.25D, tz * 0.2D);
            }
        }
    }

    /** Camera shake amplitude in degrees for this frame. */
    public static float shake() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || TORNADOES.isEmpty()) {
            return 0F;
        }
        Vec3 cam = mc.player.getEyePosition();
        float amp = 0F;
        for (double[] a : TORNADOES.values()) {
            double d = cam.distanceTo(new Vec3(a[0], a[1] + 4D, a[2]));
            double range = a[3] * 6D + 40D;
            if (d < range) {
                float k = 1F - (float) (d / range);
                amp += k * k * 1.6F * (float) a[4] * (0.5F + (float) a[3] / 26F);
            }
        }
        return Mth.clamp(amp, 0F, 4F) * WeatherClientConfig.SHAKE.get().floatValue();
    }
}
