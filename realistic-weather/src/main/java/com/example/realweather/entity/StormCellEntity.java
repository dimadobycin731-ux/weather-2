package com.example.realweather.entity;

import com.example.realweather.EfScale;
import com.example.realweather.VortexMath;
import com.example.realweather.WeatherConfig;
import com.example.realweather.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.network.NetworkHooks;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A supercell: a big dark cloud deck that drifts with the wind, strikes lightning, gusts and - when it is strong and
 * mature - drops a tornado from its rear flank. The cloud itself is drawn by the client from the synced values.
 */
public class StormCellEntity extends Entity {
    /** Height of the cloud base above the ground under the cell, in blocks. */
    public static final int CLOUD_BASE = 125;

    private static final EntityDataAccessor<Float> INTENSITY = SynchedEntityData.defineId(StormCellEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(StormCellEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEADING = SynchedEntityData.defineId(StormCellEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(StormCellEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SEED = SynchedEntityData.defineId(StormCellEntity.class, EntityDataSerializers.INT);

    private float baseIntensity = 0.8F;
    private int life = 12000;
    private boolean quick;
    private UUID tornado;

    public StormCellEntity(EntityType<? extends StormCellEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public static StormCellEntity create(ServerLevel sl, double x, double z, float heading, float intensity, boolean quick) {
        StormCellEntity c = ModEntities.STORM_CELL.get().create(sl);
        if (c == null) {
            return null;
        }
        RandomSource rnd = sl.random;
        int gy = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
        c.moveTo(x, gy, z, 0F, 0F);
        c.baseIntensity = Mth.clamp(intensity, 0.2F, 1F);
        c.quick = quick;
        c.life = 9000 + rnd.nextInt(7000);
        c.entityData.set(RADIUS, 130F + rnd.nextFloat() * 60F);
        c.entityData.set(HEADING, heading);
        c.entityData.set(SEED, rnd.nextInt());
        sl.addFreshEntity(c);
        return c;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(INTENSITY, 0F);
        entityData.define(RADIUS, 150F);
        entityData.define(HEADING, 0F);
        entityData.define(AGE, 0);
        entityData.define(SEED, 0);
    }

    public float getIntensity() { return entityData.get(INTENSITY); }
    public float getRadius() { return entityData.get(RADIUS); }
    public float getHeading() { return entityData.get(HEADING); }
    public int getAge() { return entityData.get(AGE); }
    public int getSeed() { return entityData.get(SEED); }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("Base", baseIntensity);
        tag.putInt("Life", life);
        tag.putInt("Age", getAge());
        tag.putFloat("Radius", getRadius());
        tag.putFloat("Heading", getHeading());
        tag.putInt("Seed", getSeed());
        tag.putBoolean("Quick", quick);
        if (tornado != null) {
            tag.putUUID("Tornado", tornado);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        baseIntensity = tag.contains("Base") ? tag.getFloat("Base") : 0.8F;
        life = tag.contains("Life") ? tag.getInt("Life") : 12000;
        entityData.set(AGE, tag.getInt("Age"));
        entityData.set(RADIUS, tag.contains("Radius") ? tag.getFloat("Radius") : 150F);
        entityData.set(HEADING, tag.getFloat("Heading"));
        entityData.set(SEED, tag.getInt("Seed"));
        quick = tag.getBoolean("Quick");
        tornado = tag.hasUUID("Tornado") ? tag.getUUID("Tornado") : null;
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
        return distance < 1100D * 1100D;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        double r = getRadius() * 1.3D;
        return new AABB(getX() - r, getY(), getZ() - r, getX() + r, getY() + CLOUD_BASE + 90D, getZ() + r);
    }

    // ------------------------------------------------------------------ tick (server only; the client just reads synced data)

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !(level() instanceof ServerLevel sl)) {
            return;
        }
        int age = getAge() + 1;
        entityData.set(AGE, age);
        float env = VortexMath.smooth(0F, 1500F, age) * (1F - VortexMath.smooth(life - 2400F, life, age));
        float inten = baseIntensity * env;
        entityData.set(INTENSITY, inten);
        if (age >= life) {
            discard();
            return;
        }
        if (age % 200 == 0 && sl.getNearestPlayer(this, 700D) == null) {
            discard();   // nobody around: do not waste ticks
            return;
        }

        // drift with the wind
        float h = getHeading();
        double nx = getX() + Math.cos(h) * 0.10D;
        double nz = getZ() - Math.sin(h) * 0.10D;
        if (!sl.isLoaded(BlockPos.containing(nx, 64D, nz))) {
            discard();
            return;
        }
        double ny = getY();
        if (age % 20 == 0) {
            ny += (sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(nx), Mth.floor(nz)) - getY()) * 0.5D;
        }
        setPos(nx, ny, nz);

        if (age == 5 || age % 2400 == 0) {
            if (!sl.isThundering()) {
                sl.setWeatherParameters(0, 24000, true, true);   // a supercell brings a thunderstorm with it
            }
        }
        if (WeatherConfig.LIGHTNING.get() && age % 20 == 0 && inten > 0.3F && sl.random.nextFloat() < 0.22F * inten) {
            strike(sl);
        }
        if (WeatherConfig.GUSTS.get() && age % 4 == 0 && inten > 0.2F) {
            gust(sl, age, inten);
        }
        if (age > (quick ? 600 : 2400) && inten > 0.5F && age % 20 == 0) {
            maybeSpawnTornado(sl, inten);
        }
    }

    private void strike(ServerLevel sl) {
        double r = getRadius();
        List<ServerPlayer> inside = new ArrayList<>();
        for (ServerPlayer p : sl.players()) {
            if (p.distanceToSqr(getX(), p.getY(), getZ()) < r * r) {
                inside.add(p);
            }
        }
        RandomSource rnd = sl.random;
        double x;
        double z;
        if (!inside.isEmpty() && rnd.nextFloat() < 0.6F) {
            ServerPlayer p = inside.get(rnd.nextInt(inside.size()));
            double a = rnd.nextDouble() * Math.PI * 2D;
            double d = 25D + rnd.nextDouble() * 45D;   // close enough to be dramatic, far enough to be fair
            x = p.getX() + Math.cos(a) * d;
            z = p.getZ() + Math.sin(a) * d;
        } else {
            double a = rnd.nextDouble() * Math.PI * 2D;
            double d = Math.sqrt(rnd.nextDouble()) * r * 0.9D;
            x = getX() + Math.cos(a) * d;
            z = getZ() + Math.sin(a) * d;
        }
        BlockPos probe = BlockPos.containing(x, 64D, z);
        if (!sl.isLoaded(probe)) {
            return;
        }
        int y = sl.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
        if (bolt != null) {
            bolt.moveTo(x, y, z, 0F, 0F);
            sl.addFreshEntity(bolt);
        }
    }

    private void gust(ServerLevel sl, int age, float inten) {
        double r = getRadius();
        float h = getHeading();
        double push = 0.015D * inten * (0.5D + 0.5D * Math.sin(age * 0.07D + getSeed()));
        for (ServerPlayer p : sl.players()) {
            if (p.isSpectator() || p.getAbilities().flying || p.distanceToSqr(getX(), p.getY(), getZ()) > r * r) {
                continue;
            }
            if (!sl.canSeeSky(p.blockPosition())) {
                continue;
            }
            p.setDeltaMovement(p.getDeltaMovement().add(Math.cos(h) * push, 0D, -Math.sin(h) * push));
            p.hurtMarked = true;
        }
    }

    private void maybeSpawnTornado(ServerLevel sl, float inten) {
        if (tornado != null) {
            Entity t = sl.getEntity(tornado);
            if (t != null && t.isAlive()) {
                return;
            }
        }
        double chance = quick ? 1D : WeatherConfig.TORNADO_CHANCE.get() * inten;
        RandomSource rnd = sl.random;
        if (rnd.nextDouble() > chance) {
            return;
        }
        // Enhanced Fujita rating: weak ones are common, strong ones need a strong storm
        double[] base = {30D, 28D, 20D, 12D, 7D, 3D};
        double total = 0D;
        double[] wt = new double[6];
        for (int i = 0; i <= Math.min(5, WeatherConfig.MAX_EF.get()); i++) {
            wt[i] = base[i] * Math.pow(Math.max(0.05D, inten), i);
            total += wt[i];
        }
        double roll = rnd.nextDouble() * total;
        int ef = 0;
        for (int i = 0; i < 6; i++) {
            roll -= wt[i];
            if (roll <= 0D) {
                ef = i;
                break;
            }
        }
        double[] multiChance = {0D, 0.25D, 0.5D, 0.6D, 0.7D, 0.8D};
        boolean multi = rnd.nextDouble() < multiChance[ef] * WeatherConfig.MULTI_VORTEX.get();
        float h = getHeading();
        double r = getRadius();
        double x = getX() - Math.cos(h) * 0.18D * r + (rnd.nextDouble() - 0.5D) * 0.2D * r;   // rear flank downdraft area
        double z = getZ() + Math.sin(h) * 0.18D * r + (rnd.nextDouble() - 0.5D) * 0.2D * r;
        if (!sl.isLoaded(BlockPos.containing(x, 64D, z))) {
            return;
        }
        TornadoEntity t = TornadoEntity.create(sl, x, z, ef, multi, h, getUUID());
        if (t != null) {
            tornado = t.getUUID();
        }
    }
}
