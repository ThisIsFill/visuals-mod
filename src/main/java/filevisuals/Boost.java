package filevisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GameOptions;
import net.minecraft.particle.ParticlesMode;

// Уменьшает тяжёлые настройки графики и потом возвращает как было
public final class Boost {
    public static class Saved {
        public String particles, clouds;
        public boolean shadows, vsync;
        public int biomeBlend;
        public double entityDistance;
    }

    public static void apply() {
        GameOptions o = MinecraftClient.getInstance().options;
        Saved s = new Saved();
        s.particles = o.getParticles().getValue().name();
        s.clouds = o.getCloudRenderMode().getValue().name();
        s.shadows = o.getEntityShadows().getValue();
        s.vsync = o.getEnableVsync().getValue();
        s.biomeBlend = o.getBiomeBlendRadius().getValue();
        s.entityDistance = o.getEntityDistanceScaling().getValue();
        Config.get().boostSaved = s;

        o.getParticles().setValue(ParticlesMode.MINIMAL);
        o.getCloudRenderMode().setValue(CloudRenderMode.OFF);
        o.getEntityShadows().setValue(false);
        o.getEnableVsync().setValue(false);
        o.getBiomeBlendRadius().setValue(0);
        o.getEntityDistanceScaling().setValue(0.75);
        o.write();
    }

    public static void restore() {
        Saved s = Config.get().boostSaved;
        if (s == null) return;
        GameOptions o = MinecraftClient.getInstance().options;
        o.getParticles().setValue(ParticlesMode.valueOf(s.particles));
        o.getCloudRenderMode().setValue(CloudRenderMode.valueOf(s.clouds));
        o.getEntityShadows().setValue(s.shadows);
        o.getEnableVsync().setValue(s.vsync);
        o.getBiomeBlendRadius().setValue(s.biomeBlend);
        o.getEntityDistanceScaling().setValue(s.entityDistance);
        o.write();
        Config.get().boostSaved = null;
    }
}
