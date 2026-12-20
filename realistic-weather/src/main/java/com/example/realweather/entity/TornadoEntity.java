package com.example.realweather.entity;

import com.example.realweather.EfScale;
import com.example.realweather.VortexMath;
import com.example.realweather.WeatherConfig;
import com.example.realweather.client.WeatherClientFX;
import com.example.realweather.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A tornado. Life cycle: funnel cloud descending (no damage) -> touchdown / mature -> rope-out -> gone.
 * The wind field is a Rankine vortex around the parent axis plus up to six orbiting sub-vortices (multi-vortex
 * tornado) that are one EF category stronger but much narrower: they carve the damage paths and fling entities.
 * Everything that matters for rendering is derived on the client from the synced (ef, seed, subs, age, life).
 */
public class TornadoEntity extends Entity {
    public static final int FUNNEL_TICKS = 500;
    public static final int ROPE_TICKS = 500;
    private static final int MAX_DEBRIS = 140;

    private static final EntityDataAccessor<Integer> EF = SynchedEntityData.defineId(TornadoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SEED = SynchedEntityData.defineId(TornadoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SUBS = SynchedEntityData.defineId(TornadoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(TornadoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(TornadoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> HEADING = SynchedEntityData.defineId(TornadoEntity.class, EntityDataSerializers.FLOAT);

    private final Map<Long, Integer> scour = new HashMap<>();
    private final double[] w = new double[4];
    private final double[] acc = new double[5];
    private int debris;
    private float heading;
    private UUID cellUuid;

    public TornadoEntity(EntityType<? extends TornadoEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    /** Creates and spawns a tornado at the given spot. {@code heading} is a math angle: 0 = east, PI/2 = north. */
    public static TornadoEntity create(ServerLevel sl, double x, double z, int ef, boolean multi, float heading, UUID cell) {
        TornadoEntity t = ModEntities.TORNADO.get().create(sl);
        if (t == null) {
            return null;
        }
        int level = Mth.clamp(ef, 0, 5);
        RandomSource rnd = sl.random;
        int gy = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
        t.moveTo(x, gy, z, 0F, 0F);
        t.entityData.set(EF, level);
        t.entityData.set(SEED, rnd.nextInt());
        int subs = 0;
        if (multi && level >= 1) {
            subs = 2 + rnd.nextInt(level >= 3 ? 5 : 3);   // 2..6
        }
        t.entityData.set(SUBS, Math.min(6, subs));
        t.entityData.set(LIFE, Math.max(1400, (int) (EfScale.of(level).seconds * 20 * WeatherConfig.LIFETIME.get())));
        t.heading = heading;
        t.entityData.set(HEADING, heading);
        t.cellUuid = cell;
        sl.addFreshEntity(t);
        return t;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(EF, 1);
        entityData.define(SEED, 0);
        entityData.define(SUBS, 0);
        entityData.define(AGE, 0);
        entityData.define(LIFE, 1400);
        entityData.define(HEADING, 0F);
    }

    // ------------------------------------------------------------------ getters / shared formulas

    public int getEf() { return entityData.get(EF); }
    public int getSeed() { return entityData.get(SEED); }
    public int getSubs() { return entityData.get(SUBS); }
    public int getAge() { return entityData.get(AGE); }
    public int getLife() { return entityData.get(LIFE); }
    public float getHeadingRad() { return entityData.get(HEADING); }
    public EfScale efScale() { return EfScale.of(getEf()); }

    /** 0 while the funnel is still dangling in the air, 1 at full strength, decays while roping out. */
    public static float intensity(float age, int life) {
        float touch = FUNNEL_TICKS * 0.9F;
        if (age < touch) {
            return 0F;
        }
        float up = VortexMath.smooth(touch, touch + 100F, age);
        float ropeStart = life - ROPE_TICKS;
        float down = age > ropeStart ? 1F - 0.75F * (age - ropeStart) / ROPE_TICKS : 1F;
        float end = 1F - VortexMath.smooth(life - 60F, life, age);
        return up * Math.max(down, 0.2F) * end;
    }

    /** How far the funnel cloud has descended from the cloud base (0..1). */
    public static float funnelProgress(float age) {
        float p = Math.min(1F, age / FUNNEL_TICKS);
        return (float) Math.pow(p, 0.8D);
    }

    /** Fraction of the rope-out phase (0 before it, 1 at the very end). */
    public static float ropeFactor(float age, int life) {
        return Mth.clamp((age - (life - ROPE_TICKS)) / ROPE_TICKS, 0F, 1F);
    }

    // ------------------------------------------------------------------ plumbing

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Ef", getEf());
        tag.putInt("Seed", getSeed());
        tag.putInt("Subs", getSubs());
        tag.putInt("Age", getAge());
        tag.putInt("Life", getLife());
        tag.putFloat("Heading", heading);
        if (cellUuid != null) {
            tag.putUUID("Cell", cellUuid);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(EF, tag.getInt("Ef"));
        entityData.set(SEED, tag.getInt("Seed"));
        entityData.set(SUBS, tag.getInt("Subs"));
        entityData.set(AGE, tag.getInt("Age"));
        entityData.set(LIFE, Math.max(600, tag.getInt("Life")));
        heading = tag.getFloat("Heading");
        entityData.set(HEADING, heading);
        cellUuid = tag.hasUUID("Cell") ? tag.getUUID("Cell") : null;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean ignoreExplosion() {
        return true;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 1000D * 1000D;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        EfScale ef = efScale();
        double r = ef.coreRadius * 6D;
        return new AABB(getX() - r, getY() - 2D, getZ() - r, getX() + r, getY() + 140D, getZ() + r);
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            WeatherClientFX.tickTornado(this);
            return;
        }
        if (!(level() instanceof ServerLevel sl)) {
            return;
        }
        int age = entityData.get(AGE) + 1;
        entityData.set(AGE, age);
        int life = entityData.get(LIFE);
        if (age >= life) {
            discard();
            return;
        }
        EfScale ef = EfScale.of(getEf());
        float inten = intensity(age, life);
        moveStep(sl, ef, age, life);
        if (inten > 0.02F) {
            if (WeatherConfig.ENTITY_EFFECTS.get()) {
                affectEntities(sl, ef, age, inten);
            }
            if (WeatherConfig.BLOCK_DAMAGE.get() && tickCount % 2 == 0) {
                destroyBlocks(sl, ef, age, inten);
            }
        }
    }

    private void moveStep(ServerLevel sl, EfScale ef, int age, int life) {
        RandomSource rnd = sl.random;
        if (cellUuid != null) {
            Entity c = sl.getEntity(cellUuid);
            if (c instanceof StormCellEntity cell) {
                float d = cell.getHeading() - heading;
                d = (float) Math.atan2(Math.sin(d), Math.cos(d));
                heading += d * 0.004F;
            }
        }
        heading += (float) (rnd.nextGaussian() * 0.004D);

        double speed = ef.travel * WeatherConfig.SPEED.get() * (age < FUNNEL_TICKS ? 0.5D : 1D);
        double dirX = Math.cos(heading);
        double dirZ = -Math.sin(heading);
        double wobble = 0.05D * Math.sin(age * 0.05D);
        double dx = dirX * speed + dirZ * wobble;
        double dz = dirZ * speed - dirX * wobble;

        double nx = getX() + dx;
        double nz = getZ() + dz;
        // never wander into chunks that are not loaded: rope out instead
        if (!sl.isLoaded(BlockPos.containing(nx + dirX * 48D, 64D, nz + dirZ * 48D))) {
            int life2 = entityData.get(LIFE);
            if (life2 > age + ROPE_TICKS) {
                entityData.set(LIFE, age + ROPE_TICKS);
            }
            return;
        }
        int gy = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(nx), Mth.floor(nz));
        double ny = getY() + (gy - getY()) * 0.15D;
        setPos(nx, ny, nz);
        setDeltaMovement(dx, 0D, dz);
        if (age % 10 == 0) {
            entityData.set(HEADING, heading);
        }
    }

    // ------------------------------------------------------------------ the wind

    private boolean eligible(Entity e) {
        if (e instanceof TornadoEntity || e instanceof StormCellEntity || e.isSpectator() || !e.isAlive() || e.isPassenger()) {
            return false;
        }
        if (e instanceof Player p && p.getAbilities().flying) {
            return false;
        }
        return e instanceof LivingEntity || e instanceof ItemEntity || e instanceof FallingBlockEntity
                || e instanceof Boat || e instanceof AbstractMinecart || e instanceof PrimedTnt;
    }

    private void contribution(double px, double pz, double by, double ey, double rc, double vmax, double liftMax, double h) {
        VortexMath.wind(px, pz, rc, vmax, w);
        double r = w[3];
        double vt = w[2];
        acc[0] += w[0];
        acc[2] += w[1];
        if (r > 0.6D) {
            acc[0] += -px / r * 0.30D * vt;     // inflow towards the axis
            acc[2] += -pz / r * 0.30D * vt;
        }
        double hf = Mth.clamp(1D - (ey - by) / h, 0D, 1D);
        acc[1] += liftMax * Math.exp(-Math.pow(r / (1.5D * rc), 2D)) * (0.4D + 0.6D * Math.sqrt(hf));   // updraft
        acc[3] = Math.max(acc[3], vt);
        acc[4] = Math.min(acc[4], r / rc);
    }

    private void affectEntities(ServerLevel sl, EfScale ef, int age, float inten) {
        double rc = ef.coreRadius;
        double reach = rc * 3.2D + 6D;
        double cx = getX();
        double cz = getZ();
        double by = getY();
        double h = ef.height;
        int seed = getSeed();
        int subs = getSubs();
        double vmax = ef.windSpeed * inten;
        double liftMax = (0.30D + 0.07D * ef.ordinal()) * inten;

        AABB box = new AABB(cx - reach, by - 3D, cz - reach, cx + reach, by + h, cz + reach);
        List<Entity> list = sl.getEntities(this, box, this::eligible);
        int debrisNow = 0;
        int processed = 0;
        for (Entity e : list) {
            if (++processed > 160) {
                break;
            }
            boolean isDebris = e instanceof FallingBlockEntity;
            if (isDebris) {
                debrisNow++;
            }
            acc[0] = 0D;
            acc[1] = 0D;
            acc[2] = 0D;
            acc[3] = 0D;
            acc[4] = 99D;
            double ey = e.getY();
            contribution(e.getX() - cx, e.getZ() - cz, by, ey, rc, vmax, liftMax, h);
            for (int i = 0; i < subs; i++) {
                float s = VortexMath.subStrength(seed, i, age, FUNNEL_TICKS);
                if (s < 0.03F) {
                    continue;
                }
                double sx = cx + VortexMath.subOffX(seed, i, age, rc);
                double sz = cz + VortexMath.subOffZ(seed, i, age, rc);
                double src = VortexMath.subRadius(seed, i, rc);
                contribution(e.getX() - sx, e.getZ() - sz, by, ey, src, vmax * 1.35D * s, liftMax * 0.8D * s, h);
            }

            double tx = acc[0];
            double ty = acc[1];
            double tz = acc[2];
            double mass = Math.max(0.3D, e.getBbWidth() * e.getBbWidth() * e.getBbHeight());
            double k = (isDebris ? 0.24D : (e instanceof ItemEntity ? 0.30D : 0.13D)) / (0.5D + 0.5D * mass);
            if (e.isShiftKeyDown()) {
                k *= 0.55D;   // crouch to hold on
            }
            if (!sl.canSeeSky(e.blockPosition())) {
                k *= 0.25D;   // a roof helps (until the wind takes it)
            }
            k = Math.min(k, 0.45D);

            Vec3 v = e.getDeltaMovement();
            double nvx = v.x + (tx - v.x) * k;
            double nvz = v.z + (tz - v.z) * k;
            double nvy = v.y;
            if (ty > 0.02D) {
                nvy = v.y + (Math.min(ty, 0.9D) - v.y) * k * 0.7D;
            }
            nvx += (sl.random.nextDouble() - 0.5D) * 0.03D * inten;
            nvz += (sl.random.nextDouble() - 0.5D) * 0.03D * inten;
            e.setDeltaMovement(nvx, nvy, nvz);
            e.hurtMarked = true;

            if (!isDebris && e instanceof LivingEntity && acc[4] < 1.25D && acc[3] > 0.15D && tickCount % 8 == 0) {
                e.hurt(sl.damageSources().flyIntoWall(), (float) (1.5D + ef.ordinal() * 1.6D * inten));
            }
        }
        debris = debrisNow;
    }

    // ------------------------------------------------------------------ the destruction

    private void destroyBlocks(ServerLevel sl, EfScale ef, int age, float inten) {
        int budget = Math.max(1, Mth.ceil((3 + ef.ordinal() * 3) * inten));
        double rc = ef.coreRadius;
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        carve(sl, getX(), getZ(), rc * 1.35D, ef.ordinal(), budget, inten, mp);
        int seed = getSeed();
        int subs = getSubs();
        for (int i = 0; i < subs; i++) {
            float s = VortexMath.subStrength(seed, i, age, FUNNEL_TICKS);
            if (s < 0.2F) {
                continue;
            }
            double sx = getX() + VortexMath.subOffX(seed, i, age, rc);
            double sz = getZ() + VortexMath.subOffZ(seed, i, age, rc);
            // suction vortices are one category stronger than the parent, but very narrow
            carve(sl, sx, sz, VortexMath.subRadius(seed, i, rc) * 1.7D, Math.min(5, ef.ordinal() + 1), Math.max(1, budget / 2), inten * s, mp);
        }
        if (scour.size() > 20000) {
            scour.clear();
        }
    }

    private void carve(ServerLevel sl, double cx, double cz, double radius, int efLevel, int budget, float strength, BlockPos.MutableBlockPos mp) {
        EfScale lvl = EfScale.of(efLevel);
        RandomSource rnd = sl.random;
        for (int n = 0; n < budget; n++) {
            double a = rnd.nextDouble() * Math.PI * 2D;
            double rr = Math.sqrt(rnd.nextDouble()) * radius;
            int x = Mth.floor(cx + Math.cos(a) * rr);
            int z = Mth.floor(cz - Math.sin(a) * rr);
            mp.set(x, 64, z);
            if (!sl.isLoaded(mp)) {
                continue;
            }
            double falloff = 1D - 0.5D * (rr / radius);
            if (rnd.nextDouble() > falloff * strength) {
                continue;
            }
            int top = sl.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
            for (int y = top + 1; y >= top; y--) {   // plants above the roof first, then the top block itself
                mp.set(x, y, z);
                if (removeBlock(sl, mp, lvl)) {
                    break;
                }
            }
        }
    }

    private boolean removeBlock(ServerLevel sl, BlockPos.MutableBlockPos mp, EfScale lvl) {
        BlockState st = sl.getBlockState(mp);
        if (st.isAir() || !st.getFluidState().isEmpty() || st.hasBlockEntity()) {
            return false;
        }
        float hard = st.getDestroySpeed(sl, mp);
        if (hard < 0F) {
            return false;   // bedrock etc.
        }
        boolean ground = st.is(BlockTags.DIRT) || st.is(BlockTags.SAND) || st.is(Blocks.GRAVEL) || st.is(BlockTags.BASE_STONE_OVERWORLD);
        if (ground) {
            if (lvl.scour <= 0) {
                return false;
            }
            long key = ((long) mp.getX() << 32) ^ (mp.getZ() & 0xFFFFFFFFL);
            int depth = scour.getOrDefault(key, 0);
            if (depth >= lvl.scour) {
                return false;   // storm cellars survive: the scour depth is limited
            }
            scour.put(key, depth + 1);
        } else if (hard > lvl.hardness) {
            return false;
        }
        BlockPos pos = mp.immutable();
        boolean light = hard <= 0.45F;   // leaves, glass, plants: simply blown away
        if (!light && WeatherConfig.DEBRIS.get() && debris < MAX_DEBRIS && sl.random.nextFloat() < 0.5F) {
            FallingBlockEntity fb = FallingBlockEntity.fall(sl, pos, st);
            fb.dropItem = false;
            fb.setHurtsEntities(1.5F, 10);
            fb.setDeltaMovement((sl.random.nextDouble() - 0.5D) * 0.4D, 0.4D + sl.random.nextDouble() * 0.4D, (sl.random.nextDouble() - 0.5D) * 0.4D);
            debris++;
        } else {
            sl.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
        return true;
    }
}
