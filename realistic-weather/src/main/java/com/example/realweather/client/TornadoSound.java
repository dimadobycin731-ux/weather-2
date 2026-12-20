package com.example.realweather.client;

import com.example.realweather.EfScale;
import com.example.realweather.entity.TornadoEntity;
import com.example.realweather.registry.ModSounds;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/** Looping freight-train roar that follows the tornado; louder and lower for stronger ones. */
public class TornadoSound extends AbstractTickableSoundInstance {
    private final TornadoEntity tornado;

    public TornadoSound(TornadoEntity tornado) {
        super(ModSounds.TORNADO_LOOP.get(), SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
        this.tornado = tornado;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.1F;
        this.pitch = 1.0F;
        update();
    }

    @Override
    public void tick() {
        if (tornado.isRemoved()) {
            this.stop();
            return;
        }
        update();
    }

    private void update() {
        EfScale ef = tornado.efScale();
        float prog = TornadoEntity.funnelProgress(tornado.getAge());
        this.x = tornado.getX();
        this.y = tornado.getY() + 10D;
        this.z = tornado.getZ();
        this.volume = (1.2F + 0.45F * ef.ordinal()) * (0.1F + 0.9F * prog);
        this.pitch = Mth.clamp(1.05F - 0.05F * ef.ordinal(), 0.5F, 2.0F);
    }
}
