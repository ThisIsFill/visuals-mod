package filevisuals;

import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

// Зацикленный звук метели. Громкость регулируется ползунком "Погода" в настройках звука.
public class BlizzardSound extends MovingSoundInstance {
    public BlizzardSound() {
        super(SoundEvent.of(Identifier.of("filevisuals", "blizzard")), SoundCategory.WEATHER, SoundInstance.createRandom());
        this.repeat = true;
        this.repeatDelay = 0;
        this.relative = true;
        this.attenuationType = SoundInstance.AttenuationType.NONE;
        this.volume = 0.6f;
    }

    @Override
    public void tick() {
    }
}
