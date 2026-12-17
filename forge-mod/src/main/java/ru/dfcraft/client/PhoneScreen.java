package ru.dfcraft.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;
import ru.dfcraft.DFcraft;
import ru.dfcraft.PhoneAppsService;
import ru.dfcraft.PhoneNetwork;
import ru.dfcraft.PhoneVault;

import java.util.List;

/** Sleek modern flagship smartphone UI with glassmorphic tiles, battery, push alerts, math calls, delivery, clicker, skins, and Xaero taxi waypoints. */
public final class PhoneScreen extends Screen {
    private static final ResourceLocation NAZAR_ARENA = ResourceLocation.fromNamespaceAndPath("dfcraft", "nazar_arena");
    private static final ResourceLocation GREY_PIT = ResourceLocation.fromNamespaceAndPath("dfcraft", "grey_pit");
    private static final ResourceLocation LEGACY_GREY_WORLD = ResourceLocation.fromNamespaceAndPath("dfcraft", "grey_world");

    private static final int PHONE_W = 218;
    private static final int PHONE_H = 268;

    private String page = "home";
    private EditBox input;
    private EditBox taxiXField, taxiZField;
    private boolean taxiActiveVisible;
    private boolean spotifyMissing;
    private Button spotifyToggle;
    private boolean statusDismissVisible;
    private boolean stopSpotifyVisible;
    private int lastDotaStage = -1;
    private boolean lastStreamActive;
    private boolean lastMathCallActive;
    private int lastNotifId;
    private int lastBattery = 100;
    private int lastDeliverySec;
    private int lastSkin;
    private String videoError = "";
    private List<XaeroCompat.WaypointEntry> cachedWaypoints = List.of();

    private PhoneScreen() { super(Component.literal("DF Phone OS")); }

