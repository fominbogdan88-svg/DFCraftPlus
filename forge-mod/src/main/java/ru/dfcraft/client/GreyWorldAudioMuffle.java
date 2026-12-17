package ru.dfcraft.client;

import ru.dfcraft.DfKeys;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.DFcraft;

/** Smoothly muffles ambient/world audio in GreyWorld or severe low-dopamine, keeping footsteps, heartbeat & calls clear. */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class GreyWorldAudioMuffle {
    private static final ResourceLocation GREY_PIT = ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "grey_pit");
    private static final ResourceLocation GREY_WORLD = ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "grey_world");

    private GreyWorldAudioMuffle() { }

    @SubscribeEvent
    public static void onPlaySound(PlaySoundEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ResourceLocation dim = mc.level.dimension().location();
        int dop = PhoneClientState.get().dopamine();
        boolean active = GREY_PIT.equals(dim) || GREY_WORLD.equals(dim) || (dop >= 0 && dop < 12);
        if (!active) return;

        SoundInstance orig = event.getSound();
        if (orig == null || orig instanceof TickableSoundInstance || orig instanceof MuffledSound) return;

        String path = orig.getLocation().getPath();
        // Leave footsteps, heartbeat, UI & phone/tutor call sounds unmuffled
        if (path.contains(DfKeys.STEP) || path.contains(DfKeys.HEARTBEAT) || path.contains(DfKeys.NOTE_BLOCK)
            || path.contains(DfKeys.AMETHYST) || path.contains(DfKeys.EXPERIENCE_ORB)
            || path.contains(DfKeys.LEVELUP) || path.contains("ui.")) {
            return;
        }
        event.setSound(new MuffledSound(orig));
    }

    private static final class MuffledSound implements SoundInstance {
        private final SoundInstance delegate;

        MuffledSound(SoundInstance delegate) {
            this.delegate = delegate;
        }

        @Override public ResourceLocation getLocation() { return delegate.getLocation(); }
        @Override public WeighedSoundEvents resolve(SoundManager manager) { return delegate.resolve(manager); }
        @Override public Sound getSound() { return delegate.getSound(); }
        @Override public SoundSource getSource() { return delegate.getSource(); }
        @Override public boolean isLooping() { return delegate.isLooping(); }
        @Override public boolean isRelative() { return delegate.isRelative(); }
        @Override public int getDelay() { return delegate.getDelay(); }
        @Override public float getVolume() { return delegate.getVolume() * 0.22F; }
        @Override public float getPitch() { return delegate.getPitch() * 0.85F; }
        @Override public double getX() { return delegate.getX(); }
        @Override public double getY() { return delegate.getY(); }
        @Override public double getZ() { return delegate.getZ(); }
        @Override public Attenuation getAttenuation() { return delegate.getAttenuation(); }
    }
}
