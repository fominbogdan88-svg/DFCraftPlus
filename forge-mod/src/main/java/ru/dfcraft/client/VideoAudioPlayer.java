package ru.dfcraft.client;

import com.mojang.blaze3d.audio.Channel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;

/** Plays the bundled OGG track for a video through Minecraft's RECORDS channel with pause and mute control. */
final class VideoAudioPlayer {
    private SoundInstance playing;
    private float appliedPitch = 1.0f;
    private float appliedVolume = 0.9f;
    private volatile boolean muted;
    private volatile boolean paused;
    private Boolean channelPaused;

    private VideoAudioPlayer() { }

    static VideoAudioPlayer create() {
        return new VideoAudioPlayer();
    }

    boolean start(BundledVideos.Clip clip) {
        stop();
        Minecraft mc = Minecraft.getInstance();
        ResourceLocation audio = BundledVideos.audioResource(clip);
        ResourceLocation event = BundledVideos.audioEvent(clip);
        try {
            if (mc.getResourceManager().getResource(audio).isEmpty() || mc.getSoundManager().getSoundEvent(event) == null)
                return false;

            playing = new SimpleSoundInstance(event, SoundSource.RECORDS, 0.9f, 1.0f,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE,
                0.0, 0.0, 0.0, true);
            mc.getSoundManager().play(playing);
            appliedPitch = 1.0f;
            appliedVolume = muted ? 0.0f : 0.9f;
            channelPaused = null;
            return true;
        } catch (RuntimeException exception) {
            stop();
            return false;
        }
    }

    void setMuted(boolean muted) {
        this.muted = muted;
    }

    void setPaused(boolean paused) {
        this.paused = paused;
        Minecraft mc = Minecraft.getInstance();
        if (playing == null) return;
        var handle = mc.getSoundManager().soundEngine.instanceToChannel.get(playing);
        if (handle != null && !handle.isStopped()) {
            handle.execute(paused ? Channel::pause : Channel::unpause);
            channelPaused = paused;
        }
    }

    void tick() {
        if (playing == null) return;
        Minecraft mc = Minecraft.getInstance();
        var handle = mc.getSoundManager().soundEngine.instanceToChannel.get(playing);
        if (handle == null || handle.isStopped()) return;

        if (channelPaused == null || channelPaused != paused) {
            boolean wantPause = paused;
            handle.execute(wantPause ? Channel::pause : Channel::unpause);
            channelPaused = wantPause;
        }

        float pitch = DiAftermath.active() ? 0.5f : 1.0f;
        float baseVol = muted ? 0.0f : 0.9f;
        float volume = DiAftermath.active() ? baseVol * DiAftermath.fadeVolume() : baseVol;
        if (Math.abs(appliedPitch - pitch) < 0.001f && Math.abs(appliedVolume - volume) < 0.01f) return;
        handle.execute(channel -> {
            channel.setPitch(pitch);
            channel.setVolume(volume);
        });
        appliedPitch = pitch;
        appliedVolume = volume;
    }

    void stop() {
        if (playing != null) Minecraft.getInstance().getSoundManager().stop(playing);
        playing = null;
        channelPaused = null;
        appliedPitch = 1.0f;
        appliedVolume = 0.9f;
    }
}