    public static void closeForDotaVideo() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof PhoneScreen phone && phone.page.equals("dota")) {
            mc.setScreen(null);
        }
    }

    public static void open() {
        PhoneNetwork.send("sync", "");
        Minecraft.getInstance().setScreen(new PhoneScreen());
    }

    private void go(String next) { page = next; rebuildWidgets(); }
    private void send(String action) { PhoneNetwork.send(action, ""); }

    private static boolean phoneDisabled(Minecraft mc) {
        if (mc.level == null) return false;
        ResourceLocation dimension = mc.level.dimension().location();
        return NAZAR_ARENA.equals(dimension) || GREY_PIT.equals(dimension) || LEGACY_GREY_WORLD.equals(dimension);
    }

    /** Modern glassmorphic rounded-feel app tile / action button with hover lift & icon. */
    private static final class ModernButton extends Button {
        private final int accent;
        private final ResourceLocation icon;
        private final boolean compact;

        ModernButton(String text, int x, int y, int width, int height, int accent, String iconName, boolean compact, Runnable action) {
            super(x, y, width, height, Component.literal(text).withStyle(compact ? ChatFormatting.RESET : ChatFormatting.BOLD),
                b -> action.run(), DEFAULT_NARRATION);
            this.accent = accent;
            this.compact = compact;
            this.icon = iconName == null ? null : ResourceLocation.fromNamespaceAndPath("dfcraft", "textures/gui/apps/" + iconName + ".png");
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            boolean hovered = isHoveredOrFocused();
            int yShift = hovered ? -1 : 0;

            int border = hovered ? 0xffffffff : ((accent & 0x00ffffff) | 0xcc000000);
            int bg = hovered ? 0xd82a3154 : 0xb8131a30;
            g.fill(x + 1, y + yShift, x + w - 1, y + h + yShift, border);
            g.fill(x, y + 1 + yShift, x + w, y + h - 1 + yShift, border);
            g.fill(x + 1, y + 1 + yShift, x + w - 1, y + h - 1 + yShift, bg);
            // Subtle top specular highlight
            g.fill(x + 2, y + 1 + yShift, x + w - 2, y + 2 + yShift, hovered ? 0x55ffffff : 0x26ffffff);
            // Left accent bar for list buttons
            if (!compact && h <= 22) {
                g.fill(x + 1, y + 2 + yShift, x + 4, y + h - 2 + yShift, accent | 0xff000000);
            }

            Minecraft mc = Minecraft.getInstance();
            if (icon != null && h >= 28) {
                int ix = x + (w - 16) / 2;
                int iy = y + 3 + yShift;
                g.blit(icon, ix, iy, 0, 0, 16, 16, 16, 16);
                g.drawCenteredString(mc.font, getMessage(), x + w / 2, y + h - 10 + yShift, active ? 0xfff5f8ff : 0xff778099);
            } else {
                if (icon != null) g.blit(icon, x + 6, y + (h - 14) / 2 + yShift, 0, 0, 14, 14, 14, 14);
                int textX = x + w / 2 + (icon != null ? 7 : 0);
                g.drawCenteredString(mc.font, getMessage(), textX, y + (h - 8) / 2 + yShift, active ? 0xffffffff : 0xff778099);
            }
        }
    }

    private Button appTile(String label, String iconName, int x, int y, int w, int h, int accent, Runnable action) {
        return addRenderableWidget(new ModernButton(label, x, y, w, h, accent, iconName, true, action));
    }

    private Button button(String label, int x, int y, int w, Runnable action) {
        return button(label, x, y, w, 20, action);
    }

    private Button button(String label, int x, int y, int w, int h, Runnable action) {
        int accent = switch (label) {
            case "TikTok", "18+", "ОГРМАГ", "♥ Лайк", "Стоп", "■ Стоп", "Отмена", "Сбросить вызов", "Блок" -> 0xffff579f;
            case "YouTube", "Dota", "Меч", "Стрим", "▶ Начать стрим", "Водка Хаски · 150" -> 0xffff5e5e;
            case "Telegram", "Кирка", "Крипта", "⚡ ТАП", "Ответить" -> 0xff36d7f4;
            case "Плюшки", "Топор", "Лопата", "Магазин →", "Темы" -> 0xffbb78ff;
            case "Spotify", "Включить", "Выключить", "Продолжить", "Пауза", "Продать DFC", "ЗОЖ-набор · 25" -> 0xff1ed760;
            case "Момо такси", "Заказать поездку", "Такси" -> 0xffe23dcb;
            case "OCTOPUS", "Магазин наркоты", "Заказать", "Купить DFC", "Банан VIP · 60" -> 0xff38e7bd;
            default -> 0xff6b8cff;
        };
        return addRenderableWidget(new ModernButton(label, x, y, w, h, accent, null, false, action));
    }

    @Override
    protected void init() {
        int x = width / 2 - PHONE_W / 2;
        int y = height / 2 - PHONE_H / 2;
        var state = PhoneClientState.get();
        var ex = PhoneClientState.extra();
        input = null;
        taxiXField = null;
        taxiZField = null;
        taxiActiveVisible = state.taxiActive();
        spotifyToggle = null;
        statusDismissVisible = statusPanelVisible();
        stopSpotifyVisible = stopSpotifyButtonVisible();
        lastDotaStage = state.dotaStage();
        lastStreamActive = state.streamActive();
        lastMathCallActive = ex.mathCallActive();
        lastNotifId = ex.notifId();
        lastBattery = ex.battery();
        lastDeliverySec = ex.deliverySeconds();
        lastSkin = ex.phoneSkin();

        if (ex.detoxLockSeconds() > 0) {
            button("Закрыть", x + 14, y + 224, 190, 20, () -> Minecraft.getInstance().setScreen(null));
            return;
        }

        if (ex.battery() <= 0) {
            button("Закрыть экран", x + 14, y + 224, 190, 20, () -> Minecraft.getInstance().setScreen(null));
            return;
        }

        // Priority Incoming Math Tutor Call UI
        if (ex.mathCallActive()) {
            button(fitBtn(ex.mathOpt0(), 28), x + 14, y + 126, 190, 20, () -> PhoneNetwork.send("math_answer", "0"));
            button(fitBtn(ex.mathOpt1(), 28), x + 14, y + 149, 190, 20, () -> PhoneNetwork.send("math_answer", "1"));
            button(fitBtn(ex.mathOpt2(), 28), x + 14, y + 172, 190, 20, () -> PhoneNetwork.send("math_answer", "2"));
            button(fitBtn(ex.mathOpt3(), 28), x + 14, y + 195, 190, 20, () -> PhoneNetwork.send("math_answer", "3"));
            button("Сбросить вызов", x + 14, y + 224, 190, 20, () -> PhoneNetwork.send("math_ignore", ""));
            return;
        }

        if (page.equals("home")) {
            int gridTop = ex.notifId() > 0 ? y + 78 : y + 40;
            int colW = 60, rowH = 30, gapX = 5, gapY = 5;
            int c0 = x + 14, c1 = c0 + colW + gapX, c2 = c1 + colW + gapX;

            if (ex.notifId() > 0) {
                button("Ответить", x + 14, y + 58, 62, 16, () -> send("notif_reply"));
                button("Игнор", x + 80, y + 58, 60, 16, () -> send("notif_ignore"));
                button("Блок", x + 144, y + 58, 60, 16, () -> send("notif_block"));
            }

            // Row 1
            appTile("TikTok", "tiktok", c0, gridTop, colW, rowH, 0xffff4f9a, () -> {
                if (!VideoFeed.isTikTokActive()) {
                    if (VideoFeed.start()) Minecraft.getInstance().setScreen(null);
                    else { videoError = VideoFeed.lastError(); rebuildWidgets(); }
                } else go("tiktok");
            });
            appTile("YouTube", "youtube", c1, gridTop, colW, rowH, 0xffff4848, () -> {
                if (!VideoFeed.isYouTubeActive()) {
                    if (VideoFeed.startYouTube()) Minecraft.getInstance().setScreen(null);
                    else { videoError = VideoFeed.lastError(); rebuildWidgets(); }
                } else go("youtube");
            });
            appTile("Telegram", "telegram", c2, gridTop, colW, rowH, 0xff36d7f4, () -> go("tg"));

            // Row 2
            int r2 = gridTop + rowH + gapY;
            appTile("Dota 2", "dota2", c0, r2, colW, rowH, 0xffff5e5e, () -> { send("dota"); go("dota"); });
            appTile("Spotify", "spotify", c1, r2, colW, rowH, 0xff1ed760, () -> { spotifyMissing = false; go("spotify"); });
            appTile("Доставка", "delivery", c2, r2, colW, rowH, 0xffff8833, () -> go("delivery"));

            // Row 3
            int r3 = r2 + rowH + gapY;
            appTile("Кликер", "clicker", c0, r3, colW, rowH, 0xff38b6ff, () -> go("clicker"));
            appTile("Стрим", "stream", c1, r3, colW, rowH, 0xffff3864, () -> go("stream"));
            appTile("Крипта", "crypto", c2, r3, colW, rowH, 0xff2de2e6, () -> go("crypto"));

            // Row 4
            int r4 = r3 + rowH + gapY;
            appTile("Такси", "taxi", c0, r4, colW, rowH, 0xffe23dcb, () -> {
                cachedWaypoints = XaeroCompat.getWaypoints();
                go("taxi");
            });
            appTile("Темы", "skins", c1, r4, colW, rowH, 0xffbb78ff, () -> go("skins"));
            appTile("OCTOPUS", "octopus", c2, r4, colW, rowH, 0xff38e7bd, () -> { send("octopus"); go("octopus"); });

            // Row 5
            int r5 = r4 + rowH + gapY;
            appTile("Плюшки", "perks", c0, r5, colW, rowH, 0xffa77aff, () -> go("perks"));
            appTile("18+", "adult", c1, r5, colW, rowH, 0xffff579f, () -> { send("adult"); go("adult"); });
            appTile("Сейф", "vault", c2, r5, colW, rowH, 0xfff5c542, () -> { send("sync"); go("vault"); });

            var player = Minecraft.getInstance().player;
            boolean showManagement = player != null && player.getGameProfile().getName().equals("wendis") &&
                player.getUUID().toString().equals("ff3ada44-d065-39ef-b22b-bff5504b91e8");
            if (!videoError.isEmpty()) {
                button("×", x + 184, y + 218, 20, () -> { videoError = ""; rebuildWidgets(); });
            } else if (stopSpotifyVisible) {
                appTile("Стоп ♪", "spotify", c2, r5, colW, rowH, 0xffff579f, () -> send("spotify_stop"));
            } else if (showManagement) {
                button("Админ", c2, r5, colW, rowH, () -> go("admin"));
            }
        } else {
            String backLabel = page.equals("taxi") ? "К чату" : page.equals("hype_shop") ? "К крипте" : "◀ Домой";
            String backTarget = page.equals("taxi") ? "group" : page.equals("hype_shop") ? "crypto" : "home";
            button(backLabel, x + 14, y + 232, 92, 19, () -> go(backTarget));
            if (statusDismissVisible)
                button("×", x + 184, y + 178, 20, 18, () -> send("dismiss_status"));

            switch (page) {
                case "delivery" -> {
                    if (ex.deliverySeconds() <= 0) {
                        button("Шаурма · 35 HC", x + 14, y + 66, 92, 20, () -> send("delivery_shawarma"));
                        button("Банан VIP · 60", x + 112, y + 66, 92, 20, () -> send("delivery_banana"));
                        button("ЗОЖ-набор · 25", x + 14, y + 90, 92, 20, () -> send("delivery_healthy"));
                        button("Энергетик · 40", x + 112, y + 90, 92, 20, () -> send("delivery_energy"));
                        button("Пауэрбанк · 80", x + 14, y + 114, 190, 20, () -> send("delivery_powerbank"));
                        button("Водка Хаски · 150", x + 14, y + 138, 190, 20, () -> send("delivery_vodka"));
                    }
                }
                case "clicker" -> {
                    button("🥁 ТАП В РИТМ · 120 BPM", x + 14, y + 96, 190, 34, () -> send("clicker_tap"));
                    button("🛴 Вызвать Самокат · 120 HC", x + 14, y + 134, 190, 20, () -> send("summon_scooter"));
                    button("Сейф →", x + 14, y + 158, 92, 20, () -> go("vault"));
                    button("Темы →", x + 112, y + 158, 92, 20, () -> go("skins"));
                }
                case "vault" -> {
                    var vaultPlayer = Minecraft.getInstance().player;
                    int listed = 0;
                    if (vaultPlayer != null) {
                        var inv = vaultPlayer.getInventory().items;
                        for (int i = 0; i < inv.size() && listed < 5; i++) {
                            net.minecraft.world.item.ItemStack stack = inv.get(i);
                            if (stack.isEmpty()) continue;
                            final int slot = i;
                            String label = fitBtn(stack.getHoverName().getString() + " ×" + stack.getCount(), 24);
                            int by = y + 78 + listed * 24;
                            button(label, x + 14, by, 146, 20,
                                () -> PhoneNetwork.send("vault_deposit", Integer.toString(slot)));
                            button("⇉", x + 164, by, 40, 20,
                                () -> PhoneNetwork.send("vault_deposit_all", Integer.toString(slot)));
                            listed++;
                        }
                    }
                    button("Забрать 20% → дофамин", x + 14, y + 78 + Math.max(1, listed) * 24 + 6, 190, 24,
                        () -> send("vault_withdraw"));
                }
                case "tg" -> {
                    button("📞 Позвонить Даниле", x + 14, y + 78, 190, 22, () -> send("tg_call_danila"));
                    button("📞 Позвонить Карине", x + 14, y + 104, 190, 22, () -> send("tg_call_karina"));
                    button("Чат: Данил и Карина →", x + 14, y + 132, 190, 20, () -> go("group"));
                    button("Чат: OCTOPUS →", x + 14, y + 156, 190, 20, () -> go("octopus"));
                }
                case "skins" -> {
                    int sIdx = Math.floorMod(ex.phoneSkin(), PhoneAppsService.SKIN_NAMES.length);
                    int nextSkin = (sIdx + 1) % PhoneAppsService.SKIN_NAMES.length;
                    boolean skinUnlocked = (ex.unlockedSkinsMask() & (1 << nextSkin)) != 0;
                    String skinBtn = skinUnlocked
                        ? "Тема: " + PhoneAppsService.SKIN_NAMES[nextSkin] + " (Выбрать)"
                        : "Тема: " + PhoneAppsService.SKIN_NAMES[nextSkin] + " · " + PhoneAppsService.SKIN_COSTS[nextSkin] + " HC";
                    button(fitBtn(skinBtn, 30), x + 14, y + 84, 190, 22, () -> send("skin_" + nextSkin));

                    int rIdx = Math.floorMod(ex.ringtone(), PhoneAppsService.RINGTONE_NAMES.length);
                    int nextRing = (rIdx + 1) % PhoneAppsService.RINGTONE_NAMES.length;
                    boolean ringUnlocked = (ex.unlockedRingtonesMask() & (1 << nextRing)) != 0;
                    String ringBtn = ringUnlocked
                        ? "Звонок: " + PhoneAppsService.RINGTONE_NAMES[nextRing] + " (Выбрать)"
                        : "Звонок: " + PhoneAppsService.RINGTONE_NAMES[nextRing] + " · " + PhoneAppsService.RINGTONE_COSTS[nextRing] + " HC";
                    button(fitBtn(ringBtn, 30), x + 14, y + 114, 190, 22, () -> send("ringtone_" + nextRing));

                    button("🛴 Вызвать Самокат · 120 HC", x + 14, y + 148, 190, 22, () -> send("summon_scooter"));
                }
                case "tiktok" -> {
                    button(VideoFeed.isTikTokActive() ? "▶ Свернуть" : "▶ Смотреть", x + 14, y + 82, 92, () -> {
                        if (VideoFeed.start()) Minecraft.getInstance().setScreen(null);
                        else { videoError = VideoFeed.lastError(); go("home"); }
                    });
                    button("» Следующий", x + 112, y + 82, 92, VideoFeed::skipTikTok);
                    button(VideoFeed.isTikTokPaused() ? "▶ Продолжить" : "‖ Пауза", x + 14, y + 107, 92, () -> {
                        VideoFeed.toggleTikTokPause(); rebuildWidgets();
                    });
                    button("♥ Лайк", x + 112, y + 107, 92, VideoFeed::likeTikTok);
                    button(VideoFeed.isTikTokMuted() ? "♪ Вкл звук" : "✕ Без звука", x + 14, y + 132, 92, () -> {
                        VideoFeed.toggleTikTokMute(); rebuildWidgets();
                    });
                    button("■ Стоп", x + 112, y + 132, 92, () -> { VideoFeed.closeTikTok(); go("home"); });
                }
                case "youtube" -> {
                    button(VideoFeed.isYouTubeActive() ? "▶ Свернуть" : "▶ Смотреть", x + 14, y + 82, 92, () -> {
                        if (VideoFeed.startYouTube()) Minecraft.getInstance().setScreen(null);
                        else { videoError = VideoFeed.lastError(); go("home"); }
                    });
                    button("» Следующий", x + 112, y + 82, 92, VideoFeed::skipYouTube);
                    button(VideoFeed.isYouTubePaused() ? "▶ Продолжить" : "‖ Пауза", x + 14, y + 107, 92, () -> {
                        VideoFeed.toggleYouTubePause(); rebuildWidgets();
                    });
                    button(VideoFeed.isYouTubeMuted() ? "♪ Вкл звук" : "✕ Без звука", x + 112, y + 107, 92, () -> {
                        VideoFeed.toggleYouTubeMute(); rebuildWidgets();
                    });
                    button("■ Стоп", x + 14, y + 132, 190, () -> { VideoFeed.closeYouTube(); go("home"); });
                }
                case "dota" -> {
                    int stage = state.dotaStage();
                    if (stage == 0) {
                        button("ОГРМАГ", x + 14, y + 82, 92, () -> send("dota_pick_ogrmag"));
                        button("Пудж", x + 112, y + 82, 92, () -> send("dota_pick_pudge"));
                        button("SF", x + 14, y + 107, 92, () -> send("dota_pick_sf"));
                        button("Инвокер", x + 112, y + 107, 92, () -> send("dota_pick_invoker"));
                    } else if (stage == 1) {
                        button("Фармить лес", x + 14, y + 82, 92, () -> send("dota_lane_farm"));
                        button("Гангать мид", x + 112, y + 82, 92, () -> send("dota_lane_gank"));
                        button("Стакать энш.", x + 14, y + 107, 190, () -> send("dota_lane_stack"));
                    } else if (stage == 2) {
                        button("Мидас", x + 14, y + 82, 92, () -> send("dota_buy_midas"));
                        button("Аганим", x + 112, y + 82, 92, () -> send("dota_buy_aghs"));
                        button("Блинк", x + 14, y + 107, 190, () -> send("dota_buy_blink"));
                    } else if (stage == 3) {
                        button("Ворваться с ультой", x + 14, y + 82, 190, () -> send("dota_fight_ult"));
                        button("Сплит-пуш трон", x + 14, y + 107, 92, () -> send("dota_fight_backdoor"));
                        button("Сейв керри", x + 112, y + 107, 92, () -> send("dota_fight_save"));
                    } else {
                        button("Новая катка", x + 14, y + 88, 92, () -> send("dota_new"));
                        button("Повтор боя", x + 112, y + 88, 92, () -> send("dota_replay"));
                    }
                }
                case "crypto" -> {
                    button("⚡ ТАП", x + 14, y + 88, 92, () -> send("crypto_tap"));
                    button("Апгрейд GPU", x + 112, y + 88, 92, () -> send("crypto_upgrade"));
                    button("Купить DFC", x + 14, y + 113, 92, () -> send("crypto_buy"));
                    button("Продать DFC", x + 112, y + 113, 92, () -> send("crypto_sell"));
                    button("Магазин →", x + 14, y + 138, 190, () -> go("hype_shop"));
                }
                case "hype_shop" -> {
                    button("Энергетик · 40", x + 14, y + 58, 190, () -> send("shop_energy"));
                    button("HYPE DROP · 120", x + 14, y + 82, 190, () -> send("shop_crate"));
                    button("Детокс · 150", x + 14, y + 106, 190, () -> send("shop_detox"));
                    button("AIR DRIP · 250", x + 14, y + 130, 190, () -> send("shop_sneakers"));
                    button("Самокат · 400", x + 14, y + 154, 190, () -> send("shop_scooter"));
                }
                case "stream" -> {
                    button(state.streamActive() ? "Эфир идёт…" : "▶ Начать стрим", x + 14, y + 108, 190, () -> send("stream_start"));
                }
                case "admin" -> {
                    button("Дофамин −10", x + 14, y + 58, 92, () -> send("admin_dopamine_down"));
                    button("Дофамин +10", x + 112, y + 58, 92, () -> send("admin_dopamine_up"));
                    button("Завис. −10", x + 14, y + 82, 92, () -> send("admin_addiction_down"));
                    button("Завис. +10", x + 112, y + 82, 92, () -> send("admin_addiction_up"));
                    button("Просм. −10", x + 14, y + 106, 92, () -> send("admin_views_down"));
                    button("Просм. +10", x + 112, y + 106, 92, () -> send("admin_views_up"));
                    button("Сбросить таймеры", x + 14, y + 132, 190, () -> send("admin_reset"));
                }
                case "spotify" -> {
                    spotifyToggle = button("Включить", x + 14, y + 82, 190, () -> {
                        spotifyMissing = !SpotifyPlayer.available();
                        if (!spotifyMissing) SpotifyPlayer.toggle();
                    });
                    button("Стоп", x + 14, y + 112, 190, () -> send("spotify_stop"));
                }
                case "adult" -> {
                    button("Да", x + 14, y + 104, 92, () -> { send("yes"); go("app"); });
                    button("Нет", x + 112, y + 104, 92, () -> { send("no"); go("home"); });
                }
                case "perks" -> {
                    button("Кирка", x + 14, y + 82, 92, () -> send("surge_pickaxe"));
                    button("Топор", x + 112, y + 82, 92, () -> send("surge_axe"));
                    button("Лопата", x + 14, y + 107, 92, () -> send("surge_shovel"));
                    button("Меч", x + 112, y + 107, 92, () -> send("surge_sword"));
                }
                case "octopus" -> {
                    button("Магазин наркоты", x + 14, y + 118, 190, () -> { send("shop"); go("shop"); });
                    input = new EditBox(font, x + 14, y + 144, 128, 20, Component.literal("Сообщение OCTOPUS"));
                    input.setMaxLength(160); addRenderableWidget(input);
                    button("→", x + 146, y + 144, 58, () -> {
                        if (input != null && !input.getValue().isBlank()) {
                            PhoneNetwork.send("octo_message", input.getValue()); input.setValue("");
                        }
                    });
                }
                case "shop" -> {
                    button("Искра · " + state.sparkPrice() + " DFC", x + 14, y + 72, 190, () -> { send("buy_spark"); go("order"); });
                    button("Волна · " + state.wavePrice() + " DFC", x + 14, y + 97, 190, () -> { send("buy_wave"); go("order"); });
                    button("Чёрная · " + state.blackPrice() + " DFC", x + 14, y + 122, 190, () -> { send("buy_black"); go("order"); });
                }
                case "order" -> {
                    button("Заказать", x + 14, y + 104, 92, () -> { send("order_yes"); go("app"); });
                    button("Отмена", x + 112, y + 104, 92, () -> { send("order_no"); go("shop"); });
                }
                case "group" -> {
                    input = new EditBox(font, x + 14, y + 132, 128, 20, Component.literal("Написать сообщение"));
                    input.setMaxLength(160); addRenderableWidget(input);
                    input.setFocused(true);
                    button("→", x + 146, y + 132, 58, this::sendGroupMessage);
                    button("Момо такси", x + 14, y + 158, 190, () -> {
                        cachedWaypoints = XaeroCompat.getWaypoints();
                        go("taxi");
                    });
                }
                case "taxi" -> {
                    if (state.taxiActive()) {
                        button("Отменить поездку", x + 14, y + 84, 190, () -> send("taxi_cancel"));
                    } else {
                        taxiXField = new EditBox(font, x + 32, y + 80, 66, 19, Component.literal("X"));
                        taxiZField = new EditBox(font, x + 132, y + 80, 66, 19, Component.literal("Z"));
                        taxiXField.setMaxLength(9);
                        taxiZField.setMaxLength(9);
                        taxiXField.setFilter(PhoneScreen::validCoordinateInput);
                        taxiZField.setFilter(PhoneScreen::validCoordinateInput);
                        var player = Minecraft.getInstance().player;
                        if (player != null) {
                            taxiXField.setValue(Integer.toString((int) Math.floor(player.getX())));
                            taxiZField.setValue(Integer.toString((int) Math.floor(player.getZ())));
                        }
                        addRenderableWidget(taxiXField);
                        addRenderableWidget(taxiZField);
                        button("Заказать поездку", x + 14, y + 105, 190, 20, this::sendTaxiRequest);
                        // Xaero's Minimap / World Map waypoint quick-select
                        int wpY = y + 136;
                        for (int i = 0; i < Math.min(2, cachedWaypoints.size()); i++) {
                            XaeroCompat.WaypointEntry wp = cachedWaypoints.get(i);
                            button(fitBtn("📍 " + wp.name() + " (" + wp.x() + "," + wp.z() + ")", 28),
                                x + 14, wpY + i * 21, 190, 18,
                                () -> PhoneNetwork.send("taxi_request", wp.x() + " " + wp.z()));
                        }
                    }
                }
            }
        }
    }

    private static String fitBtn(String s, int maxChars) {
        if (s == null) return "";
        return s.length() <= maxChars ? s : s.substring(0, maxChars - 1) + "…";
    }

    private static boolean validCoordinateInput(String value) {
        return value.isEmpty() || value.equals("-") || value.matches("-?\\d{1,8}");
    }

    private void sendTaxiRequest() {
        if (!page.equals("taxi") || taxiXField == null || taxiZField == null) return;
        String x = taxiXField.getValue().strip();
        String z = taxiZField.getValue().strip();
        PhoneNetwork.send("taxi_request", x.isEmpty() || z.isEmpty() ? "" : x + " " + z);
    }

    private void sendGroupMessage() {
        if (input == null || !page.equals("group")) return;
        String text = input.getValue().strip();
        if (text.isEmpty()) return;
        PhoneNetwork.send("group_message", text);
        input.setValue("");
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if ((keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) &&
            page.equals("group") && input != null && input.isFocused()) {
            sendGroupMessage();
            return true;
        }
        if ((keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) &&
            page.equals("taxi") && ((taxiXField != null && taxiXField.isFocused()) ||
            (taxiZField != null && taxiZField.isFocused()))) {
            sendTaxiRequest();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private boolean statusPanelVisible() {
        return !PhoneClientState.get().status().isEmpty() && !page.equals("home") && !page.equals("shop") &&
            !page.equals("admin") && !page.equals("group") && !page.equals("octopus") &&
            !page.equals("spotify") && !page.equals("taxi") && !page.equals("hype_shop");
    }

    private boolean stopSpotifyButtonVisible() {
        return page.equals("home") && PhoneClientState.get().spotifyActive();
    }

    @Override
    public void tick() {
        super.tick();
        var mc = Minecraft.getInstance();
        boolean hasPhone = mc.player != null && (mc.player.getInventory().items.stream()
            .anyMatch(stack -> stack.is(DFcraft.PHONE.get())) || mc.player.getOffhandItem().is(DFcraft.PHONE.get()) ||
            mc.player.containerMenu.getCarried().is(DFcraft.PHONE.get()));
        if (phoneDisabled(mc) || !hasPhone) {
            mc.setScreen(null);
            return;
        }
        var st = PhoneClientState.get();
        var ex = PhoneClientState.extra();
        if (statusDismissVisible != statusPanelVisible() || stopSpotifyVisible != stopSpotifyButtonVisible() ||
            taxiActiveVisible != st.taxiActive() ||
            lastMathCallActive != ex.mathCallActive() ||
            lastNotifId != ex.notifId() ||
            (lastBattery <= 0) != (ex.battery() <= 0) ||
            (lastDeliverySec <= 0) != (ex.deliverySeconds() <= 0) ||
            lastSkin != ex.phoneSkin() ||
            (page.equals("dota") && lastDotaStage != st.dotaStage()) ||
            (page.equals("stream") && lastStreamActive != st.streamActive())) {
            rebuildWidgets();
            return;
        }
        if (spotifyToggle != null) {
            String label = !st.spotifyActive() ? "Включить" :
                SpotifyPlayer.paused() ? "Продолжить" : "Пауза";
            spotifyToggle.setMessage(Component.literal(label).withStyle(ChatFormatting.BOLD));
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        g.fill(0, 0, width, height, 0x58000000);
        int x = width / 2 - PHONE_W / 2;
        int y = height / 2 - PHONE_H / 2;
        var state = PhoneClientState.get();
        var ex = PhoneClientState.extra();

        int[] skinTop = {0xff161834, 0xff2c1042, 0xff3b1c32, 0xff0d2a42, 0xff0b291d};
        int[] skinBot = {0xff0d2336, 0xff0f2744, 0xff1e162e, 0xff0f424a, 0xff0a1814};
        int[] skinRim = {0xff6e7ba8, 0xffd946ef, 0xfff4a8b8, 0xff38bdf8, 0xff22c55e};
        int sk = Math.floorMod(ex.phoneSkin(), skinTop.length);

        // Outer shadow & sleek metallic titanium bezel
        g.fill(x - 6, y - 5, x + PHONE_W + 6, y + PHONE_H + 6, 0x66000000);
        g.fill(x - 3, y - 3, x + PHONE_W + 3, y + PHONE_H + 3, 0xff11131d);
        g.fill(x - 2, y - 2, x + PHONE_W + 2, y + PHONE_H + 2, skinRim[sk]);
        g.fill(x, y, x + PHONE_W, y + PHONE_H, 0xff080b14);
        g.fillGradient(x + 3, y + 3, x + PHONE_W - 3, y + PHONE_H - 3, skinTop[sk], skinBot[sk]);

        // Dynamic Island notch + front camera lens
        g.fill(x + PHONE_W / 2 - 28, y + 6, x + PHONE_W / 2 + 28, y + 16, 0xff05070e);
        g.fill(x + PHONE_W / 2 + 16, y + 9, x + PHONE_W / 2 + 20, y + 13, 0xff1e3a5f);
        // Bottom Home Indicator bar
        g.fill(x + PHONE_W / 2 - 34, y + PHONE_H - 9, x + PHONE_W / 2 + 34, y + PHONE_H - 6, 0x99ffffff);

        // Status bar: Clock, 5G bars, Live Battery
        Minecraft mc = Minecraft.getInstance();
        long dayTime = mc.level == null ? 0L : (mc.level.getDayTime() + 6000L) % 24000L;
        String clock = String.format("%02d:%02d", (int) (dayTime / 1000L), (int) ((dayTime % 1000L) * 60L / 1000L));
        g.drawString(font, clock, x + 12, y + 8, 0xffeef6ff, true);

        // 5G signal bars
        int sigX = x + PHONE_W - 60;
        for (int b = 0; b < 4; b++) {
            int bh = 2 + b * 2;
            g.fill(sigX + b * 3, y + 15 - bh, sigX + b * 3 + 2, y + 15, 0xff93f5ff);
        }
        // Battery icon + %
        int bat = Math.clamp(ex.battery(), 0, 100);
        int batCol = bat <= 0 ? 0xffff3856 : ex.charging() ? 0xff36f0a5 : bat <= 20 ? 0xffffc848 : 0xff52f59d;
        int bx = x + PHONE_W - 44, by = y + 8;
        g.fill(bx, by, bx + 18, by + 8, 0xff2a324a);
        g.fill(bx + 18, by + 2, bx + 20, by + 6, 0xff7f8aa8);
        int fillW = Math.max(0, Math.round(16f * bat / 100f));
        if (fillW > 0) g.fill(bx + 1, by + 1, bx + 1 + fillW, by + 7, batCol);
        g.drawString(font, bat + "%", bx + 22, y + 8, batCol, false);

        // Mini Dopamine / Addiction / HC status strip
        g.fill(x + 10, y + 21, x + PHONE_W - 10, y + 34, 0x66090e1c);
        if (state.dopamine() >= 0) {
            String dopText = (state.sugarVision() ? "Сч:" : "Доф:") + state.dopamine() + "% · Зав:" + ex.addiction() + "%";
            g.drawString(font, dopText, x + 14, y + 24, 0xff9ef7ff, false);
        }
        String hcText = "◈ " + state.hypeCoins();
        g.drawString(font, hcText, x + PHONE_W - 14 - font.width(hcText), y + 24, 0xffffe066, false);

        if (ex.detoxLockSeconds() > 0) {
            g.drawCenteredString(font, "🔒 СЕЙФ ЦИФРОВОГО ДЕТОКСА", x + PHONE_W / 2, y + 92, 0xff5ef5ff);
            g.drawCenteredString(font, "Осталось: " + ex.detoxLockSeconds() + " с", x + PHONE_W / 2, y + 112, 0xffffffff);
            super.render(g, mx, my, partial);
            return;
        }

        if (ex.battery() <= 0) {
            boolean pulse = mc.player != null && (mc.player.tickCount / 8 & 1) == 0;
            g.fill(x + PHONE_W / 2 - 22, y + 72, x + PHONE_W / 2 + 22, y + 112, pulse ? 0xffff3856 : 0xff701628);
            g.fill(x + PHONE_W / 2 - 19, y + 75, x + PHONE_W / 2 + 19, y + 109, 0xff120a10);
            g.drawCenteredString(font, "🪫 0%", x + PHONE_W / 2, y + 88, 0xffff6b81);
            g.drawWordWrap(font, Component.literal("Батарея разряжена!\nИспользуйте Пауэрбанк (ПКМ) или Док-станцию для зарядки."),
                x + 20, y + 128, PHONE_W - 40, 0xffffdce4);
            super.render(g, mx, my, partial);
            return;
        }

        if (ex.mathCallActive()) {
            boolean ring = mc.player != null && (mc.player.tickCount / 4 & 1) == 0;
            g.fill(x + 12, y + 38, x + PHONE_W - 12, y + 120, 0xaa1a1228);
            g.fill(x + 12, y + 38, x + PHONE_W - 12, y + 40, ring ? 0xffff4757 : 0xffffa502);
            g.drawCenteredString(font, "📞 ВХОДЯЩИЙ ЗВОНОК · РЕПИК", x + PHONE_W / 2, y + 45, ring ? 0xffff8899 : 0xffffd166);
            g.drawCenteredString(font, ex.mathTutorName() + " (" + ex.mathTimeLeft() + "с)", x + PHONE_W / 2, y + 58, 0xff7ef7ff);
            g.drawWordWrap(font, Component.literal(ex.mathQuestion()), x + 18, y + 74, PHONE_W - 36, 0xffffffff);
            super.render(g, mx, my, partial);
            return;
        }

        if (page.equals("home")) {
            if (ex.notifId() > 0) {
                g.fill(x + 12, y + 37, x + PHONE_W - 12, y + 76, 0xcc162244);
                g.fill(x + 12, y + 37, x + 15, y + 76, 0xff36d7f4);
                g.drawString(font, "🔔 " + ex.notifSender(), x + 19, y + 39, 0xff8df5ff, true);
                String snip = ex.notifText();
                if (font.width(snip) > PHONE_W - 38) {
                    while (snip.length() > 3 && font.width(snip + "…") > PHONE_W - 38) snip = snip.substring(0, snip.length() - 1);
                    snip += "…";
                }
                g.drawString(font, snip, x + 19, y + 48, 0xffeef6ff, false);
            }
            if (!videoError.isEmpty()) {
                g.fill(x + 12, y + 216, x + PHONE_W - 12, y + 252, 0xcc151b30);
                g.drawWordWrap(font, Component.literal(videoError), x + 16, y + 220, 162, 0xffffa9c4);
            } else {
                g.drawCenteredString(font, "MMR " + state.dotaMmr() + " · Стрим-лимит: " +
                    Math.max(0, 100 - ex.streamDailyTicksUsed() / 20) + "с", x + PHONE_W / 2, y + 244, 0xff9ec7e8);
            }
        } else if (page.equals("group") || page.equals("octopus")) {
            g.drawCenteredString(font, Component.literal(pageTitle()).withStyle(ChatFormatting.BOLD), x + PHONE_W / 2, y + 40, 0xffa9fff2);
            boolean octopus = page.equals("octopus");
            boolean group = page.equals("group");
            if (group) g.drawString(font, "До +25 дофамина за сообщение", x + 14, y + 52, 0xffffa8e8, false);
            g.fill(x + 12, y + (group ? 64 : 54), x + PHONE_W - 12, y + 124, 0xcc121d32);
            String conversation = octopus ? state.octopusChat().replace("ОКТОПУС:", "OCTOPUS:") : state.doubleWhopperChat();
            var styled = Component.empty();
            for (String entry : conversation.split("\n", -1)) {
                int colon = entry.indexOf(": ");
                if (colon >= 0 && colon <= 32) {
                    styled.append(Component.literal(entry.substring(0, colon + 1)).withStyle(ChatFormatting.BOLD, ChatFormatting.AQUA));
                    styled.append(Component.literal(entry.substring(colon + 1)));
                } else styled.append(Component.literal(entry));
                styled.append(Component.literal("\n"));
            }
            var lines = font.split(styled, PHONE_W - 34);
            int visibleLines = 5;
            int start = Math.max(0, lines.size() - visibleLines);
            for (int i = start; i < lines.size(); i++) {
                g.drawString(font, lines.get(i), x + 16, y + (group ? 68 : 58) + (i - start) * 10,
                    octopus ? 0xffb7ffe6 : 0xffffcef5, false);
            }
        } else {
            g.drawCenteredString(font, Component.literal(pageTitle()).withStyle(ChatFormatting.BOLD), x + PHONE_W / 2, y + 40, 0xffa9fff2);
            String info = switch (page) {
                case "delivery" -> ex.deliverySeconds() > 0
                    ? "📦 В пути: " + ex.deliveryLabel() + "\nПрибудет через " + ex.deliverySeconds() + " с!"
                    : "Экспресс-доставка еды и гаджетов за HC (20–30 с):";
                case "clicker" -> "Хайп-кликер! Тапай для монет и мгновенного дофамина (усиливает зависимость).";
                case "skins" -> "Текущая тема: " + PhoneAppsService.SKIN_NAMES[sk] +
                    "\nРингтон: " + PhoneAppsService.RINGTONE_NAMES[Math.floorMod(ex.ringtone(), PhoneAppsService.RINGTONE_NAMES.length)];
                case "tiktok" -> "Просмотров: " + state.views() + "/40 · Лайки: ♥ " + state.tiktokLikes() +
                    (VideoFeed.isTikTokActive() ? "\nСейчас: " + VideoFeed.tikTokTitle() : "\nЛента на паузе.");
                case "youtube" -> "YouTube: +0.5 базового дофамина/сек" +
                    (VideoFeed.isYouTubeActive() ? "\nСейчас: " + VideoFeed.youtubeTitle() : "\nПлеер закрыт.");
                case "dota" -> "MMR: " + state.dotaMmr() + " | Золото: " + state.dotaGold() + "g" +
                    (state.dotaHero().isEmpty() ? "" : " | " + state.dotaHero()) +
                    "\n" + (state.dotaLog().isEmpty() ? "Выберите действие." : state.dotaLog());
                case "crypto" -> {
                    String arrow = state.dfCoinTrend() > 0 ? "▲" : state.dfCoinTrend() < 0 ? "▼" : "•";
                    yield "Баланс: " + state.hypeCoins() + " HC | Риг: Ур." + state.gpuLevel() +
                        "\nDFCoin: " + state.dfCoins() + " шт. (" + state.dfCoinPrice() + " HC " + arrow + ")";
                }
                case "hype_shop" -> "Баланс: " + state.hypeCoins() + " HC";
                case "stream" -> state.streamActive()
                    ? "🔴 В ЭФИРЕ! Осталось: " + state.streamTimer() + " с\nЗрителей: " + state.streamViewers() + " · Сабы: " + state.streamSubs()
                    : "Подписчики: " + state.streamSubs() + "\nОсталось лимита сегодня: " + Math.max(0, 100 - ex.streamDailyTicksUsed() / 20) + " с";
                case "spotify" -> spotifyMissing ? "Треки не найдены." :
                    state.spotifyActive() ? (SpotifyPlayer.paused() ? "Музыка на паузе." : "Музыка играет.") : "Случайные треки.";
                case "adult" -> "Продолжить? Контент не показывается.";
                case "perks" -> "От 85: выберите до двух предметов.";
                case "taxi" -> state.taxiActive()
                    ? "Маршрут: X=" + state.taxiX() + ", Z=" + state.taxiZ() + ". Бесплатно; отмена высадит у машины."
                    : "Введите X/Z или выберите метку Xaero:";
                case "app" -> state.adultActive() ? "Осталось: " + state.adultTimer() + " с" : "Приложение завершено.";
                default -> "";
            };
            g.drawWordWrap(font, Component.literal(info), x + 14, y + 54, PHONE_W - 28, 0xffdefaff);
            if (page.equals("taxi") && !state.taxiActive()) {
                g.drawString(font, "X", x + 18, y + 85, 0xff68f3f2, false);
                g.drawString(font, "Z", x + 118, y + 85, 0xff68f3f2, false);
                if (cachedWaypoints.isEmpty()) {
                    g.drawString(font, "Xaero метки не найдены", x + 14, y + 136, 0xff8ea2c8, false);
                }
            }
            if (statusPanelVisible()) {
                g.fill(x + 12, y + 178, x + PHONE_W - 12, y + 224, 0xcc10172d);
                g.fill(x + 12, y + 178, x + 14, y + 224, 0xfff782d1);
                var lines = font.split(Component.literal(state.status().replace("ОКТОПУСА", "OCTOPUS").replace("ОКТОПУС", "OCTOPUS")), 166);
                for (int i = 0; i < Math.min(4, lines.size()); i++)
                    g.drawString(font, lines.get(i), x + 18, y + 182 + i * 10, 0xffffd5ee, false);
            }
        }
        if (page.equals("clicker")) {
            drawClickerRhythm(g, x, y);
        } else if (page.equals("vault")) {
            g.drawCenteredString(font, Component.literal("Сейф: " + ex.vault() + " / " + PhoneVault.VAULT_CAP)
                    .withStyle(ChatFormatting.BOLD), x + PHONE_W / 2, y + 42, 0xfff5c542);
            g.drawString(font, "1 дофамин = " + PhoneVault.VALUE_PER_DOPAMINE + " ценности",
                    x + 14, y + 56, 0xffa9c7dd, false);
            if (ex.fat()) {
                g.drawString(font, "Жирный VAT: сейф принимает всё", x + 14, y + 66, 0xffff9ecb, false);
            }
        } else if (page.equals("tg")) {
            g.drawCenteredString(font, Component.literal("Telegram").withStyle(ChatFormatting.BOLD),
                    x + PHONE_W / 2, y + 44, 0xff8df5ff);
            g.drawString(font, "Данил: «подъеду, как освобожусь»", x + 14, y + 188, 0xffc8e6ff, false);
            g.drawString(font, "Карина: «я рядом, если что»", x + 14, y + 200, 0xffffc8e6, false);
            g.drawString(font, "MAMO: «ты снова не позвонил...»", x + 14, y + 212, 0xff9effc8, false);
        }
        super.render(g, mx, my, partial);
    }

    /** 120 BPM lane: beat ticks slide through the pink hit line in the middle. */
    private void drawClickerRhythm(GuiGraphics g, int x, int y) {
        int laneX = x + 14, laneY = y + 60, laneW = 190, laneH = 30;
        g.fill(laneX, laneY, laneX + laneW, laneY + laneH, 0xcc0d1526);
        long phase = Math.floorMod(System.currentTimeMillis(), (long) PhoneAppsService.BEAT_MS);
        float t = phase / (float) PhoneAppsService.BEAT_MS;
        for (int i = -1; i <= 1; i++) {
            float pos = t + i;
            if (pos < 0.0F || pos > 1.0F) continue;
            int bx = laneX + (int) (laneW * pos);
            boolean centre = Math.abs(pos - 0.5F) < 0.07F;
            g.fill(bx - 1, laneY + 4, bx + 1, laneY + laneH - 4, centre ? 0xff39ffd0 : 0x6639ffd0);
        }
        g.fill(laneX + laneW / 2 - 1, laneY, laneX + laneW / 2 + 1, laneY + laneH, 0xffff5ea8);
        g.drawString(font, "120 BPM · PERFECT ≤" + PhoneAppsService.PERFECT_MS + " мс",
                laneX + 4, laneY + laneH + 2, 0xff9ec7e8, false);
        g.drawString(font, "В РИТМ ≤" + PhoneAppsService.ON_BEAT_MS + " мс · комбо до " + PhoneAppsService.MAX_COMBO,
                laneX + 4, laneY + laneH + 12, 0xff7fbfe0, false);
    }

    private String pageTitle() {
        return switch (page) {
            case "group" -> "дабл воперр";
            case "taxi" -> "Момо такси";
            case "spotify" -> "Spotify";
            case "adult" -> "18+";
            case "dota" -> "Dota 2";
            case "tiktok" -> "TikTok";
            case "youtube" -> "YouTube";
            case "crypto" -> "Крипта";
            case "hype_shop" -> "Hype Shop";
            case "stream" -> "LIVE Стрим";
            case "delivery" -> "Доставка";
            case "clicker" -> "Хайп Ритм";
            case "vault" -> "Сейф";
            case "tg" -> "Telegram";
            case "skins" -> "Темы и Звук";
            case "admin" -> "Управление";
            case "perks" -> "Плюшки";
            case "shop" -> "Магазин наркоты";
            case "octopus", "order" -> "OCTOPUS";
            default -> "Приложение";
        };
    }

    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) { }
    @Override public boolean isPauseScreen() { return false; }
}
