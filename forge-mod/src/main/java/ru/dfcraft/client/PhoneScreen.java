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
import ru.dfcraft.PhoneNetwork;

/** Phone UI; the server decides every result and sends the displayed state. */
public final class PhoneScreen extends Screen {
    private static final ResourceLocation NAZAR_ARENA = ResourceLocation.fromNamespaceAndPath("dfcraft", "nazar_arena");
    private static final ResourceLocation GREY_PIT = ResourceLocation.fromNamespaceAndPath("dfcraft", "grey_pit");
    private static final ResourceLocation LEGACY_GREY_WORLD = ResourceLocation.fromNamespaceAndPath("dfcraft", "grey_world");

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
    private String videoError = "";

    private PhoneScreen() { super(Component.literal("Телефон")); }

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

    private static final class NeonButton extends Button {
        private final int accent;
        private final ResourceLocation icon;
        NeonButton(String text, int x, int y, int width, int accent, Runnable action) {
            super(x, y, width, 20, Component.literal(text).withStyle(ChatFormatting.BOLD), b -> action.run(), DEFAULT_NARRATION);
            this.accent = accent;
            String iconName = switch (text) {
                case "TikTok" -> "tiktok";
                case "YouTube" -> "youtube";
                case "Telegram" -> "telegram";
                case "Dota" -> "dota2";
                case "18+" -> "adult";
                case "Плюшки" -> "perks";
                case "OCTOPUS" -> "octopus";
                case "Spotify" -> "spotify";
                case "Крипта" -> "crypto";
                case "Стрим" -> "stream";
                default -> null;
            };
            this.icon = iconName == null ? null : ResourceLocation.fromNamespaceAndPath("dfcraft", "textures/gui/apps/" + iconName + ".png");
        }
        @Override protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            int x = getX(), y = getY(), w = getWidth();
            boolean focused = isHoveredOrFocused();
            int edge = focused ? 0xffffffff : accent;
            g.fill(x, y, x + w, y + 20, edge);
            g.fill(x + 1, y + 1, x + w - 1, y + 19, focused ? 0xff373156 : 0xff191c36);
            g.fill(x + 1, y + 1, x + 4, y + 19, accent);
            if (icon != null) g.blit(icon, x + 6, y + 2, 0, 0, 16, 16, 16, 16);
            g.drawCenteredString(Minecraft.getInstance().font, getMessage(), x + w / 2 + (icon != null ? 9 : 1), y + 6, active ? 0xffffffff : 0xff777888);
        }
    }

    private Button button(String label, int x, int y, int w, Runnable action) {
        int accent = switch (label) {
            case "TikTok", "18+", "ОГРМАГ", "LIPSTICK", "♥ Лайк" -> 0xffff579f;
            case "YouTube", "Dota", "Меч", "Стрим", "▶ Начать стрим" -> 0xffff5e5e;
            case "Telegram", "Кирка", "Крипта", "⚡ ТАП" -> 0xff36d7f4;
            case "Плюшки", "Топор", "Лопата", "Магазин →" -> 0xffbb78ff;
            case "Spotify", "Включить", "Выключить", "Продолжить", "Пауза", "Продать DFC" -> 0xff1ed760;
            case "Стоп", "×", "Отменить поездку", "■ Стоп" -> 0xffff579f;
            case "Момо такси", "Заказать поездку" -> 0xffe23dcb;
            case "OCTOPUS", "Магазин наркоты", "Заказать", "Купить DFC" -> 0xff38e7bd;
            default -> 0xff7187fa;
        };
        return addRenderableWidget(new NeonButton(label, x, y, w, accent, action));
    }

    @Override protected void init() {
        int x = width / 2 - 100, y = height / 2 - 112;
        var state = PhoneClientState.get();
        input = null;
        taxiXField = null;
        taxiZField = null;
        taxiActiveVisible = state.taxiActive();
        spotifyToggle = null;
        statusDismissVisible = statusPanelVisible();
        stopSpotifyVisible = stopSpotifyButtonVisible();
        lastDotaStage = state.dotaStage();
        lastStreamActive = state.streamActive();

        if (page.equals("home")) {
            button("TikTok", x + 10, y + 30, 87, () -> {
                if (!VideoFeed.isTikTokActive()) {
                    if (VideoFeed.start()) Minecraft.getInstance().setScreen(null);
                    else { videoError = VideoFeed.lastError(); rebuildWidgets(); }
                } else go("tiktok");
            });
            button("YouTube", x + 103, y + 30, 87, () -> {
                if (!VideoFeed.isYouTubeActive()) {
                    if (VideoFeed.startYouTube()) Minecraft.getInstance().setScreen(null);
                    else { videoError = VideoFeed.lastError(); rebuildWidgets(); }
                } else go("youtube");
            });
            button("Telegram", x + 10, y + 54, 87, () -> go("group"));
            button("18+", x + 103, y + 54, 87, () -> { send("adult"); go("adult"); });
            button("Dota", x + 10, y + 78, 87, () -> { send("dota"); go("dota"); });
            button("Плюшки", x + 103, y + 78, 87, () -> go("perks"));
            button("Spotify", x + 10, y + 102, 87, () -> { spotifyMissing = false; go("spotify"); });
            button("OCTOPUS", x + 103, y + 102, 87, () -> { send("octopus"); go("octopus"); });
            button("Крипта", x + 10, y + 126, 87, () -> go("crypto"));
            button("Стрим", x + 103, y + 126, 87, () -> go("stream"));

            var player = Minecraft.getInstance().player;
            boolean showManagement = player != null && player.getGameProfile().getName().equals("wendis") &&
                player.getUUID().toString().equals("ff3ada44-d065-39ef-b22b-bff5504b91e8");
            if (!videoError.isEmpty()) {
                button("×", x + 170, y + 154, 20, () -> { videoError = ""; rebuildWidgets(); });
            } else {
                int extraY = y + 154;
                if (stopSpotifyVisible) {
                    button("Стоп", x + 10, extraY, 180, () -> send("spotify_stop"));
                    extraY += 24;
                }
                if (showManagement) button("Управление", x + 10, extraY, 180, () -> go("admin"));
            }
        } else {
            String backLabel = page.equals("taxi") ? "К чату" : page.equals("hype_shop") ? "К крипте" : "Назад";
            String backTarget = page.equals("taxi") ? "group" : page.equals("hype_shop") ? "crypto" : "home";
            button(backLabel, x + 10, y + 196, 87, () -> go(backTarget));
            if (statusDismissVisible)
                button("×", x + 170, y + 144, 20, () -> send("dismiss_status"));

            switch (page) {
                case "tiktok" -> {
                    button(VideoFeed.isTikTokActive() ? "▶ Свернуть" : "▶ Смотреть", x + 10, y + 66, 87, () -> {
                        if (VideoFeed.start()) Minecraft.getInstance().setScreen(null);
                        else { videoError = VideoFeed.lastError(); go("home"); }
                    });
                    button("» Следующий", x + 103, y + 66, 87, VideoFeed::skipTikTok);
                    button(VideoFeed.isTikTokPaused() ? "▶ Продолжить" : "‖ Пауза", x + 10, y + 92, 87, () -> {
                        VideoFeed.toggleTikTokPause(); rebuildWidgets();
                    });
                    button("♥ Лайк", x + 103, y + 92, 87, VideoFeed::likeTikTok);
                    button(VideoFeed.isTikTokMuted() ? "♪ Вкл звук" : "✕ Без звука", x + 10, y + 118, 87, () -> {
                        VideoFeed.toggleTikTokMute(); rebuildWidgets();
                    });
                    button("■ Стоп", x + 103, y + 118, 87, () -> { VideoFeed.closeTikTok(); go("home"); });
                }
                case "youtube" -> {
                    button(VideoFeed.isYouTubeActive() ? "▶ Свернуть" : "▶ Смотреть", x + 10, y + 66, 87, () -> {
                        if (VideoFeed.startYouTube()) Minecraft.getInstance().setScreen(null);
                        else { videoError = VideoFeed.lastError(); go("home"); }
                    });
                    button("» Следующий", x + 103, y + 66, 87, VideoFeed::skipYouTube);
                    button(VideoFeed.isYouTubePaused() ? "▶ Продолжить" : "‖ Пауза", x + 10, y + 92, 87, () -> {
                        VideoFeed.toggleYouTubePause(); rebuildWidgets();
                    });
                    button(VideoFeed.isYouTubeMuted() ? "♪ Вкл звук" : "✕ Без звука", x + 103, y + 92, 87, () -> {
                        VideoFeed.toggleYouTubeMute(); rebuildWidgets();
                    });
                    button("■ Стоп", x + 10, y + 118, 180, () -> { VideoFeed.closeYouTube(); go("home"); });
                }
                case "dota" -> {
                    int stage = state.dotaStage();
                    if (stage == 0) {
                        button("ОГРМАГ", x + 10, y + 64, 87, () -> send("dota_pick_ogrmag"));
                        button("Пудж", x + 103, y + 64, 87, () -> send("dota_pick_pudge"));
                        button("SF", x + 10, y + 89, 87, () -> send("dota_pick_sf"));
                        button("Инвокер", x + 103, y + 89, 87, () -> send("dota_pick_invoker"));
                    } else if (stage == 1) {
                        button("Фармить лес", x + 10, y + 68, 87, () -> send("dota_lane_farm"));
                        button("Гангать мид", x + 103, y + 68, 87, () -> send("dota_lane_gank"));
                        button("Стакать энш.", x + 10, y + 94, 180, () -> send("dota_lane_stack"));
                    } else if (stage == 2) {
                        button("Мидас", x + 10, y + 68, 87, () -> send("dota_buy_midas"));
                        button("Аганим", x + 103, y + 68, 87, () -> send("dota_buy_aghs"));
                        button("Блинк", x + 10, y + 94, 180, () -> send("dota_buy_blink"));
                    } else if (stage == 3) {
                        button("Ворваться с ультой", x + 10, y + 68, 180, () -> send("dota_fight_ult"));
                        button("Сплит-пуш трон", x + 10, y + 94, 87, () -> send("dota_fight_backdoor"));
                        button("Сейв керри", x + 103, y + 94, 87, () -> send("dota_fight_save"));
                    } else {
                        button("Новая катка", x + 10, y + 72, 87, () -> send("dota_new"));
                        button("Повтор боя", x + 103, y + 72, 87, () -> send("dota_replay"));
                    }
                }
                case "crypto" -> {
                    button("⚡ ТАП", x + 10, y + 76, 87, () -> send("crypto_tap"));
                    button("Апгрейд GPU", x + 103, y + 76, 87, () -> send("crypto_upgrade"));
                    button("Купить DFC", x + 10, y + 102, 87, () -> send("crypto_buy"));
                    button("Продать DFC", x + 103, y + 102, 87, () -> send("crypto_sell"));
                    button("Магазин →", x + 10, y + 128, 180, () -> go("hype_shop"));
                }
                case "hype_shop" -> {
                    button("Энергетик · 40", x + 10, y + 48, 180, () -> send("shop_energy"));
                    button("HYPE DROP · 120", x + 10, y + 72, 180, () -> send("shop_crate"));
                    button("Детокс · 150", x + 10, y + 96, 180, () -> send("shop_detox"));
                    button("AIR DRIP · 250", x + 10, y + 120, 180, () -> send("shop_sneakers"));
                    button("Самокат · 400", x + 10, y + 144, 180, () -> send("shop_scooter"));
                }
                case "stream" -> {
                    button(state.streamActive() ? "Эфир идёт…" : "▶ Начать стрим", x + 10, y + 96, 180, () -> send("stream_start"));
                }
                case "admin" -> {
                    button("Дофамин −10", x + 10, y + 46, 87, () -> send("admin_dopamine_down"));
                    button("Дофамин +10", x + 103, y + 46, 87, () -> send("admin_dopamine_up"));
                    button("Завис. −10", x + 10, y + 71, 87, () -> send("admin_addiction_down"));
                    button("Завис. +10", x + 103, y + 71, 87, () -> send("admin_addiction_up"));
                    button("Просмотры −10", x + 10, y + 96, 87, () -> send("admin_views_down"));
                    button("Просмотры +10", x + 103, y + 96, 87, () -> send("admin_views_up"));
                    button("Сбросить таймеры", x + 10, y + 126, 180, () -> send("admin_reset"));
                }
                case "spotify" -> {
                    spotifyToggle = button("Включить", x + 10, y + 66, 180, () -> {
                        spotifyMissing = !SpotifyPlayer.available();
                        if (!spotifyMissing) SpotifyPlayer.toggle();
                    });
                    button("Стоп", x + 10, y + 101, 180, () -> send("spotify_stop"));
                }
                case "adult" -> {
                    button("Да", x + 10, y + 92, 87, () -> { send("yes"); go("app"); });
                    button("Нет", x + 103, y + 92, 87, () -> { send("no"); go("home"); });
                }
                case "perks" -> {
                    button("Кирка", x + 10, y + 68, 87, () -> send("surge_pickaxe"));
                    button("Топор", x + 103, y + 68, 87, () -> send("surge_axe"));
                    button("Лопата", x + 10, y + 93, 87, () -> send("surge_shovel"));
                    button("Меч", x + 103, y + 93, 87, () -> send("surge_sword"));
                }
                case "octopus" -> {
                    button("Магазин наркоты", x + 10, y + 100, 180, () -> { send("shop"); go("shop"); });
                    input = new EditBox(font, x + 10, y + 128, 120, 20, Component.literal("Сообщение OCTOPUS"));
                    input.setMaxLength(160); addRenderableWidget(input);
                    button("→", x + 135, y + 128, 55, () -> {
                        if (input != null && !input.getValue().isBlank()) {
                            PhoneNetwork.send("octo_message", input.getValue()); input.setValue("");
                        }
                    });
                }
                case "shop" -> {
                    button("Искра · " + state.sparkPrice() + " алм.", x + 10, y + 54, 180, () -> { send("buy_spark"); go("order"); });
                    button("Волна · " + state.wavePrice() + " алм.", x + 10, y + 79, 180, () -> { send("buy_wave"); go("order"); });
                    button("Чёрная · " + state.blackPrice() + " алм.", x + 10, y + 104, 180, () -> { send("buy_black"); go("order"); });
                }
                case "order" -> {
                    button("Заказать", x + 10, y + 92, 87, () -> { send("order_yes"); go("app"); });
                    button("Отмена", x + 103, y + 92, 87, () -> { send("order_no"); go("shop"); });
                }
                case "group" -> {
                    input = new EditBox(font, x + 10, y + 112, 120, 20, Component.literal("Написать сообщение"));
                    input.setMaxLength(160); addRenderableWidget(input);
                    input.setFocused(true);
                    button("→", x + 135, y + 112, 55, this::sendGroupMessage);
                    button("Момо такси", x + 10, y + 138, 180, () -> go("taxi"));
                }
                case "taxi" -> {
                    if (state.taxiActive()) {
                        button("Отменить поездку", x + 10, y + 70, 180, () -> send("taxi_cancel"));
                    } else {
                        taxiXField = new EditBox(font, x + 29, y + 67, 62, 20, Component.literal("X"));
                        taxiZField = new EditBox(font, x + 126, y + 67, 62, 20, Component.literal("Z"));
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
                        button("Заказать поездку", x + 10, y + 104, 180, this::sendTaxiRequest);
                    }
                }
            }
        }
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

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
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

    @Override public void tick() {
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
        if (statusDismissVisible != statusPanelVisible() || stopSpotifyVisible != stopSpotifyButtonVisible() ||
            taxiActiveVisible != st.taxiActive() ||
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

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        g.fill(0, 0, width, height, 0x40000000);
        int x = width / 2 - 100, y = height / 2 - 112;
        g.fill(x - 5, y - 5, x + 205, y + 227, 0x66000000);
        g.fill(x - 3, y - 3, x + 203, y + 225, 0xff121329);
        g.fill(x - 2, y - 2, x + 202, y + 224, 0xff7860bb);
        g.fill(x, y, x + 200, y + 222, 0xff0b1124);
        g.fillGradient(x + 3, y + 3, x + 197, y + 219, 0xff1b1740, 0xff102b3a);
        g.fill(x + 72, y + 3, x + 128, y + 7, 0xff090d1a);
        var state = PhoneClientState.get();
        g.drawString(font, "DF", x + 9, y + 10, 0xff69edec, false);
        if (state.dopamine() >= 0) g.drawString(font,
            (state.sugarVision() ? "Счастье " : "") + state.dopamine() + "%", x + 130, y + 10, 0xff8fffd3, false);
        g.drawCenteredString(font, Component.literal(page.equals("home") ? "DF PHONE" : pageTitle()).withStyle(ChatFormatting.BOLD), x + 100, y + 10, 0xffa9fff2);
        g.fill(x + 10, y + 24, x + 190, y + 25, 0xff6954a8);

        if (page.equals("home")) {
            if (!videoError.isEmpty()) {
                g.fill(x + 9, y + 154, x + 191, y + 192, 0xaa10172d);
                g.fill(x + 9, y + 154, x + 11, y + 192, 0xffff579f);
                g.drawWordWrap(font, Component.literal(videoError), x + 14, y + 160, 150, 0xffffa9c4);
            } else {
                g.drawCenteredString(font, "◈ " + state.hypeCoins() + " HC  ·  MMR " + state.dotaMmr(), x + 100, y + 205, 0xff8fe6ff);
            }
        } else if (page.equals("group") || page.equals("octopus")) {
            boolean octopus = page.equals("octopus");
            boolean group = page.equals("group");
            if (group) g.drawString(font, "До +25 дофамина за сообщение", x + 11, y + 29, 0xffffa8e8, false);
            g.fill(x + 9, y + (group ? 42 : 30), x + 191, y + (group ? 99 : 96), 0xff121d32);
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
            var lines = font.split(styled, 174);
            boolean groupNotice = group && (state.status().startsWith("Подождите. Спам:") || state.status().startsWith("Мьют:"));
            int visibleLines = octopus ? 6 : groupNotice ? 4 : 5;
            int start = Math.max(0, lines.size() - visibleLines);
            for (int i = start; i < lines.size(); i++) g.drawString(font, lines.get(i), x + 13, y + (group ? 47 : 35) + (i - start) * 10,
                octopus ? 0xffb7ffe6 : group ? 0xffffcef5 : 0xffdefbff, false);
            if (groupNotice) g.drawString(font, state.status(), x + 13, y + 101, 0xffff7089, false);
            if (octopus && state.status().contains("Подождите"))
                g.drawString(font, "Подождите немного", x + 11, y + 151, 0xffffcbdd, false);
        } else {
            String info = switch (page) {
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
                        "\nDFCoin: " + state.dfCoins() + " шт. (Курс: " + state.dfCoinPrice() + " HC " + arrow + ")";
                }
                case "hype_shop" -> "Баланс: " + state.hypeCoins() + " Хайпкоинов (HC)";
                case "stream" -> state.streamActive()
                    ? "🔴 В ЭФИРЕ! Осталось: " + state.streamTimer() + " с\nЗрителей: " + state.streamViewers() + " · Сабы: " + state.streamSubs()
                    : "Подписчики: " + state.streamSubs() + "\nЗапустите стрим на 60 с для донатов и Хайпкоинов!";
                case "spotify" -> spotifyMissing ? "Треки не найдены." :
                    state.spotifyActive() ? (SpotifyPlayer.paused() ? "Музыка на паузе." : "Музыка играет. LIPSTICK иногда появляется среди случайных треков.") : "Случайные треки.";
                case "adult" -> "Продолжить? Контент не показывается.";
                case "perks" -> "От 85: выберите до двух предметов.";
                case "taxi" -> state.taxiActive()
                    ? "Маршрут: X=" + state.taxiX() + ", Z=" + state.taxiZ() + ". Бесплатно; отмена высадит у машины."
                    : "Задайте абсолютные X/Z. Высота подбирается автоматически; опасная поверхность допустима, лава — нет.";
                case "app" -> state.adultActive() ? "Осталось: " + state.adultTimer() + " с" : "Приложение завершено.";
                default -> "";
            };
            g.drawWordWrap(font, Component.literal(info), x + 10, y + 30, 180, 0xffdefaff);
            if (page.equals("taxi")) {
                if (!state.taxiActive()) {
                    g.drawString(font, "X", x + 13, y + 80, 0xff68f3f2, false);
                    g.drawString(font, "Z", x + 109, y + 80, 0xff68f3f2, false);
                }
                int panelTop = y + 135;
                g.fill(x + 9, panelTop, x + 191, y + 178, 0xaa10172d);
                g.fill(x + 9, panelTop, x + 11, y + 178, 0xffe23dcb);
                String taxiStatus = state.status().isBlank()
                    ? (state.taxiActive() ? "Момо уже в пути." : "Введите пункт назначения и нажмите «Заказать поездку».")
                    : state.status();
                var statusLines = font.split(Component.literal(taxiStatus), 168);
                for (int i = 0; i < Math.min(3, statusLines.size()); i++)
                    g.drawString(font, statusLines.get(i), x + 14, panelTop + 4 + i * 10, 0xffffd5ee, false);
            }
            if (statusPanelVisible()) {
                g.fill(x + 9, y + 144, x + 191, y + 190, 0xaa10172d);
                g.fill(x + 9, y + 144, x + 11, y + 190, 0xfff782d1);
                var lines = font.split(Component.literal(state.status().replace("ОКТОПУСА", "OCTOPUS").replace("ОКТОПУС", "OCTOPUS")), 152);
                for (int i = 0; i < Math.min(4, lines.size()); i++)
                    g.drawString(font, lines.get(i), x + 14, y + 148 + i * 10, 0xffffd5ee, false);
            }
        }
        super.render(g, mx, my, partial);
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
