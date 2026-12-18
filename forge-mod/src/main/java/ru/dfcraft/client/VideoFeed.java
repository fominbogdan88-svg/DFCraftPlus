package ru.dfcraft.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import ru.dfcraft.DFcraft;
import ru.dfcraft.PhoneNetwork;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.SourceDataLine;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipInputStream;

/** Interactive client-side TikTok & YouTube player with pause, mute, like, skip, and non-blocking FFmpeg detection. */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class VideoFeed {
    private static final int FRAME_WIDTH = BundledVideos.FRAME_WIDTH;
    private static final int FRAME_HEIGHT = BundledVideos.FRAME_HEIGHT;
    private static final int FRAME_BYTES = FRAME_WIDTH * FRAME_HEIGHT * 4;
    private static final int VIDEO_FPS = 20;
    private static final int FEED_WIDTH = 320;
    private static final int HEADER_HEIGHT = 20;
    private static final int FOOTER_HEIGHT = 26;
    private static final int MIN_REWARD_DURATION_MS = 250;
    private static final long MAX_REWARD_DURATION_MS = Duration.ofHours(24).toMillis();
    private static final int MAX_FFMPEG_PROBE_OUTPUT_BYTES = 64 * 1024;
    private static final Pattern FFMPEG_DURATION = Pattern.compile("(?m)^\\s*Duration:\\s*(\\d+):(\\d{2}):(\\d{2}(?:\\.\\d+)?)");
    private static final Pattern FFMPEG_VIDEO_STREAM = Pattern.compile("(?i)\\bVideo:");
    private static final Pattern FFMPEG_AUDIO_STREAM = Pattern.compile("(?i)\\bAudio:");
    private static final Set<String> VIDEO_EXTENSIONS = Set.of("3g2", "3gp", "amv", "asf", "avi", "divx", "dv",
        "f4v", "flv", "gif", "ivf", "m1v", "m2ts", "m2v", "m4v", "mjpeg", "mkv", "mov", "mp4",
        "mpe", "mpeg", "mpg", "mts", "mxf", "nut", "ogv", "qt", "rm", "rmvb", "roq", "ts", "vob",
        "webm", "wmv", "y4m", "yuv");
    private static final ResourceLocation NAZAR_ARENA = ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "nazar_arena");
    private static final ResourceLocation GREY_PIT = ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "grey_pit");
    private static final ResourceLocation LEGACY_GREY_WORLD = ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "grey_world");
    public static final KeyMapping CLOSE_KEY = new KeyMapping("key.dfcraft.video_close", InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_V, "key.categories.dfcraft");
    public static final KeyMapping SKIP_KEY = new KeyMapping("key.dfcraft.video_skip", InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_B, "key.categories.dfcraft");

    private static final AtomicBoolean TOOLS_PROBE_STARTED = new AtomicBoolean(false);
    private static final java.util.concurrent.CountDownLatch TOOLS_PROBE_LATCH = new java.util.concurrent.CountDownLatch(1);
    private static volatile boolean ffmpegAvailable;
    private static volatile boolean ffprobeAvailableCached;

    private enum FeedMode { TIKTOK, YOUTUBE }

    private record VideoSource(BundledVideos.Clip bundled, Path localFile) {
        static VideoSource embedded(BundledVideos.Clip clip) { return new VideoSource(clip, null); }
        static VideoSource local(Path path) { return new VideoSource(null, path); }
        boolean isBundled() { return bundled != null; }
        String title() {
            if (!isBundled()) return localFile.getFileName().toString();
            // Заголовок берём из index.json (его пишет tools/add_video.py): «Тильт старого бога · часть 03/12» и т. п.
            return bundled.title();
        }
    }

    private static final Player TIKTOK = new Player(FeedMode.TIKTOK);
    private static final Player YOUTUBE = new Player(FeedMode.YOUTUBE);
    private static volatile Player focusedPlayer = TIKTOK;
    private static volatile Player lastAttempt = TIKTOK;

    private VideoFeed() { }

    static {
        probeMediaToolsAsync();
    }

    private static void probeMediaToolsAsync() {
        if (!TOOLS_PROBE_STARTED.compareAndSet(false, true)) return;
        Thread t = new Thread(() -> {
            try {
                ffmpegAvailable = MediaTools.commandAvailable("ffmpeg");
                ffprobeAvailableCached = ffmpegAvailable && MediaTools.commandAvailable("ffprobe");
            } finally {
                TOOLS_PROBE_LATCH.countDown();
            }
        }, "DFcraft-media-probe");
        t.setDaemon(true);
        t.start();
    }

    public static boolean isActive() { return TIKTOK.active || YOUTUBE.active; }
    public static boolean isTikTokActive() { return TIKTOK.active; }
    public static boolean isYouTubeActive() { return YOUTUBE.active; }
    public static boolean isTikTokPaused() { return TIKTOK.paused; }
    public static boolean isYouTubePaused() { return YOUTUBE.paused; }
    public static boolean isTikTokMuted() { return TIKTOK.muted; }
    public static boolean isYouTubeMuted() { return YOUTUBE.muted; }
    public static String tikTokTitle() { return TIKTOK.currentTitle; }
    public static String youtubeTitle() { return YOUTUBE.currentTitle; }
    public static String lastError() { return lastAttempt.lastError; }

    public static boolean start() {
        focusedPlayer = TIKTOK;
        lastAttempt = TIKTOK;
        return TIKTOK.start();
    }

    public static boolean startYouTube() {
        focusedPlayer = YOUTUBE;
        lastAttempt = YOUTUBE;
        return YOUTUBE.start();
    }

    public static void skip() { inputTarget().skip(); }
    public static void close() { inputTarget().close(); }
    public static void toggleTikTokPause() { TIKTOK.togglePause(); }
    public static void toggleYouTubePause() { YOUTUBE.togglePause(); }
    public static void toggleTikTokMute() { TIKTOK.toggleMute(); }
    public static void toggleYouTubeMute() { YOUTUBE.toggleMute(); }
    public static void skipTikTok() { TIKTOK.skip(); }
    public static void skipYouTube() { YOUTUBE.skip(); }
    public static void closeTikTok() { TIKTOK.close(); }
    public static void closeYouTube() { YOUTUBE.close(); }
    public static void likeTikTok() { TIKTOK.like(); }

    public static void closeAllForAftermath() {
        TIKTOK.close();
        YOUTUBE.close();
    }

    private static Player inputTarget() {
        if (focusedPlayer.active) return focusedPlayer;
        if (TIKTOK.active) return TIKTOK;
        if (YOUTUBE.active) return YOUTUBE;
        return focusedPlayer;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent.Post event) {
        boolean closePressed = CLOSE_KEY.consumeClick();
        boolean skipPressed = SKIP_KEY.consumeClick();
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null) {
            Player target = inputTarget();
            if (closePressed) target.close();
            else if (skipPressed) target.skip();
        }
        TIKTOK.tickLifecycle();
        YOUTUBE.tickLifecycle();
    }

    public static void render(GuiGraphics graphics) {
        TIKTOK.render(graphics);
        YOUTUBE.render(graphics);
    }

    @SubscribeEvent
    public static void mouse(InputEvent.MouseButton.Pre event) {
        TIKTOK.mouse(event);
        YOUTUBE.mouse(event);
    }

    static boolean isVideoFile(Path path) {
        if (!Files.isRegularFile(path)) return false;
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        int extensionStart = name.lastIndexOf('.');
        return !name.startsWith(".") && extensionStart >= 0 &&
            VIDEO_EXTENSIONS.contains(name.substring(extensionStart + 1));
    }

    private static final class Player {
        private Player(FeedMode mode) {
            this.mode = mode;
            this.textureId = ResourceLocation.fromNamespaceAndPath(DFcraft.ID,
                mode == FeedMode.TIKTOK ? "video_feed" : "youtube_video_feed");
        }

        private final AtomicLong FRAME_SEQUENCE = new AtomicLong();
        private final AtomicLong CLIP_SEQUENCE = new AtomicLong();
        private final Object FRAME_LOCK = new Object();
        private final ArrayDeque<byte[]> FRAME_POOL = new ArrayDeque<>(3);
        private final Object PROCESS_LOCK = new Object();

        private volatile boolean active;
        private volatile boolean ffprobeAvailable;
        private volatile boolean skipRequested;
        private volatile boolean paused;
        private volatile boolean muted;
        private volatile int likeFlashTicks;
        private volatile int generation;
        private volatile String lastError = "";
        private volatile String status = "";
        private volatile String audioNotice = "";
        private volatile String currentTitle = "";
        private volatile int currentIndex;
        private volatile int totalVideos;
        private volatile int initialViews;
        private volatile int completedCount;
        private volatile long activeElapsedMs;
        private volatile long currentDurationMs;
        private final VideoAudioPlayer videoAudio = VideoAudioPlayer.create();
        private volatile byte[] latestFrame;
        private volatile Process probeProcess;
        private volatile Process videoProcess;
        private volatile Process audioProcess;
        private volatile SourceDataLine audioLine;

        private DynamicTexture texture;
        private NativeImage textureImage;
        private long uploadedSequence = -1;
        private int overlayX, overlayY, overlayWidth, overlayHeight;
        private int closeX, closeY, skipX, skipY, pauseX, pauseY, muteX, muteY, likeX, likeY;

        private record ProbeInfo(long durationMs, boolean hasAudio) { }
        private enum ClipResult { COMPLETED, SKIPPED, FAILED, STOPPED }

        private final FeedMode mode;
        private final ResourceLocation textureId;

        private boolean start() {
            if (active) return true;
            probeMediaToolsAsync();
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) {
                lastError = "Видео можно открыть только в игровом мире.";
                return false;
            }
            ResourceLocation dim = mc.level.dimension().location();
            if (NAZAR_ARENA.equals(dim) || GREY_PIT.equals(dim) || LEGACY_GREY_WORLD.equals(dim)) {
                lastError = "Видео недоступно в этом измерении.";
                return false;
            }

            if (PhoneClientState.extra().videoLocked()) {
                lastError = PhoneClientState.extra().dopaminePit()
                    ? I18n.get("dfcraft.pit.blocked") : I18n.get("dfcraft.pit.passed");
                return false;
            }

            String folderName = mode == FeedMode.TIKTOK ? "videos" : "youtube";
            Path folder = mc.gameDirectory.toPath().resolve("config").resolve("dfcraft").resolve(folderName);
            List<Path> localVideos;
            try {
                Files.createDirectories(folder);
                localVideos = findVideos(folder);
            } catch (IOException exception) {
                localVideos = List.of();
            }
            if (!localVideos.isEmpty()) {
                try { TOOLS_PROBE_LATCH.await(1500, TimeUnit.MILLISECONDS); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
            }

            boolean canPlayLocal = !localVideos.isEmpty() && ffmpegAvailable;
            ffprobeAvailable = canPlayLocal && ffprobeAvailableCached;
            List<VideoSource> videos = new ArrayList<>();
            List<BundledVideos.Clip> bundled = BundledVideos.forFeed(mode == FeedMode.TIKTOK ? "tiktok" : "youtube");
            if (canPlayLocal) localVideos.forEach(path -> videos.add(VideoSource.local(path)));
            bundled.forEach(clip -> videos.add(VideoSource.embedded(clip)));

            if (videos.isEmpty()) {
                lastError = "В ресурсах мода не найдены встроенные видео.";
                return false;
            }
            if (mode == FeedMode.TIKTOK && PhoneClientState.get().views() >= 40) {
                lastError = "Лента больше не радует. Проверьте сообщения OCTOPUS.";
                return false;
            }

            generation++;
            int run = generation;
            active = true;
            skipRequested = false;
            paused = false;
            likeFlashTicks = 0;
            lastError = "";
            status = "Запуск видео…";
            audioNotice = "";
            currentTitle = "";
            currentIndex = 0;
            totalVideos = videos.size();
            initialViews = Math.max(0, PhoneClientState.get().views());
            completedCount = 0;
            activeElapsedMs = 0;
            currentDurationMs = 0;
            videoAudio.setPaused(false);
            videoAudio.setMuted(muted);
            clearLatestFrame();

            PhoneNetwork.send(mode == FeedMode.TIKTOK ? "tiktok" : "youtube", "");
            List<VideoSource> playlist = List.copyOf(videos);
            Thread worker = new Thread(() -> playPlaylist(run, playlist),
                mode == FeedMode.TIKTOK ? "DFcraft-tiktok-video" : "DFcraft-youtube-video");
            worker.setDaemon(true);
            worker.start();
            return true;
        }

        public void togglePause() {
            if (!active) return;
            paused = !paused;
            videoAudio.setPaused(paused);
            if (mode == FeedMode.YOUTUBE && Minecraft.getInstance().player != null) {
                PhoneNetwork.send(paused ? "youtube_pause" : "youtube_resume", "");
            }
        }

        public void toggleMute() {
            muted = !muted;
            videoAudio.setMuted(muted);
        }

        public void like() {
            if (!active || mode != FeedMode.TIKTOK) return;
            likeFlashTicks = 24;
            if (Minecraft.getInstance().player != null && Minecraft.getInstance().level != null) {
                PhoneNetwork.send("tiktok_like", "");
            }
        }

        public void skip() {
            if (!active) return;
            paused = false;
            videoAudio.setPaused(false);
            skipRequested = true;
            CLIP_SEQUENCE.incrementAndGet();
            status = "Переключение…";
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.level != null)
                PhoneNetwork.send(mode == FeedMode.TIKTOK ? "tiktok_video_abort" : "youtube_video_abort", "");
            stopCurrentProcesses();
            stopCurrentAudio();
        }

        public void close() {
            if (!active) return;
            active = false;
            paused = false;
            generation++;
            CLIP_SEQUENCE.incrementAndGet();
            skipRequested = false;
            status = "";
            audioNotice = "";
            currentTitle = "";
            clearLatestFrame();
            stopCurrentProcesses();
            stopCurrentAudio();
            releaseTexture();
            if (Minecraft.getInstance().player != null && Minecraft.getInstance().level != null)
                PhoneNetwork.send(mode == FeedMode.TIKTOK ? "tiktok_video_stop" : "youtube_video_stop", "");
        }

        /** A DynamicTexture holds a GL texture and a NativeImage: both must be freed when the feed ends. */
        private void releaseTexture() {
            DynamicTexture current = texture;
            texture = null;
            textureImage = null;
            uploadedSequence = -1L;
            if (current == null) return;
            Minecraft.getInstance().execute(() -> {
                Minecraft.getInstance().getTextureManager().release(textureId);
                current.close();
            });
        }

        private List<Path> findVideos(Path folder) throws IOException {
            try (Stream<Path> paths = Files.walk(folder)) {
                return paths.filter(VideoFeed::isVideoFile)
                    .sorted(Comparator.comparing(path -> path.toString().toLowerCase(Locale.ROOT)))
                    .toList();
            }
        }

        private boolean isCurrent(int run) { return active && generation == run; }
        private boolean isCurrentClip(int run, long clip) { return isCurrent(run) && CLIP_SEQUENCE.get() == clip; }
        private String videoAction(String tikTokAction, String youtubeAction) {
            return mode == FeedMode.TIKTOK ? tikTokAction : youtubeAction;
        }

        private void playPlaylist(int run, List<VideoSource> videos) {
            // Обе ленты идут по порядку index.json: серия «часть 01/12 … 12/12» должна начинаться с первой части.
            int index = 0;
            int failedInARow = 0;
            String terminalMessage = "";
            try {
                while (isCurrent(run) && (mode == FeedMode.YOUTUBE || initialViews + completedCount < 40)) {
                    index = Math.floorMod(index, videos.size());
                    currentIndex = index;
                    VideoSource source = videos.get(index);
                    currentTitle = source.title();
                    activeElapsedMs = 0;
                    long clipDuration;
                    clearLatestFrame();
                    audioNotice = "";
                    skipRequested = false;

                    ClipResult result;
                    long clipTokenBefore = CLIP_SEQUENCE.get();
                    if (source.isBundled()) {
                        BundledVideos.Clip clip = source.bundled();
                        clipDuration = clip.durationMs();
                        currentDurationMs = clipDuration;
                        status = "Загрузка встроенного видео…";
                        result = playBundledClip(run, clip);
                    } else {
                        stopCurrentAudio();
                        status = "Проверка локального видео…";
                        ProbeInfo probe = probe(run, source.localFile());
                        if (!isCurrent(run)) break;
                        if (skipRequested) {
                            index = (index + 1) % videos.size();
                            continue;
                        }
                        if (probe == null) {
                            failedInARow++;
                            status = "Не удалось открыть · следующий ролик";
                            if (failedInARow >= videos.size()) {
                                terminalMessage = "Не удалось открыть локальные ролики.";
                                break;
                            }
                            index = (index + 1) % videos.size();
                            continue;
                        }
                        clipDuration = probe.durationMs();
                        currentDurationMs = clipDuration;
                        status = probe.hasAudio() ? "Загрузка видео и звука…" : "Загрузка видео…";
                        result = playClip(run, source.localFile(), probe);
                    }

                    long clipToken = CLIP_SEQUENCE.get();
                    if (result == ClipResult.STOPPED) break;
                    if (result == ClipResult.SKIPPED) {
                        stopAudioForClip(run, clipToken);
                        sendAction(run, videoAction("tiktok_video_abort", "youtube_video_abort"), "");
                        failedInARow = 0;
                        index = (index + 1) % videos.size();
                        continue;
                    }
                    if (result == ClipResult.FAILED) {
                        stopAudioForClip(run, clipToken);
                        sendAction(run, videoAction("tiktok_video_abort", "youtube_video_abort"), "");
                        failedInARow++;
                        status = "Ошибка декодирования · следующий ролик";
                        if (failedInARow >= videos.size() + 2) {
                            terminalMessage = "Не удалось воспроизвести видео.";
                            break;
                        }
                        index = (index + 1) % videos.size();
                        continue;
                    }

                    long rewardDuration = Math.max(MIN_REWARD_DURATION_MS, clipDuration);
                    if (!waitUntilComplete(run, rewardDuration)) {
                        if (!isCurrent(run)) break;
                        if (skipRequested) {
                            stopAudioForClip(run, clipToken);
                            sendAction(run, videoAction("tiktok_video_abort", "youtube_video_abort"), "");
                            failedInARow = 0;
                            index = (index + 1) % videos.size();
                            continue;
                        }
                        break;
                    }
                    if (!isCurrent(run) || skipRequested) break;

                    stopAudioForClip(run, clipToken);
                    sendAction(run, videoAction("tiktok_video_complete", "youtube_video_complete"), "");
                    Thread.sleep(60L);
                    completedCount++;
                    failedInARow = 0;
                    if (mode == FeedMode.TIKTOK && initialViews + completedCount >= 40) {
                        status = "Лимит просмотров достигнут.";
                        break;
                    }
                    index = (index + 1) % videos.size();
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            } catch (Exception exception) {
                terminalMessage = "Ошибка видеоленты.";
            } finally {
                stopCurrentProcesses();
                stopCurrentAudio();
                if (generation == run) {
                    if (!terminalMessage.isBlank()) scheduleClose(run, terminalMessage);
                    else if (mode == FeedMode.TIKTOK && initialViews + completedCount >= 40) scheduleClose(run, "");
                }
            }
        }

        private ClipResult playBundledClip(int run, BundledVideos.Clip clip) throws IOException, InterruptedException {
            stopCurrentProcesses();
            long clipToken = CLIP_SEQUENCE.incrementAndGet();
            byte[] frame = acquireFrame();
            int decodedFrames = 0;
            long lastStepMs = System.currentTimeMillis();
            long frameAccumNs = 0L;
            try (ZipInputStream archive = BundledVideos.openFrames(clip)) {
                while (decodedFrames < clip.frameCount()) {
                    if (!isCurrentClip(run, clipToken) || skipRequested)
                        return skipRequested ? ClipResult.SKIPPED : ClipResult.STOPPED;

                    while (paused && isCurrentClip(run, clipToken) && !skipRequested) {
                        Thread.sleep(40L);
                        lastStepMs = System.currentTimeMillis();
                    }
                    if (!isCurrentClip(run, clipToken) || skipRequested)
                        return skipRequested ? ClipResult.SKIPPED : ClipResult.STOPPED;

                    if (!BundledVideos.readNextFrame(archive, frame)) {
                        return decodedFrames > 0 ? ClipResult.COMPLETED : ClipResult.FAILED;
                    }

                    if (decodedFrames > 0) {
                        long frameIntervalNs = Math.round(1_000_000_000.0 / clip.fps() / DiAftermath.playbackSpeed());
                        frameAccumNs += frameIntervalNs;
                        long targetSleepMs = frameAccumNs / 1_000_000L;
                        if (targetSleepMs > 0) {
                            long slept = 0;
                            while (slept < targetSleepMs && isCurrentClip(run, clipToken) && !skipRequested) {
                                while (paused && isCurrentClip(run, clipToken) && !skipRequested) {
                                    Thread.sleep(40L);
                                    lastStepMs = System.currentTimeMillis();
                                }
                                long chunk = Math.min(25L, targetSleepMs - slept);
                                Thread.sleep(chunk);
                                slept += chunk;
                            }
                            frameAccumNs -= targetSleepMs * 1_000_000L;
                        }
                    }

                    long now = System.currentTimeMillis();
                    if (decodedFrames > 0 && !paused) activeElapsedMs += Math.max(0L, now - lastStepMs);
                    lastStepMs = now;

                    boolean published = publishFrame(run, frame);
                    frame = null;
                    if (!published) return ClipResult.STOPPED;
                    if (decodedFrames == 0) {
                        startAudioOnClientThread(run, clipToken, clip);
                        activeElapsedMs = 0;
                        currentDurationMs = clip.durationMs();
                        status = "Сейчас играет";
                        lastStepMs = System.currentTimeMillis();
                        sendAction(run, videoAction("tiktok_video_begin", "youtube_video_begin"),
                            Long.toString(Math.max(MIN_REWARD_DURATION_MS, clip.durationMs())));
                    }
                    decodedFrames++;
                    if (decodedFrames < clip.frameCount()) frame = acquireFrame();
                }
            } finally {
                if (frame != null) recycleFrame(frame);
            }
            if (!isCurrent(run)) return ClipResult.STOPPED;
            return skipRequested ? ClipResult.SKIPPED : ClipResult.COMPLETED;
        }

        private byte[] acquireFrame() {
            synchronized (FRAME_LOCK) {
                byte[] frame = FRAME_POOL.pollFirst();
                return frame == null ? new byte[FRAME_BYTES] : frame;
            }
        }

        private void startAudioOnClientThread(int run, long clipToken, BundledVideos.Clip clip) {
            Minecraft.getInstance().execute(() -> {
                if (!isCurrentClip(run, clipToken) || skipRequested) return;
                videoAudio.setMuted(muted);
                videoAudio.setPaused(paused);
                if (!videoAudio.start(clip, clipToken)) audioNotice = "Звук недоступен";
            });
        }

        private void stopAudioForClip(int run, long clipToken) {
            Minecraft.getInstance().execute(() -> {
                if (generation == run) videoAudio.stopIfToken(clipToken);
            });
        }

        private void stopCurrentAudio() {
            Minecraft.getInstance().execute(videoAudio::stop);
        }

        private boolean waitUntilComplete(int run, long durationMs) throws InterruptedException {
            long last = System.currentTimeMillis();
            while (isCurrent(run) && !skipRequested) {
                long now = System.currentTimeMillis();
                if (!paused) activeElapsedMs += Math.max(0L, now - last);
                last = now;
                if (activeElapsedMs >= durationMs) return true;
                Thread.sleep(40L);
            }
            return false;
        }

        private ProbeInfo probe(int run, Path file) throws IOException, InterruptedException {
            if (!isCurrent(run) || skipRequested) return null;
            if (ffprobeAvailable) {
                try {
                    ProbeInfo info = probeWithFfprobe(run, file);
                    if (info != null || !isCurrent(run) || skipRequested) return info;
                } catch (IOException exception) {
                    ffprobeAvailable = false;
                }
            }
            return probeWithFfmpeg(run, file);
        }

        private ProbeInfo probeWithFfprobe(int run, Path file) throws IOException, InterruptedException {
            Process process = new ProcessBuilder(MediaTools.executable("ffprobe"), "-v", "error",
                "-show_entries", "format=duration:stream=codec_type,duration",
                "-of", "default=noprint_wrappers=0:nokey=0", file.toString())
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
            synchronized (PROCESS_LOCK) {
                if (!isCurrent(run) || skipRequested) {
                    process.destroyForcibly();
                    return null;
                }
                probeProcess = process;
            }
            try {
                if (!process.waitFor(20, TimeUnit.SECONDS)) {
                    process.destroyForcibly();
                    return null;
                }
                byte[] output = process.getInputStream().readNBytes(16_384);
                if (process.exitValue() != 0) return null;

                String section = "";
                boolean currentVideo = false, hasVideo = false, hasAudio = false;
                long currentStreamDurationMs = 0, videoDurationMs = 0, formatDurationMs = 0;
                for (String line : new String(output, StandardCharsets.UTF_8).split("\\R")) {
                    if (line.equals("[STREAM]")) { section = "stream"; currentVideo = false; currentStreamDurationMs = 0; continue; }
                    if (line.equals("[/STREAM]")) { section = ""; currentVideo = false; continue; }
                    if (line.equals("[FORMAT]")) { section = "format"; continue; }
                    if (line.equals("[/FORMAT]")) { section = ""; continue; }
                    if (line.equals("codec_type=video")) {
                        currentVideo = true; hasVideo = true;
                        if (videoDurationMs == 0) videoDurationMs = currentStreamDurationMs;
                    } else if (line.equals("codec_type=audio")) hasAudio = true;
                    else if (line.startsWith("duration=")) {
                        try {
                            double seconds = Double.parseDouble(line.substring("duration=".length()));
                            if (Double.isFinite(seconds) && seconds > 0) {
                                long duration = Math.round(seconds * 1000.0);
                                if (section.equals("stream")) {
                                    currentStreamDurationMs = duration;
                                    if (currentVideo && videoDurationMs == 0) videoDurationMs = duration;
                                } else if (section.equals("format") && formatDurationMs == 0) {
                                    formatDurationMs = duration;
                                }
                            }
                        } catch (NumberFormatException ignored) { }
                    }
                }
                long durationMs = videoDurationMs > 0 ? videoDurationMs : formatDurationMs;
                if (!hasVideo || durationMs < 1 || durationMs > MAX_REWARD_DURATION_MS) return null;
                return new ProbeInfo(durationMs, hasAudio);
            } finally {
                clearProbeReference(process);
                closeProcess(process);
            }
        }

        private ProbeInfo probeWithFfmpeg(int run, Path file) throws IOException, InterruptedException {
            Process process = new ProcessBuilder(MediaTools.executable("ffmpeg"), "-nostdin", "-hide_banner",
                "-i", file.toString()).redirectErrorStream(true).start();
            synchronized (PROCESS_LOCK) {
                if (!isCurrent(run) || skipRequested) {
                    process.destroyForcibly();
                    return null;
                }
                probeProcess = process;
            }

            ByteArrayOutputStream captured = new ByteArrayOutputStream();
            Thread outputReader = new Thread(() -> {
                byte[] buffer = new byte[4096];
                try (InputStream stream = process.getInputStream()) {
                    int count;
                    while ((count = stream.read(buffer)) >= 0) {
                        int remaining = MAX_FFMPEG_PROBE_OUTPUT_BYTES - captured.size();
                        if (remaining > 0) captured.write(buffer, 0, Math.min(count, remaining));
                    }
                } catch (IOException ignored) { }
            }, "DFcraft-video-probe-output");
            outputReader.setDaemon(true);
            try {
                outputReader.start();
                if (!process.waitFor(20, TimeUnit.SECONDS)) {
                    process.destroyForcibly();
                    return null;
                }
                outputReader.join(1_000L);
                if (outputReader.isAlive() || !isCurrent(run) || skipRequested) return null;

                String output = captured.toString(StandardCharsets.UTF_8);
                Matcher duration = FFMPEG_DURATION.matcher(output);
                if (!duration.find() || !FFMPEG_VIDEO_STREAM.matcher(output).find()) return null;
                double totalSeconds;
                try {
                    totalSeconds = Double.parseDouble(duration.group(1)) * 3_600.0 +
                        Integer.parseInt(duration.group(2)) * 60.0 + Double.parseDouble(duration.group(3));
                } catch (NumberFormatException exception) {
                    return null;
                }
                if (!Double.isFinite(totalSeconds) || totalSeconds <= 0.0 ||
                    totalSeconds * 1_000.0 > MAX_REWARD_DURATION_MS) return null;
                return new ProbeInfo(Math.round(totalSeconds * 1_000.0),
                    FFMPEG_AUDIO_STREAM.matcher(output).find());
            } finally {
                clearProbeReference(process);
                closeProcess(process);
                if (outputReader.isAlive()) outputReader.join(250L);
            }
        }

        private ClipResult playClip(int run, Path file, ProbeInfo probe) throws IOException, InterruptedException {
            Process video = null, audio = null;
            Thread audioThread = null;
            long clip = CLIP_SEQUENCE.incrementAndGet();
            try {
                List<String> videoCommand = List.of(MediaTools.executable("ffmpeg"), "-nostdin", "-hide_banner", "-loglevel", "error",
                    "-re", "-i", file.toString(), "-map", "0:v:0", "-an", "-sn", "-dn", "-vf",
                    "fps=" + VIDEO_FPS + ",scale=" + FRAME_WIDTH + ":" + FRAME_HEIGHT +
                        ":force_original_aspect_ratio=decrease,pad=" + FRAME_WIDTH + ":" + FRAME_HEIGHT +
                        ":(ow-iw)/2:(oh-ih)/2,format=rgba",
                    "-f", "rawvideo", "-pix_fmt", "rgba", "pipe:1");
                video = new ProcessBuilder(videoCommand).redirectError(ProcessBuilder.Redirect.DISCARD).start();
                if (!attachProcess(run, video, true)) return skipRequested ? ClipResult.SKIPPED : ClipResult.STOPPED;

                if (probe.hasAudio()) {
                    List<String> audioCommand = List.of(MediaTools.executable("ffmpeg"), "-nostdin", "-hide_banner", "-loglevel", "error",
                        "-re", "-i", file.toString(), "-map", "0:a:0", "-vn", "-sn", "-dn", "-ac", "2", "-ar", "44100",
                        "-c:a", "pcm_s16le", "-f", "s16le", "pipe:1");
                    try {
                        audio = new ProcessBuilder(audioCommand).redirectError(ProcessBuilder.Redirect.DISCARD).start();
                        if (attachProcess(run, audio, false)) {
                            Process audioProcessForThread = audio;
                            audioThread = new Thread(() -> streamAudio(run, clip, audioProcessForThread), "DFcraft-video-audio");
                            audioThread.setDaemon(true);
                            audioThread.start();
                        } else {
                            audio = null;
                        }
                    } catch (IOException exception) {
                        audioNotice = "Звук недоступен";
                    }
                }

                byte[] frame = readFrame(video.getInputStream());
                if (frame == null) {
                    int exitCode = waitForProcess(video, 3);
                    return isCurrent(run) && !skipRequested && exitCode == 0 ? ClipResult.FAILED :
                        skipRequested ? ClipResult.SKIPPED : ClipResult.STOPPED;
                }
                if (skipRequested) { recycleFrame(frame); return ClipResult.SKIPPED; }
                if (!isCurrent(run)) { recycleFrame(frame); return ClipResult.STOPPED; }
                if (!publishFrame(run, frame)) return ClipResult.STOPPED;
                activeElapsedMs = 0;
                currentDurationMs = probe.durationMs();
                status = "Сейчас играет";
                long serverDuration = Math.max(MIN_REWARD_DURATION_MS, probe.durationMs());
                sendAction(run, videoAction("tiktok_video_begin", "youtube_video_begin"), Long.toString(serverDuration));
                long lastStepMs = System.currentTimeMillis();

                while (isCurrent(run) && !skipRequested) {
                    while (paused && isCurrent(run) && !skipRequested) {
                        Thread.sleep(40L);
                        lastStepMs = System.currentTimeMillis();
                    }
                    frame = readFrame(video.getInputStream());
                    if (frame == null) break;
                    long frameDelay = DiAftermath.frameDelayMillis();
                    if (frameDelay > 0) Thread.sleep(frameDelay);
                    long now = System.currentTimeMillis();
                    activeElapsedMs += Math.max(0L, now - lastStepMs);
                    lastStepMs = now;
                    if (!publishFrame(run, frame)) return ClipResult.STOPPED;
                }
                if (!isCurrent(run)) return ClipResult.STOPPED;
                if (skipRequested) return ClipResult.SKIPPED;

                int exitCode = waitForProcess(video, 3);
                if (audio != null && audioThread != null) {
                    audioThread.join(2_000);
                    if (audioThread.isAlive()) {
                        audio.destroyForcibly();
                        SourceDataLine line = audioLine;
                        if (line != null) closeLine(line);
                        audioThread.join(500);
                    }
                }
                return exitCode == 0 ? ClipResult.COMPLETED : ClipResult.FAILED;
            } catch (IOException exception) {
                if (skipRequested) return ClipResult.SKIPPED;
                return isCurrent(run) ? ClipResult.FAILED : ClipResult.STOPPED;
            } finally {
                closeProcess(video);
                closeProcess(audio);
                clearProcessReference(video, true);
                clearProcessReference(audio, false);
                SourceDataLine line = audioLine;
                if (line != null && (!isCurrent(run) || skipRequested)) closeLine(line);
                if (audioThread != null && audioThread != Thread.currentThread()) audioThread.join(250);
            }
        }

        private byte[] readFrame(InputStream input) throws IOException {
            byte[] frame = acquireFrame();
            int offset = 0;
            try {
                while (offset < frame.length) {
                    int count = input.read(frame, offset, frame.length - offset);
                    if (count < 0) {
                        recycleFrame(frame);
                        return null;
                    }
                    offset += count;
                }
                return frame;
            } catch (IOException exception) {
                recycleFrame(frame);
                throw exception;
            }
        }

        private boolean publishFrame(int run, byte[] frame) {
            synchronized (FRAME_LOCK) {
                if (!isCurrent(run)) {
                    recycleFrameLocked(frame);
                    return false;
                }
                byte[] previous = latestFrame;
                latestFrame = frame;
                if (previous != null && previous != frame) recycleFrameLocked(previous);
                FRAME_SEQUENCE.incrementAndGet();
                return true;
            }
        }

        private void recycleFrame(byte[] frame) { synchronized (FRAME_LOCK) { recycleFrameLocked(frame); } }
        private void recycleFrameLocked(byte[] frame) {
            if (frame != null && frame != latestFrame && FRAME_POOL.size() < 3) FRAME_POOL.addLast(frame);
        }
        private void clearLatestFrame() {
            synchronized (FRAME_LOCK) {
                byte[] previous = latestFrame;
                latestFrame = null;
                recycleFrameLocked(previous);
            }
        }

        private boolean attachProcess(int run, Process process, boolean video) {
            synchronized (PROCESS_LOCK) {
                if (!isCurrent(run) || skipRequested) { process.destroyForcibly(); return false; }
                if (video) videoProcess = process; else audioProcess = process;
                return true;
            }
        }

        private int waitForProcess(Process process, int seconds) throws InterruptedException {
            if (process.waitFor(seconds, TimeUnit.SECONDS)) return process.exitValue();
            process.destroyForcibly();
            process.waitFor(1, TimeUnit.SECONDS);
            return -1;
        }

        private void streamAudio(int run, long clip, Process process) {
            SourceDataLine line = null;
            try {
                AudioFormat format = new AudioFormat(44_100, 16, 2, true, false);
                DataLine.Info info = new DataLine.Info(SourceDataLine.class, format);
                line = (SourceDataLine) AudioSystem.getLine(info);
                line.open(format, 44_100 * 2 * 2 / 5);
                synchronized (PROCESS_LOCK) {
                    if (!isCurrentClip(run, clip) || skipRequested || process != audioProcess) {
                        closeLine(line);
                        return;
                    }
                    audioLine = line;
                }
                line.start();
                byte[] buffer = new byte[16_384];
                byte[] stretchedBuffer = new byte[buffer.length * 2];
                try (InputStream input = process.getInputStream()) {
                    int pending = 0, count;
                    while (isCurrentClip(run, clip) && !skipRequested &&
                        (count = input.read(buffer, pending, buffer.length - pending)) >= 0) {
                        if (paused || muted) continue;
                        int total = pending + count;
                        int aligned = total - total % 4;
                        boolean slow = DiAftermath.active();
                        byte[] output = slow ? stretchedBuffer : buffer;
                        int outputLength = slow
                            ? DiAftermath.transformPcm16Stereo(buffer, aligned, stretchedBuffer) : aligned;
                        int offset = 0;
                        while (offset < outputLength && isCurrentClip(run, clip) && !skipRequested) {
                            int written = line.write(output, offset, outputLength - offset);
                            if (written <= 0) break;
                            offset += written;
                        }
                        pending = total - aligned;
                        if (pending > 0) System.arraycopy(buffer, aligned, buffer, 0, pending);
                    }
                }
                if (isCurrentClip(run, clip) && !skipRequested) line.drain();
            } catch (Exception exception) {
                if (isCurrentClip(run, clip) && !skipRequested) audioNotice = "Звук недоступен";
                process.destroyForcibly();
            } finally {
                if (line != null) closeLine(line);
                synchronized (PROCESS_LOCK) { if (audioLine == line) audioLine = null; }
            }
        }

        private void sendAction(int run, String action, String text) {
            Minecraft.getInstance().execute(() -> {
                if (isCurrent(run) && !skipRequested) PhoneNetwork.send(action, text);
            });
        }

        private void scheduleClose(int run, String notice) {
            Minecraft.getInstance().execute(() -> {
                if (generation != run || !active) return;
                if (!notice.isBlank() && Minecraft.getInstance().player != null)
                    Minecraft.getInstance().player.displayClientMessage(Component.literal(notice), true);
                close();
            });
        }

        private void stopCurrentProcesses() {
            synchronized (PROCESS_LOCK) {
                Process probe = probeProcess, video = videoProcess, audio = audioProcess;
                SourceDataLine line = audioLine;
                probeProcess = null; videoProcess = null; audioProcess = null; audioLine = null;
                closeProcess(probe); closeProcess(video); closeProcess(audio);
                if (line != null) closeLine(line);
            }
        }

        private void closeProcess(Process process) {
            if (process == null) return;
            if (process.isAlive()) process.destroyForcibly();
            try { process.getInputStream().close(); } catch (IOException ignored) { }
            try { process.getErrorStream().close(); } catch (IOException ignored) { }
            try { process.getOutputStream().close(); } catch (IOException ignored) { }
        }

        private void clearProcessReference(Process process, boolean video) {
            synchronized (PROCESS_LOCK) {
                if (video && videoProcess == process) videoProcess = null;
                if (!video && audioProcess == process) audioProcess = null;
            }
        }

        private void clearProbeReference(Process process) {
            synchronized (PROCESS_LOCK) { if (probeProcess == process) probeProcess = null; }
        }

        private void closeLine(SourceDataLine line) {
            try { line.stop(); } catch (Exception ignored) { }
            try { line.flush(); } catch (Exception ignored) { }
            try { line.close(); } catch (Exception ignored) { }
        }

        private void tickLifecycle() {
            videoAudio.tick();
            if (likeFlashTicks > 0) likeFlashTicks--;
            Minecraft mc = Minecraft.getInstance();
            if (!active) return;
            if (mc.player == null || mc.level == null) { close(); return; }
            ResourceLocation dimension = mc.level.dimension().location();
            if (NAZAR_ARENA.equals(dimension) || GREY_PIT.equals(dimension) || LEGACY_GREY_WORLD.equals(dimension)) {
                close();
                return;
            }
            boolean hasPhone = mc.player.getInventory().items.stream().anyMatch(stack -> stack.is(DFcraft.PHONE.get())) ||
                mc.player.getOffhandItem().is(DFcraft.PHONE.get()) ||
                mc.player.containerMenu.getCarried().is(DFcraft.PHONE.get());
            if (!hasPhone || (mode == FeedMode.TIKTOK && PhoneClientState.get().views() >= 40)) close();
        }

        public void render(GuiGraphics graphics) {
            if (!active) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return;

            updateTexture(mc);
            int screenWidth = mc.getWindow().getGuiScaledWidth();
            int screenHeight = mc.getWindow().getGuiScaledHeight();
            // TikTok is vertical (9:16): bundled clips are pillarboxed into 640x360, so crop the centre strip.
            boolean portrait = mode == FeedMode.TIKTOK;
            int width;
            int videoWidth;
            int videoHeight;
            if (portrait) {
                videoHeight = Math.max(96, Math.min(280, screenHeight - HEADER_HEIGHT - FOOTER_HEIGHT - 24));
                videoWidth = videoHeight * 9 / 16;
                width = Math.max(videoWidth + 4, 150);
            } else {
                width = Math.max(1, Math.min(FEED_WIDTH, screenWidth - 16));
                videoWidth = Math.max(1, width - 4);
                videoHeight = videoWidth * 9 / 16;
            }
            int height = videoHeight + HEADER_HEIGHT + FOOTER_HEIGHT;
            int x = mode == FeedMode.YOUTUBE ? 8 : Math.max(4, screenWidth - width - 8);
            int y = mode == FeedMode.YOUTUBE ? 8 : Math.max(4, screenHeight - height - 8);
            overlayX = x; overlayY = y; overlayWidth = width; overlayHeight = height;

            int borderCol = mode == FeedMode.TIKTOK ? 0xffff4f9a : 0xffff4848;
            graphics.fill(x - 2, y - 2, x + width + 2, y + height + 2, borderCol);
            graphics.fill(x, y, x + width, y + height, 0xf00b1020);
            graphics.fill(x + 1, y + 1, x + width - 1, y + HEADER_HEIGHT, 0xff17152b);

            String appTag = mode == FeedMode.TIKTOK ? "TikTok · " : "YouTube · ";
            String title = currentTitle.isBlank() ? appTag + "..." : fitText(mc, appTag + currentTitle, width - 82);
            graphics.drawString(mc.font, title, x + 7, y + 6, 0xfff7eaff, true);
            String count = totalVideos <= 0 ? "" : (currentIndex + 1) + "/" + totalVideos;
            int countWidth = mc.font.width(count);
            graphics.drawString(mc.font, count, x + width - 30 - countWidth, y + 6, 0xffa8e9ea, true);

            closeX = x + width - 19;
            closeY = y + 3;
            graphics.fill(closeX - 1, closeY - 1, closeX + 14, closeY + 14, 0xff59304e);
            graphics.drawCenteredString(mc.font, "×", closeX + 6, closeY + 2, 0xffffffff);

            int videoX = portrait ? x + (width - videoWidth) / 2 : x + 2;
            int videoY = y + HEADER_HEIGHT;
            if (texture != null && latestFrame != null) {
                if (portrait) {
                    int cropWidth = FRAME_HEIGHT * 9 / 16;
                    graphics.blit(textureId, videoX, videoY, videoWidth, videoHeight,
                        (float) ((FRAME_WIDTH - cropWidth) / 2), 0.0f, cropWidth, FRAME_HEIGHT, FRAME_WIDTH, FRAME_HEIGHT);
                } else {
                    graphics.blit(textureId, videoX, videoY, videoWidth, videoHeight,
                        0.0f, 0.0f, FRAME_WIDTH, FRAME_HEIGHT, FRAME_WIDTH, FRAME_HEIGHT);
                }
            } else {
                graphics.fill(videoX, videoY, videoX + videoWidth, videoY + videoHeight, 0xff080b14);
                graphics.drawCenteredString(mc.font, status.isBlank() ? "Подготовка видео…" : status,
                    videoX + videoWidth / 2, videoY + videoHeight / 2 - 4, 0xffd9d3ea);
            }
            if (paused) {
                graphics.fill(videoX, videoY, videoX + videoWidth, videoY + videoHeight, 0x66000000);
                graphics.drawCenteredString(mc.font, "ПАУЗА", videoX + videoWidth / 2, videoY + videoHeight / 2 - 4, 0xffffffff);
            }
            if (likeFlashTicks > 0) {
                graphics.drawCenteredString(mc.font, "♥ ЛАЙК!", videoX + videoWidth - 36,
                    videoY + 10 - (24 - likeFlashTicks) / 2, 0xffff559b);
            }

            int footerY = videoY + videoHeight;
            graphics.fill(x + 1, footerY, x + width - 1, footerY + FOOTER_HEIGHT - 1, 0xff11172a);
            int progressX = x + 7;
            int progressY = footerY + 4;
            int progressWidth = width - 14;
            graphics.fill(progressX, progressY, progressX + progressWidth, progressY + 3, 0xff34364a);
            float progress = currentDurationMs <= 0 ? 0f : Math.clamp(activeElapsedMs / (float) currentDurationMs, 0f, 1f);
            graphics.fill(progressX, progressY, progressX + Math.round(progressWidth * progress), progressY + 3, borderCol);

            String controls = mode == FeedMode.TIKTOK
                ? "V стоп · B след. · ♥ " + PhoneClientState.get().tiktokLikes()
                : "V стоп · B след.";
            String footer = audioNotice.isBlank() ? controls : audioNotice;
            graphics.drawString(mc.font, fitText(mc, footer, width - 96), x + 7, footerY + 12, 0xffced6ed, false);

            int btnY = footerY + 9;
            skipX = x + width - 25; skipY = btnY;
            graphics.fill(skipX, skipY, skipX + 19, skipY + 14, 0xff254b58);
            graphics.drawCenteredString(mc.font, "»", skipX + 10, skipY + 3, 0xffffffff);

            pauseX = x + width - 48; pauseY = btnY;
            graphics.fill(pauseX, pauseY, pauseX + 19, pauseY + 14, paused ? 0xff496630 : 0xff2a2f4a);
            graphics.drawCenteredString(mc.font, paused ? "▶" : "‖", pauseX + 10, pauseY + 3, 0xffffffff);

            muteX = x + width - 71; muteY = btnY;
            graphics.fill(muteX, muteY, muteX + 19, muteY + 14, muted ? 0xff6e2b3e : 0xff2a2f4a);
            graphics.drawCenteredString(mc.font, muted ? "✕" : "♪", muteX + 10, muteY + 3, 0xffffffff);

            if (mode == FeedMode.TIKTOK) {
                likeX = x + width - 94; likeY = btnY;
                graphics.fill(likeX, likeY, likeX + 19, likeY + 14, 0xff6a2448);
                graphics.drawCenteredString(mc.font, "♥", likeX + 10, likeY + 3, 0xffff7ab8);
            } else {
                likeX = -100; likeY = -100;
            }
        }

        private String fitText(Minecraft mc, String text, int maxWidth) {
            if (maxWidth <= 0) return "";
            String result = text;
            while (!result.isEmpty() && mc.font.width(result) > maxWidth)
                result = result.substring(0, result.length() - 1);
            return result.equals(text) ? result : result.isEmpty() ? "" : result.substring(0, Math.max(0, result.length() - 1)) + "…";
        }

        private void updateTexture(Minecraft mc) {
            try {
                synchronized (FRAME_LOCK) {
                    byte[] frame = latestFrame;
                    long sequence = FRAME_SEQUENCE.get();
                    if (frame == null || sequence == uploadedSequence) return;
                    if (texture == null) {
                        textureImage = new NativeImage(NativeImage.Format.RGBA, FRAME_WIDTH, FRAME_HEIGHT, false);
                        texture = new DynamicTexture(textureImage);
                        mc.getTextureManager().register(textureId, texture);
                    }
                    copyRgbaFrame(frame, textureImage);
                    texture.upload();
                    uploadedSequence = sequence;
                }
            } catch (RuntimeException exception) {
                status = "Не удалось обновить текстуру видео";
            }
        }

        private static void copyRgbaFrame(byte[] frame, NativeImage image) {
            int offset = 0;
            for (int y = 0; y < FRAME_HEIGHT; y++) {
                for (int x = 0; x < FRAME_WIDTH; x++) {
                    int red = frame[offset++] & 0xff;
                    int green = frame[offset++] & 0xff;
                    int blue = frame[offset++] & 0xff;
                    int alpha = frame[offset++] & 0xff;
                    image.setPixelRGBA(x, y, alpha << 24 | blue << 16 | green << 8 | red);
                }
            }
        }

        private void mouse(InputEvent.MouseButton.Pre event) {
            if (!active) return;
            Minecraft mc = Minecraft.getInstance();
            int screenWidth = mc.getWindow().getGuiScaledWidth();
            int screenHeight = mc.getWindow().getGuiScaledHeight();
            double[] mouseX = new double[1];
            double[] mouseY = new double[1];
            GLFW.glfwGetCursorPos(mc.getWindow().getWindow(), mouseX, mouseY);
            int x = (int) (mouseX[0] * screenWidth / Math.max(1, mc.getWindow().getWidth()));
            int y = (int) (mouseY[0] * screenHeight / Math.max(1, mc.getWindow().getHeight()));
            if (x < overlayX || x > overlayX + overlayWidth || y < overlayY || y > overlayY + overlayHeight) return;
            event.setCanceled(true);
            if (event.getButton() != GLFW.GLFW_MOUSE_BUTTON_LEFT || event.getAction() != GLFW.GLFW_PRESS) return;
            if (x >= closeX - 1 && x <= closeX + 14 && y >= closeY - 1 && y <= closeY + 14) close();
            else if (x >= skipX && x <= skipX + 19 && y >= skipY && y <= skipY + 14) skip();
            else if (x >= pauseX && x <= pauseX + 19 && y >= pauseY && y <= pauseY + 14) togglePause();
            else if (x >= muteX && x <= muteX + 19 && y >= muteY && y <= muteY + 14) toggleMute();
            else if (mode == FeedMode.TIKTOK && x >= likeX && x <= likeX + 19 && y >= likeY && y <= likeY + 14) like();
        }
    }
}
