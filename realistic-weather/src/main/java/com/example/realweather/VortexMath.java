package com.example.realweather;

/**
 * Shared (server + client) deterministic maths for the vortex field of a tornado.
 * Sub-vortices ("suction vortices") are not separate entities: their position and strength are pure functions of
 * (seed, index, age), so the server's damage and the client's rendering always agree.
 * Rotation is cyclonic = counter-clockwise seen from above with north up (x east, z south).
 */
public final class VortexMath {
    private VortexMath() {}

    public static float hash(int seed, int i, int k) {
        int h = seed * 0x9E3779B1 ^ (i + 1) * 0x85EBCA6B ^ (k + 7) * 0xC2B2AE35;
        h ^= h >>> 15;
        h *= 0x2C1B3C6D;
        h ^= h >>> 12;
        h *= 0x297A2D39;
        h ^= h >>> 15;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    public static float smooth(float a, float b, float x) {
        float t = Math.max(0F, Math.min(1F, (x - a) / (b - a)));
        return t * t * (3F - 2F * t);
    }

    public static double subAngle(int seed, int i, double age) {
        return hash(seed, i, 0) * Math.PI * 2D + (0.030D + 0.025D * hash(seed, i, 1)) * age;
    }

    public static double subOrbit(int seed, int i, double rc) {
        return rc * (0.55D + 0.30D * hash(seed, i, 2));
    }

    public static double subRadius(int seed, int i, double rc) {
        return rc * (0.26D + 0.12D * hash(seed, i, 3));
    }

    public static double subOffX(int seed, int i, double age, double rc) {
        return Math.cos(subAngle(seed, i, age)) * subOrbit(seed, i, rc);
    }

    public static double subOffZ(int seed, int i, double age, double rc) {
        return -Math.sin(subAngle(seed, i, age)) * subOrbit(seed, i, rc);
    }

    /** 0..1 life envelope of sub-vortex i: it appears after touchdown, peaks, and dies out. */
    public static float subStrength(int seed, int i, double age, double matureStart) {
        double birth = matureStart + 120D + hash(seed, i, 4) * 600D;
        double life = 500D + hash(seed, i, 5) * 700D;
        double t = (age - birth) / life;
        if (t <= 0D || t >= 1D) {
            return 0F;
        }
        return (float) Math.pow(Math.sin(Math.PI * t), 0.6D);
    }

    /**
     * Rankine-style vortex: out[0], out[1] = horizontal wind (x, z) of the rotation, out[2] = tangential speed,
     * out[3] = distance from the axis.
     */
    public static void wind(double dx, double dz, double rc, double vmax, double[] out) {
        double r = Math.max(0.5D, Math.hypot(dx, dz));
        double vt = r < rc ? vmax * (r / rc) : vmax * Math.pow(rc / r, 0.65D);
        out[0] = dz / r * vt;
        out[1] = -dx / r * vt;
        out[2] = vt;
        out[3] = r;
    }
}
