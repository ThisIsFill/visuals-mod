package filevisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GameOptions;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticlesMode;

// Уменьшает тяжёлые настройки графики и потом возвращает как было
public final class Boost {
    public static class Saved {
        public String particles, clouds;
        public boolean shadows, vsync;
        public int biomeBlend, viewDistance, simulation;
        public double entityDistance;
    }

    private static boolean on(boolean choice) {
        return choice && Module.BOOST_FPS.enabled();
    }

    public static boolean hidesTotem() {
        return on(Config.get().noTotem);
    }

    public static boolean hidesFog() {
        return on(Config.get().noFog);
    }

    public static boolean hidesPlayers() {
        return on(Config.get().noPlayers);
    }

    public static boolean hidesSunMoon() {
        return on(Config.get().noSunMoon);
    }

    // нужно ли не рисовать это существо
    public static boolean hides(Entity entity) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (entity == mc.player) return false;
        if (entity instanceof PlayerEntity) return hidesPlayers();
        if (entity instanceof LightningEntity) return on(Config.get().noWeather);
        return entity instanceof MobEntity && on(Config.get().noMobs);
    }

    public static void tick(MinecraftClient mc) {
        if (mc.world != null && on(Config.get().noWeather)) {
            mc.world.setRainGradient(0f);
            mc.world.setThunderGradient(0f);
        }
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
        s.viewDistance = o.getViewDistance().getValue();
        s.simulation = o.getSimulationDistance().getValue();
        Config.get().boostSaved = s;
        // дальность прорисовки влияет на FPS сильнее всего
        o.getViewDistance().setValue(Math.min(s.viewDistance, 8));
        o.getSimulationDistance().setValue(Math.min(s.simulation, 5));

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
        if (s.viewDistance > 0) o.getViewDistance().setValue(s.viewDistance);
        if (s.simulation > 0) o.getSimulationDistance().setValue(s.simulation);
        o.write();
        Config.get().boostSaved = null;
    }
}
