package immersive_aircraft.backport;

import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

public final class SoundEvent {

    private final ResourceLocation name;

    public SoundEvent(ResourceLocation name) {
        this.name = name;
    }

    public ResourceLocation getSoundName() {
        return name;
    }

    public static void play(World w, double x, double y, double z, SoundEvent s, float volume, float pitch,
        boolean delayed) {
        w.playSound(x, y, z, s.name.toString(), volume, pitch, delayed);
    }

    public static void play(World w, net.minecraft.entity.player.EntityPlayer exclude, double x, double y, double z,
        SoundEvent s, float volume, float pitch) {
        if (!w.isRemote) w.playSoundEffect(x, y, z, s.name.toString(), volume, pitch);
    }
}
