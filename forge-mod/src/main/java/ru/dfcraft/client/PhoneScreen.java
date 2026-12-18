package ru.dfcraft.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;
import ru.dfcraft.DFcraft;
import ru.dfcraft.DopamineValue;
import ru.dfcraft.PhoneAppsService;
import ru.dfcraft.PhoneNetwork;
import ru.dfcraft.PhoneUpgrader;

import java.util.ArrayList;
import java.util.List;

/**
 * DF Phone OS 2.0 — полностью новый интерфейс телефона.
 *
 * <ul>
 *   <li>Главный экран: часы, шкалы дофамина/зависимости, баланс ДК и сетка приложений 4×4;</li>
 *   <li>внутри приложений — шапка с кнопкой «назад», единый стиль кнопок, без эмодзи
 *       (шрифт Minecraft их не рисует) и без отсутствующих текстур;</li>
 *   <li>«Апгрейдер» и «Крипта» — выбор любого предмета из инвентаря: обмен на дофамин или колесо
 *       «50% — цена ×2 в дофаминовых койнах».</li>
 * </ul>
 */
public final class PhoneScreen extends Screen {
    private static final ResourceLocation NAZAR_ARENA = ResourceLocation.fromNamespaceAndPath("dfcraft", "nazar_arena");
    private static final ResourceLocation GREY_PIT = ResourceLocation.fromNamespaceAndPath("dfcraft", "grey_pit");
    private static final ResourceLocation LEGACY_GREY_WORLD = ResourceLocation.fromNamespaceAndPath("dfcraft", "grey_world");

    private static final int PW = 232;
    private static final int PH = 284;
    private static final int CX = 14;       // левый отступ контента
    private static final int FW = PW - 28;  // ширина контента
    private static final int HW = (FW - 6) / 2;
    private static final int SPIN_FAST_MS = 450;       // сколько минимум крутится на полной скорости
    private static final int SPIN_LAND_MS = 1250;      // торможение до результата
    private static final int SPIN_TIMEOUT_MS = 2500;   // сервер не ответил — отбой
    private static final float REEL_FAST = 16f;        // ячеек в секунду
    /** Лента колеса; значения должны совпадать с PhoneUpgrader.WHEEL. */
    private static final int[] REEL = {0, 2, 0, 4, 0, 2, 0, 8, 0, 2, 0, 16, 0, 2, 0, 32};

    private static final String[] ICON_NAMES = {"adult", "calls", "clicker", "crypto", "delivery", "dota2", "notif",
        "octopus", "perks", "skins", "spotify", "stream", "taxi", "telegram", "tiktok", "youtube"};
    private static final boolean[] ICON_BIG = {false, true, true, false, true, false, true,
        false, false, true, false, false, true, false, false, false};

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

    // Выбор предмета для апгрейдера/колеса
    private int pickSlot = -1;
    private int pickScroll;
    private int lastPickSignature;
    private long spinStart;
    private String statusBeforeSpin = "";
    private long landStart;
    private float landFrom;
    private int landTarget;
    private int landMult = -1;
    private int landPrice;
    private String landName = "";
    private boolean spinRebuilt;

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

    // ------------------------------------------------------------------ рисование примитивов

    /** Прямоугольник со скруглёнными (радиус 2) углами. */
    private static void rr(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
        g.fill(x1 + 2, y1, x2 - 2, y2, color);
        g.fill(x1 + 1, y1 + 1, x2 - 1, y2 - 1, color);
        g.fill(x1, y1 + 2, x2, y2 - 2, color);
    }

    private static int withAlpha(int rgb, int a) { return (a << 24) | (rgb & 0x00ffffff); }

    /** Плоская «стеклянная» кнопка с акцентной точкой слева. */
    private static final class Pill extends Button {
        private final int accent;

        Pill(String text, int x, int y, int w, int h, int accent, Runnable action) {
            super(x, y, w, h, Component.literal(text), b -> action.run(), DEFAULT_NARRATION);
            this.accent = accent;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            boolean hover = active && isHoveredOrFocused();
            rr(g, x, y, x + w, y + h, hover ? withAlpha(accent, 0xff) : withAlpha(accent, 0x70));
            rr(g, x + 1, y + 1, x + w - 1, y + h - 1, hover ? 0xf0283058 : 0xf0141a32);
            if (active) g.fill(x + 5, y + h / 2 - 2, x + 8, y + h / 2 + 2, withAlpha(accent, 0xff));
            Minecraft mc = Minecraft.getInstance();
            g.drawCenteredString(mc.font, getMessage(), x + w / 2 + 3, y + (h - 8) / 2,
                active ? 0xffffffff : 0xff6c7592);
        }
    }

    /** Невидимая нажимаемая область (полоса «домой» внизу экрана). */
    private static final class Hotspot extends Button {
        Hotspot(int x, int y, int w, int h, Runnable action) {
            super(x, y, w, h, Component.empty(), b -> action.run(), DEFAULT_NARRATION);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) { }
    }

    /** Плитка приложения: иконка и подпись. */
    private static final class AppTile extends Button {
        private final int accent;
        private final ResourceLocation icon;
        private final int iconPx;
        private final boolean badge;

        AppTile(String label, String iconName, int x, int y, int w, int h, int accent, boolean badge, Runnable action) {
            super(x, y, w, h, Component.literal(label), b -> action.run(), DEFAULT_NARRATION);
            this.accent = accent;
            this.badge = badge;
            int idx = java.util.Arrays.asList(ICON_NAMES).indexOf(iconName);
            this.icon = idx < 0 ? null : ResourceLocation.fromNamespaceAndPath("dfcraft", "textures/gui/apps/" + iconName + ".png");
            this.iconPx = idx < 0 ? 16 : (ICON_BIG[idx] ? 32 : 16);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            boolean hover = isHoveredOrFocused();
            rr(g, x, y, x + w, y + h, withAlpha(accent, hover ? 0xff : 0x55));
            rr(g, x + 1, y + 1, x + w - 1, y + h - 1, hover ? 0xf02a3358 : 0xe0121830);
            Minecraft mc = Minecraft.getInstance();
            if (icon != null) {
                int ip = h < 34 ? 14 : 18;
                g.blit(icon, x + (w - ip) / 2, y + 3, ip, ip, 0, 0, iconPx, iconPx, iconPx, iconPx);
            } else {
                g.fill(x + w / 2 - 8, y + 5, x + w / 2 + 8, y + 21, withAlpha(accent, 0xff));
            }
            String label = getMessage().getString();
            g.drawCenteredString(mc.font, label, x + w / 2, y + h - 10, 0xfff0f6ff);
            if (badge) {
                g.fill(x + w - 8, y + 3, x + w - 3, y + 8, 0xffff3b5c);
            }
        }
    }

    /** Строка выбора предмета: иконка, имя и цена в дофамине. */
    private static final class ItemRow extends Button {
        private final ItemStack stack;
        private final boolean selected;
        private final int price;

        ItemRow(ItemStack stack, int price, boolean selected, int x, int y, int w, int h, Runnable action) {
            super(x, y, w, h, stack.getHoverName(), b -> action.run(), DEFAULT_NARRATION);
            this.stack = stack;
            this.price = price;
            this.selected = selected;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            boolean hover = isHoveredOrFocused();
            rr(g, x, y, x + w, y + h, selected ? 0xff38e7bd : hover ? 0xff6b8cff : 0x806b8cff);
            rr(g, x + 1, y + 1, x + w - 1, y + h - 1, selected ? 0xf01c3a46 : hover ? 0xf0283058 : 0xf0141a32);
            Minecraft mc = Minecraft.getInstance();
            g.renderItem(stack, x + 3, y + 2);
            String count = stack.getCount() > 1 ? " x" + stack.getCount() : "";
            String priceText = price + " ДП";
            int maxName = w - 24 - mc.font.width(priceText) - 8;
            String name = getMessage().getString() + count;
            while (name.length() > 3 && mc.font.width(name) > maxName) name = name.substring(0, name.length() - 2);
            if (!name.equals(getMessage().getString() + count)) name += "…";
            g.drawString(mc.font, name, x + 22, y + (h - 8) / 2, 0xfff0f6ff, false);
            g.drawString(mc.font, priceText, x + w - 4 - mc.font.width(priceText), y + (h - 8) / 2, 0xffffe066, false);
        }
    }

    private Button pill(String label, int x, int y, int w, int h, int accent, Runnable action) {
        return addRenderableWidget(new Pill(label, x, y, w, h, accent, action));
    }

    private Button full(String label, int y, int accent, Runnable action) {
        return pill(label, left() + CX, y, FW, 20, accent, action);
    }

    private Button half(String label, int col, int y, int accent, Runnable action) {
        return pill(label, left() + CX + col * (HW + 6), y, HW, 20, accent, action);
    }

    private int left() { return width / 2 - PW / 2; }
    private int top() { return height / 2 - PH / 2; }

    private static int accentFor(String page) {
        return switch (page) {
            case "tiktok", "adult", "app" -> 0xffff4f9a;
            case "youtube", "dota", "stream" -> 0xffff5e5e;
            case "tg", "group" -> 0xff36d7f4;
            case "spotify" -> 0xff1ed760;
            case "delivery" -> 0xffff8833;
            case "clicker" -> 0xff38b6ff;
            case "crypto", "hype_shop" -> 0xff2de2e6;
            case "taxi" -> 0xffe23dcb;
            case "skins", "perks" -> 0xffbb78ff;
            case "octopus", "shop", "order" -> 0xff38e7bd;
            case "admin", "admin2" -> 0xffffa502;
            default -> 0xff6b8cff;
        };
    }

    // ------------------------------------------------------------------ выбор предмета

    private List<Integer> pickable() {
        List<Integer> slots = new ArrayList<>();
        var player = Minecraft.getInstance().player;
        if (player == null) return slots;
        var inv = player.getInventory().items;
        for (int i = 0; i < inv.size(); i++) {
            ItemStack st = inv.get(i);
            if (!st.isEmpty() && DopamineValue.price(st) > 0) slots.add(i);
        }
        return slots;
    }

    private int pickSignature() {
        var player = Minecraft.getInstance().player;
        if (player == null) return 0;
        int h = 1;
        var inv = player.getInventory().items;
        for (int i = 0; i < inv.size(); i++) {
            ItemStack st = inv.get(i);
            h = h * 31 + (st.isEmpty() ? 0 : st.getItem().hashCode() * 7 + st.getCount() + st.getDamageValue());
        }
        return h;
    }

    private boolean isPickerPage() { return page.equals("clicker") || page.equals("crypto"); }

    private int pickerRows() { return page.equals("clicker") ? 4 : 3; }

    /** Рисует список предметов и возвращает Y сразу под ним. */
    private int buildPicker(int topY) {
        int x = left();
        List<Integer> slots = pickable();
        if (pickSlot >= 0 && !slots.contains(pickSlot)) pickSlot = -1;
        int rows = pickerRows();
        pickScroll = Math.clamp(pickScroll, 0, Math.max(0, slots.size() - rows));
        var inv = Minecraft.getInstance().player == null ? null : Minecraft.getInstance().player.getInventory().items;
        for (int r = 0; r < rows; r++) {
            int idx = pickScroll + r;
            if (inv == null || idx >= slots.size()) break;
            int slot = slots.get(idx);
            ItemStack st = inv.get(slot);
            addRenderableWidget(new ItemRow(st, DopamineValue.price(st), slot == pickSlot,
                x + CX, topY + r * 20, FW - 14, 19, () -> { pickSlot = slot; rebuildWidgets(); }));
        }
        if (slots.size() > rows) {
            pill("^", x + CX + FW - 12, topY, 12, 20, 0xff6b8cff, () -> { pickScroll--; rebuildWidgets(); });
            pill("v", x + CX + FW - 12, topY + rows * 20 - 21, 12, 20, 0xff6b8cff, () -> { pickScroll++; rebuildWidgets(); });
        }
        return topY + rows * 20 + 2;
    }

    private int pickedPrice() {
        var player = Minecraft.getInstance().player;
        if (player == null || pickSlot < 0 || pickSlot >= player.getInventory().items.size()) return 0;
        return DopamineValue.price(player.getInventory().items.get(pickSlot));
    }

    private static int reelColor(int mult) {
        return switch (mult) {
            case 0 -> 0xff7a1f2e;
            case 2 -> 0xff1f7a4a;
            case 4 -> 0xff1f7a7a;
            case 8 -> 0xff2a4fa8;
            case 16 -> 0xff7a3aa8;
            default -> 0xffb8860b;
        };
    }

    private void startSpin() {
        statusBeforeSpin = PhoneClientState.get().status();
        spinStart = System.currentTimeMillis();
        landStart = 0L;
        landMult = -1;
        spinRebuilt = false;
        PhoneNetwork.send("upg_wheel", Integer.toString(pickSlot));
    }

    private boolean spinning() {
        if (spinStart <= 0L) return false;
        long now = System.currentTimeMillis();
        return landStart == 0L ? now - spinStart < SPIN_TIMEOUT_MS : now < landStart + SPIN_LAND_MS;
    }

    /** Ждём от сервера «[SPIN] множитель|цена|имя» и выбираем ячейку, на которой остановимся. */
    private void pollSpin() {
        if (spinStart <= 0L || landStart != 0L) return;
        String status = PhoneClientState.get().status();
        if (status.equals(statusBeforeSpin)) return;
        if (!status.startsWith(PhoneUpgrader.SPIN_TAG)) { spinStart = 0L; return; } // сервер отказал
        String[] p = status.substring(PhoneUpgrader.SPIN_TAG.length()).split("\\|", 3);
        try {
            landMult = Integer.parseInt(p[0]);
            landPrice = Integer.parseInt(p[1]);
        } catch (RuntimeException ex) {
            spinStart = 0L;
            return;
        }
        landName = p.length > 2 ? p[2] : "";
        long now = System.currentTimeMillis();
        landStart = Math.max(now, spinStart + SPIN_FAST_MS);
        landFrom = (landStart - spinStart) / 1000f * REEL_FAST;
        int first = (int) Math.floor(landFrom) + REEL.length; // минимум один полный круг
        java.util.List<Integer> options = new java.util.ArrayList<>();
        for (int i = first; i < first + REEL.length; i++) if (REEL[i % REEL.length] == landMult) options.add(i);
        landTarget = options.isEmpty() ? first : options.get(new java.util.Random().nextInt(options.size()));
    }

    private float reelPos(long now) {
        if (spinStart <= 0L) return 0f;
        if (landStart == 0L || now < landStart) return (now - spinStart) / 1000f * REEL_FAST;
        float t = Math.clamp((now - landStart) / (float) SPIN_LAND_MS, 0f, 1f);
        float ease = 1f - (1f - t) * (1f - t) * (1f - t);
        return landFrom + (landTarget - landFrom) * ease;
    }

    // ------------------------------------------------------------------ виджеты

    @Override
    protected void init() {
        PhoneNetwork.send("phone_opened", "");
        int x = left();
        int y = top();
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
        lastPickSignature = pickSignature();

        if (ex.detoxLockSeconds() > 0 || ex.battery() <= 0) {
            full("Закрыть", y + 224, 0xff6b8cff, () -> Minecraft.getInstance().setScreen(null));
            return;
        }

        if (ex.mathCallActive()) {
            full(fitBtn(ex.mathOpt0(), 30), y + 126, 0xffffa502, () -> PhoneNetwork.send("math_answer", "0"));
            full(fitBtn(ex.mathOpt1(), 30), y + 149, 0xffffa502, () -> PhoneNetwork.send("math_answer", "1"));
            full(fitBtn(ex.mathOpt2(), 30), y + 172, 0xffffa502, () -> PhoneNetwork.send("math_answer", "2"));
            full(fitBtn(ex.mathOpt3(), 30), y + 195, 0xffffa502, () -> PhoneNetwork.send("math_answer", "3"));
            full("Сбросить вызов", y + 224, 0xffff579f, () -> PhoneNetwork.send("math_ignore", ""));
            return;
        }

        if (page.equals("home")) {
            buildHome(x, y, state, ex);
            return;
        }

        // Шапка внутренних экранов: назад + кнопка «домой» в нижней полосе
        String backTarget = switch (page) {
            case "taxi" -> "group";
            case "hype_shop" -> "crypto";
            case "admin2" -> "admin";
            default -> "home";
        };
        pill("<", x + 10, y + 21, 22, 17, 0xff6b8cff, () -> go(backTarget));
        addRenderableWidget(new Hotspot(x + PW / 2 - 34, y + PH - 15, 68, 10, () -> go("home")));
        if (statusDismissVisible) {
            pill("x", x + PW - 32, y + 233, 18, 14, 0xffff579f, () -> send("dismiss_status"));
        }
        buildPage(x, y, state, ex);
    }

    private void buildHome(int x, int y, PhoneNetwork.State state, PhoneNetwork.ExtraState ex) {
        boolean notif = ex.notifId() > 0;
        int gridTop = notif ? y + 116 : y + 72;
        if (notif) {
            int bw = (FW - 8) / 3;
            pill("Ответить", x + CX, y + 96, bw, 14, 0xff36d7f4, () -> send("notif_reply"));
            pill("Игнор", x + CX + bw + 4, y + 96, bw, 14, 0xff6b8cff, () -> send("notif_ignore"));
            pill("Блок", x + CX + 2 * (bw + 4), y + 96, bw, 14, 0xffff579f, () -> send("notif_block"));
        }
        int tw = 50, th = notif ? 30 : 38, gap = 4, vgap = notif ? 2 : 3;
        String[][] apps = {
            {"TikTok", "tiktok", "tiktok"}, {"YouTube", "youtube", "youtube"}, {"Telegram", "telegram", "tg"}, {"Dota 2", "dota2", "dota"},
            {"Spotify", "spotify", "spotify"}, {"Доставка", "delivery", "delivery"}, {"Апгрейдер", "clicker", "clicker"}, {"Стрим", "stream", "stream"},
            {"Крипта", "crypto", "crypto"}, {"Такси", "taxi", "taxi"}, {"Темы", "skins", "skins"}, {"OCTOPUS", "octopus", "octopus"},
            {"Плюшки", "perks", "perks"}, {"18+", "adult", "adult"}
        };
        int[] accents = {0xffff4f9a, 0xffff4848, 0xff36d7f4, 0xffff5e5e, 0xff1ed760, 0xffff8833, 0xff38b6ff, 0xffff3864,
            0xff2de2e6, 0xffe23dcb, 0xffbb78ff, 0xff38e7bd, 0xffa77aff, 0xffff579f};
        for (int i = 0; i < apps.length; i++) {
            int col = i % 4, row = i / 4;
            int tx = x + CX + col * (tw + gap), ty = gridTop + row * (th + vgap);
            String target = apps[i][2];
            appTile(apps[i], tx, ty, tw, th, accents[i], target);
        }
        // Бит 8 приходит с сервера только владельцу со снятой блокировкой; сам по себе он ничего не даёт.
        boolean showManagement = ex.admin();
        int lastTx = x + CX + 2 * (tw + gap), lastTy = gridTop + 3 * (th + vgap);
        if (stopSpotifyVisible) {
            addRenderableWidget(new AppTile("Стоп", "spotify", lastTx, lastTy, tw, th, 0xffff579f, false, () -> send("spotify_stop")));
        } else if (showManagement) {
            addRenderableWidget(new AppTile("Админ", "notif", lastTx, lastTy, tw, th, 0xffffa502, false, () -> go("admin")));
        }
        if (!videoError.isEmpty()) {
            pill("x", x + PW - 32, y + 250, 18, 14, 0xffff579f, () -> { videoError = ""; rebuildWidgets(); });
        }
    }

    private void appTile(String[] app, int tx, int ty, int tw, int th, int accent, String target) {
        Runnable action = switch (target) {
            case "tiktok" -> () -> {
                if (!VideoFeed.isTikTokActive()) {
                    if (VideoFeed.start()) Minecraft.getInstance().setScreen(null);
                    else { videoError = VideoFeed.lastError(); rebuildWidgets(); }
                } else go("tiktok");
            };
            case "youtube" -> () -> {
                if (!VideoFeed.isYouTubeActive()) {
                    if (VideoFeed.startYouTube()) Minecraft.getInstance().setScreen(null);
                    else { videoError = VideoFeed.lastError(); rebuildWidgets(); }
                } else go("youtube");
            };
            case "dota" -> () -> {
                if (PhoneClientState.extra().videoLocked()) {
                    videoError = I18n.get(PhoneClientState.extra().dopaminePit() ? "dfcraft.pit.blocked" : "dfcraft.pit.passed");
                    go("home");
                    return;
                }
                send("dota"); go("dota");
            };
            case "spotify" -> () -> { spotifyMissing = false; go("spotify"); };
            case "taxi" -> () -> { cachedWaypoints = XaeroCompat.getWaypoints(); go("taxi"); };
            case "octopus" -> () -> { send("octopus"); go("octopus"); };
            case "adult" -> () -> { send("adult"); go("adult"); };
            case "clicker", "crypto" -> () -> { pickSlot = -1; pickScroll = 0; spinStart = 0L; go(target); };
            default -> () -> go(target);
        };
        addRenderableWidget(new AppTile(app[0], app[1], tx, ty, tw, th, accent, false, action));
    }

    private void buildPage(int x, int y, PhoneNetwork.State state, PhoneNetwork.ExtraState ex) {
        int acc = accentFor(page);
        switch (page) {
            case "delivery" -> {
                if (ex.deliverySeconds() <= 0) {
                    half("Шаурма · 35 ДК", 0, y + 76, acc, () -> send("delivery_shawarma"));
                    half("Банан VIP · 60", 1, y + 76, acc, () -> send("delivery_banana"));
                    half("ЗОЖ-набор · 25", 0, y + 100, acc, () -> send("delivery_healthy"));
                    half("Энергетик · 40", 1, y + 100, acc, () -> send("delivery_energy"));
                    full("Пауэрбанк · 80 ДК", y + 124, acc, () -> send("delivery_powerbank"));
                    full("Водка Хаски · 150 ДК", y + 148, 0xffff5e5e, () -> send("delivery_vodka"));
                }
            }
            case "clicker" -> {
                int below = buildPicker(y + 66);
                boolean ok = pickSlot >= 0 && !spinning();
                Button ex1 = half("В дофамин", 0, below + 16, 0xff38e7bd, () -> PhoneNetwork.send("upg_exchange", Integer.toString(pickSlot)));
                Button ex2 = half("Весь стак", 1, below + 16, 0xff38e7bd, () -> PhoneNetwork.send("upg_exchange_all", Integer.toString(pickSlot)));
                Button wheel = full("Колесо: от x2 до x32 в ДК", below + 40, 0xffffc848, this::startSpin);
                ex1.active = ok; ex2.active = ok; wheel.active = ok;
            }
            case "crypto" -> {
                int below = buildPicker(y + 78);
                boolean ok = pickSlot >= 0 && !spinning();
                Button wheel = full("Колесо: от x2 до x32 в ДК", below + 14, 0xffffc848, this::startSpin);
                wheel.active = ok;
                half("Купить DFC", 0, y + 218, acc, () -> send("crypto_buy"));
                half("Продать DFC", 1, y + 218, acc, () -> send("crypto_sell"));
                full("Магазин ДК", y + 240, 0xffbb78ff, () -> go("hype_shop"));
            }
            case "hype_shop" -> {
                full("Энергетик · 40 ДК", y + 66, acc, () -> send("shop_energy"));
                full("HYPE DROP · 120 ДК", y + 90, acc, () -> send("shop_crate"));
                full("Детокс · 150 ДК", y + 114, acc, () -> send("shop_detox"));
                full("AIR DRIP · 250 ДК", y + 138, acc, () -> send("shop_sneakers"));
                full("Самокат · 400 ДК", y + 162, acc, () -> send("shop_scooter"));
            }
            case "tg" -> {
                full("Позвонить Даниле", y + 76, acc, () -> send("tg_call_danila"));
                full("Позвонить Карине", y + 100, acc, () -> send("tg_call_karina"));
                full("Чат: Дабл Воперр", y + 128, acc, () -> go("group"));
                full("Чат: OCTOPUS", y + 152, 0xff38e7bd, () -> go("octopus"));
            }
            case "skins" -> {
                int sIdx = Math.floorMod(ex.phoneSkin(), PhoneAppsService.SKIN_NAMES.length);
                int nextSkin = (sIdx + 1) % PhoneAppsService.SKIN_NAMES.length;
                boolean skinUnlocked = (ex.unlockedSkinsMask() & (1 << nextSkin)) != 0;
                String skinBtn = skinUnlocked
                    ? "Тема: " + PhoneAppsService.SKIN_NAMES[nextSkin]
                    : "Тема: " + PhoneAppsService.SKIN_NAMES[nextSkin] + " · " + PhoneAppsService.SKIN_COSTS[nextSkin] + " ДК";
                full(fitBtn(skinBtn, 32), y + 84, acc, () -> send("skin_" + nextSkin));
                int rIdx = Math.floorMod(ex.ringtone(), PhoneAppsService.RINGTONE_NAMES.length);
                int nextRing = (rIdx + 1) % PhoneAppsService.RINGTONE_NAMES.length;
                boolean ringUnlocked = (ex.unlockedRingtonesMask() & (1 << nextRing)) != 0;
                String ringBtn = ringUnlocked
                    ? "Звонок: " + PhoneAppsService.RINGTONE_NAMES[nextRing]
                    : "Звонок: " + PhoneAppsService.RINGTONE_NAMES[nextRing] + " · " + PhoneAppsService.RINGTONE_COSTS[nextRing] + " ДК";
                full(fitBtn(ringBtn, 32), y + 112, acc, () -> send("ringtone_" + nextRing));
                full("Вызвать самокат · 120 ДК", y + 146, 0xff38e7bd, () -> send("summon_scooter"));
            }
            case "tiktok" -> {
                half(VideoFeed.isTikTokActive() ? "Свернуть" : "Смотреть", 0, y + 82, acc, () -> {
                    if (VideoFeed.start()) Minecraft.getInstance().setScreen(null);
                    else { videoError = VideoFeed.lastError(); go("home"); }
                });
                half("Следующий", 1, y + 82, acc, VideoFeed::skipTikTok);
                half(VideoFeed.isTikTokPaused() ? "Продолжить" : "Пауза", 0, y + 106, acc, () -> {
                    VideoFeed.toggleTikTokPause(); rebuildWidgets();
                });
                half("Лайк", 1, y + 106, acc, VideoFeed::likeTikTok);
                half(VideoFeed.isTikTokMuted() ? "Включить звук" : "Без звука", 0, y + 130, acc, () -> {
                    VideoFeed.toggleTikTokMute(); rebuildWidgets();
                });
                half("Стоп", 1, y + 130, 0xffff5e5e, () -> { VideoFeed.closeTikTok(); go("home"); });
            }
            case "youtube" -> {
                half(VideoFeed.isYouTubeActive() ? "Свернуть" : "Смотреть", 0, y + 82, acc, () -> {
                    if (VideoFeed.startYouTube()) Minecraft.getInstance().setScreen(null);
                    else { videoError = VideoFeed.lastError(); go("home"); }
                });
                half("Следующий", 1, y + 82, acc, VideoFeed::skipYouTube);
                half(VideoFeed.isYouTubePaused() ? "Продолжить" : "Пауза", 0, y + 106, acc, () -> {
                    VideoFeed.toggleYouTubePause(); rebuildWidgets();
                });
                half(VideoFeed.isYouTubeMuted() ? "Включить звук" : "Без звука", 1, y + 106, acc, () -> {
                    VideoFeed.toggleYouTubeMute(); rebuildWidgets();
                });
                full("Стоп", y + 130, 0xffff5e5e, () -> { VideoFeed.closeYouTube(); go("home"); });
            }
            case "dota" -> {
                int stage = state.dotaStage();
                if (stage == 0) {
                    half("ОГРМАГ", 0, y + 82, acc, () -> send("dota_pick_ogrmag"));
                    half("Пудж", 1, y + 82, acc, () -> send("dota_pick_pudge"));
                    half("SF", 0, y + 106, acc, () -> send("dota_pick_sf"));
                    half("Инвокер", 1, y + 106, acc, () -> send("dota_pick_invoker"));
                } else if (stage == 1) {
                    half("Фармить лес", 0, y + 82, acc, () -> send("dota_lane_farm"));
                    half("Гангать мид", 1, y + 82, acc, () -> send("dota_lane_gank"));
                    full("Стакать энш.", y + 106, acc, () -> send("dota_lane_stack"));
                } else if (stage == 2) {
                    half("Мидас", 0, y + 82, acc, () -> send("dota_buy_midas"));
                    half("Аганим", 1, y + 82, acc, () -> send("dota_buy_aghs"));
                    full("Блинк", y + 106, acc, () -> send("dota_buy_blink"));
                } else if (stage == 3) {
                    full("Ворваться с ультой", y + 82, acc, () -> send("dota_fight_ult"));
                    half("Сплит-пуш трон", 0, y + 106, acc, () -> send("dota_fight_backdoor"));
                    half("Сейв керри", 1, y + 106, acc, () -> send("dota_fight_save"));
                } else {
                    half("Новая катка", 0, y + 88, acc, () -> send("dota_new"));
                    half("Повтор боя", 1, y + 88, acc, () -> send("dota_replay"));
                }
            }
            case "stream" -> full(state.streamActive() ? "Эфир идёт..." : "Начать стрим", y + 108, acc, () -> send("stream_start"));
            case "admin" -> {
                half("Дофамин -10", 0, y + 58, acc, () -> send("admin_dopamine_down"));
                half("Дофамин +10", 1, y + 58, acc, () -> send("admin_dopamine_up"));
                half("Завис. -10", 0, y + 82, acc, () -> send("admin_addiction_down"));
                half("Завис. +10", 1, y + 82, acc, () -> send("admin_addiction_up"));
                half("Просм. -10", 0, y + 106, acc, () -> send("admin_views_down"));
                half("Просм. +10", 1, y + 106, acc, () -> send("admin_views_up"));
                half("Сбросить таймеры", 0, y + 130, acc, () -> send("admin_reset"));
                half("Тест-набор", 1, y + 130, acc, () -> send("admin_kit"));
                pill(">", x + PW - 32, y + 21, 22, 17, acc, () -> go("admin2"));
            }
            case "admin2" -> {
                half("Данил", 0, y + 58, acc, () -> send("admin_danila"));
                half("Батёк", 1, y + 58, acc, () -> send("admin_mamo_boss"));
                half("Сброс Мамо", 0, y + 82, acc, () -> send("admin_mamo_reset"));
                half("Заряд 100%", 1, y + 82, acc, () -> send("admin_charge"));
                full("Арена (тест)", y + 106, acc, () -> send("admin_arena"));
                full("Назад", y + 130, 0xff6b8cff, () -> go("admin"));
            }
            case "spotify" -> {
                spotifyToggle = full("Включить", y + 82, acc, () -> {
                    spotifyMissing = !SpotifyPlayer.available();
                    if (!spotifyMissing) SpotifyPlayer.toggle();
                });
                full("Стоп", y + 110, 0xffff5e5e, () -> send("spotify_stop"));
            }
            case "adult" -> {
                half("Да", 0, y + 104, acc, () -> { send("yes"); go("app"); });
                half("Нет", 1, y + 104, 0xff6b8cff, () -> { send("no"); go("home"); });
            }
            case "perks" -> {
                half("Кирка", 0, y + 82, acc, () -> send("surge_pickaxe"));
                half("Топор", 1, y + 82, acc, () -> send("surge_axe"));
                half("Лопата", 0, y + 106, acc, () -> send("surge_shovel"));
                half("Меч", 1, y + 106, acc, () -> send("surge_sword"));
            }
            case "octopus" -> {
                full("Магазин", y + 140, acc, () -> { send("shop"); go("shop"); });
                input = new EditBox(font, x + CX, y + 166, FW - 62, 20, Component.translatable("dfcraft.phone.octopus_message"));
                input.setMaxLength(160); addRenderableWidget(input);
                pill("Отпр.", x + CX + FW - 58, y + 166, 58, 20, acc, () -> {
                    if (input != null && !input.getValue().isBlank()) {
                        PhoneNetwork.send("octo_message", input.getValue()); input.setValue("");
                    }
                });
            }
            case "shop" -> {
                full("Искра · " + state.sparkPrice() + " DFC", y + 72, acc, () -> { send("buy_spark"); go("order"); });
                full("Волна · " + state.wavePrice() + " DFC", y + 97, acc, () -> { send("buy_wave"); go("order"); });
                full("Чёрная · " + state.blackPrice() + " DFC", y + 122, acc, () -> { send("buy_black"); go("order"); });
            }
            case "order" -> {
                half("Заказать", 0, y + 104, acc, () -> { send("order_yes"); go("app"); });
                half("Отмена", 1, y + 104, 0xffff579f, () -> { send("order_no"); go("shop"); });
            }
            case "group" -> {
                input = new EditBox(font, x + CX, y + 150, FW - 62, 20, Component.translatable("dfcraft.chat.write"));
                input.setMaxLength(160); addRenderableWidget(input);
                input.setFocused(true);
                pill("Отпр.", x + CX + FW - 58, y + 150, 58, 20, acc, this::sendGroupMessage);
                full("Момо такси", y + 176, 0xffe23dcb, () -> { cachedWaypoints = XaeroCompat.getWaypoints(); go("taxi"); });
            }
            case "taxi" -> {
                if (state.taxiActive()) {
                    full("Отменить поездку", y + 84, 0xffff579f, () -> send("taxi_cancel"));
                } else {
                    taxiXField = new EditBox(font, x + 32, y + 80, 66, 19, Component.literal("X"));
                    taxiZField = new EditBox(font, x + 140, y + 80, 66, 19, Component.literal("Z"));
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
                    full("Заказать поездку", y + 105, acc, this::sendTaxiRequest);
                    int wpY = y + 136;
                    for (int i = 0; i < Math.min(2, cachedWaypoints.size()); i++) {
                        XaeroCompat.WaypointEntry wp = cachedWaypoints.get(i);
                        pill(fitBtn(wp.name() + " (" + wp.x() + ", " + wp.z() + ")", 30),
                            x + CX, wpY + i * 22, FW, 19, 0xff6b8cff,
                            () -> PhoneNetwork.send("taxi_request", wp.x() + " " + wp.z()));
                    }
                }
            }
            default -> { }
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

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (isPickerPage() && scrollY != 0) {
            pickScroll -= (int) Math.signum(scrollY);
            rebuildWidgets();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private boolean statusPanelVisible() {
        return !PhoneClientState.get().status().isEmpty() && !PhoneClientState.get().status().startsWith(PhoneUpgrader.SPIN_TAG)
            && !page.equals("home") && !page.equals("shop") &&
            !page.equals("admin") && !page.equals("admin2") && !page.equals("group") && !page.equals("octopus") &&
            !page.equals("spotify") && !page.equals("taxi") && !page.equals("hype_shop") &&
            !page.equals("clicker") && !page.equals("crypto");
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
            (page.equals("stream") && lastStreamActive != st.streamActive()) ||
            (isPickerPage() && !spinning() && lastPickSignature != pickSignature())) {
            rebuildWidgets();
            return;
        }
        if (isPickerPage() && spinStart > 0 && !spinning() && !spinRebuilt) {
            spinRebuilt = true;
            rebuildWidgets(); // кнопки снова активны после остановки колеса
            return;
        }
        if (spotifyToggle != null) {
            String label = !st.spotifyActive() ? "Включить" :
                SpotifyPlayer.paused() ? "Продолжить" : "Пауза";
            spotifyToggle.setMessage(Component.literal(label));
        }
    }

    // ------------------------------------------------------------------ отрисовка

    private void bar(GuiGraphics g, int x, int y, int w, int value, int color) {
        g.fill(x, y, x + w, y + 6, 0xff05070e);
        g.fill(x + 1, y + 1, x + w - 1, y + 5, 0xff1a2036);
        int filled = Math.round((w - 2) * Math.clamp(value, 0, 100) / 100f);
        if (filled > 0) {
            g.fill(x + 1, y + 1, x + 1 + filled, y + 5, color);
            g.fill(x + 1, y + 1, x + 1 + filled, y + 2, 0x55ffffff);
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        g.fill(0, 0, width, height, 0x70000000);
        int x = left();
        int y = top();
        var state = PhoneClientState.get();
        var ex = PhoneClientState.extra();

        int[] skinTop = {0xff161834, 0xff2c1042, 0xff3b1c32, 0xff0d2a42, 0xff0b291d};
        int[] skinBot = {0xff0d2336, 0xff0f2744, 0xff1e162e, 0xff0f424a, 0xff0a1814};
        int[] skinRim = {0xff6e7ba8, 0xffd946ef, 0xfff4a8b8, 0xff38bdf8, 0xff22c55e};
        int sk = Math.floorMod(ex.phoneSkin(), skinTop.length);

        // Корпус
        rr(g, x - 6, y - 5, x + PW + 6, y + PH + 6, 0x66000000);
        rr(g, x - 3, y - 3, x + PW + 3, y + PH + 3, 0xff0b0d16);
        rr(g, x - 2, y - 2, x + PW + 2, y + PH + 2, skinRim[sk]);
        rr(g, x - 1, y - 1, x + PW + 1, y + PH + 1, 0xff080b14);
        g.fillGradient(x + 3, y + 3, x + PW - 3, y + PH - 3, skinTop[sk], skinBot[sk]);
        // Остров и индикатор «домой»
        rr(g, x + PW / 2 - 26, y + 5, x + PW / 2 + 26, y + 15, 0xff05070e);
        g.fill(x + PW / 2 + 15, y + 8, x + PW / 2 + 19, y + 12, 0xff1e3a5f);
        g.fill(x + PW / 2 - 34, y + PH - 9, x + PW / 2 + 34, y + PH - 7, page.equals("home") ? 0x44ffffff : 0xccffffff);

        // Строка состояния
        Minecraft mc = Minecraft.getInstance();
        long dayTime = mc.level == null ? 0L : (mc.level.getDayTime() + 6000L) % 24000L;
        String clock = String.format("%02d:%02d", (int) (dayTime / 1000L), (int) ((dayTime % 1000L) * 60L / 1000L));
        g.drawString(font, clock, x + 12, y + 6, 0xffeef6ff, true);
        int sigX = x + PW - 64;
        for (int b = 0; b < 4; b++) {
            int bh = 2 + b * 2;
            g.fill(sigX + b * 3, y + 14 - bh, sigX + b * 3 + 2, y + 14, 0xff93f5ff);
        }
        int bat = Math.clamp(ex.battery(), 0, 100);
        int batCol = bat <= 0 ? 0xffff3856 : ex.charging() ? 0xff36f0a5 : bat <= 20 ? 0xffffc848 : 0xff52f59d;
        int bx = x + PW - 46, by = y + 6;
        g.fill(bx, by, bx + 18, by + 8, 0xff2a324a);
        g.fill(bx + 18, by + 2, bx + 20, by + 6, 0xff7f8aa8);
        int fillW = Math.max(0, Math.round(16f * bat / 100f));
        if (fillW > 0) g.fill(bx + 1, by + 1, bx + 1 + fillW, by + 7, batCol);
        g.drawString(font, bat + "%", bx + 22, y + 6, batCol, false);

        if (ex.detoxLockSeconds() > 0) {
            g.drawCenteredString(font, "СЕЙФ ЦИФРОВОГО ДЕТОКСА", x + PW / 2, y + 92, 0xff5ef5ff);
            g.drawCenteredString(font, "Осталось: " + ex.detoxLockSeconds() + " с", x + PW / 2, y + 112, 0xffffffff);
            super.render(g, mx, my, partial);
            return;
        }
        if (ex.battery() <= 0) {
            boolean pulse = mc.player != null && (mc.player.tickCount / 8 & 1) == 0;
            g.fill(x + PW / 2 - 22, y + 72, x + PW / 2 + 22, y + 112, pulse ? 0xffff3856 : 0xff701628);
            g.fill(x + PW / 2 - 19, y + 75, x + PW / 2 + 19, y + 109, 0xff120a10);
            g.drawCenteredString(font, "0%", x + PW / 2, y + 88, 0xffff6b81);
            g.drawWordWrap(font, Component.translatable("dfcraft.battery.drained"),
                x + 20, y + 128, PW - 40, 0xffffdce4);
            super.render(g, mx, my, partial);
            return;
        }
        if (ex.mathCallActive()) {
            boolean ring = mc.player != null && (mc.player.tickCount / 4 & 1) == 0;
            rr(g, x + 12, y + 38, x + PW - 12, y + 120, 0xaa1a1228);
            g.fill(x + 14, y + 38, x + PW - 14, y + 40, ring ? 0xffff4757 : 0xffffa502);
            g.drawCenteredString(font, "ВХОДЯЩИЙ ЗВОНОК · РЕПЕТИТОР", x + PW / 2, y + 45, ring ? 0xffff8899 : 0xffffd166);
            g.drawCenteredString(font, ex.mathTutorName() + " (" + ex.mathTimeLeft() + " с)", x + PW / 2, y + 58, 0xff7ef7ff);
            g.drawWordWrap(font, Component.literal(ex.mathQuestion()), x + 18, y + 74, PW - 36, 0xffffffff);
            super.render(g, mx, my, partial);
            return;
        }

        if (page.equals("home")) renderHome(g, x, y, state, ex, mc);
        else renderPage(g, x, y, state, ex, sk);
        super.render(g, mx, my, partial);
    }

    private void renderHome(GuiGraphics g, int x, int y, PhoneNetwork.State state, PhoneNetwork.ExtraState ex, Minecraft mc) {
        // Карточка показателей
        rr(g, x + 10, y + 20, x + PW - 10, y + 68, 0x99090e1c);
        boolean known = state.dopamine() >= 0;
        String dopLabel = state.sugarVision() ? "Счастье" : "Дофамин";
        g.drawString(font, dopLabel, x + 16, y + 25, 0xff9ef7ff, false);
        bar(g, x + 70, y + 26, 80, known ? state.dopamine() : 0, 0xff9b5cff);
        g.drawString(font, known ? state.dopamine() + "%" : "?", x + 156, y + 25, 0xffe6dcff, false);
        g.drawString(font, "Зависимость", x + 16, y + 37, 0xffffb3a8, false);
        bar(g, x + 70, y + 38, 80, ex.addiction(), 0xffff5a4a);
        g.drawString(font, ex.addiction() + "%", x + 156, y + 37, 0xffffd5cf, false);
        String coins = state.hypeCoins() + " ДК";
        g.drawString(font, "Дофаминовые койны", x + 16, y + 52, 0xffc9d6ee, false);
        g.drawString(font, coins, x + PW - 16 - font.width(coins), y + 52, 0xffffe066, false);

        if (ex.notifId() > 0) {
            rr(g, x + 10, y + 70, x + PW - 10, y + 113, 0xcc162244);
            g.fill(x + 12, y + 72, x + 15, y + 111, 0xff36d7f4);
            g.drawString(font, "Сообщение: " + ex.notifSender(), x + 20, y + 74, 0xff8df5ff, true);
            String snip = ex.notifText();
            while (snip.length() > 3 && font.width(snip) > PW - 40) snip = snip.substring(0, snip.length() - 2) + "…";
            g.drawString(font, snip, x + 20, y + 85, 0xffeef6ff, false);
        }
        int footY = y + 252;
        if (!videoError.isEmpty()) {
            g.drawWordWrap(font, Component.literal(videoError), x + 14, y + 246, PW - 54, 0xffffa9c4);
        } else {
            g.drawCenteredString(font, "MMR " + state.dotaMmr() + " · Стрим-лимит: " +
                Math.max(0, 100 - ex.streamDailyTicksUsed() / 20) + " с", x + PW / 2, footY, 0xff7f95b8);
        }
    }

    private void renderPage(GuiGraphics g, int x, int y, PhoneNetwork.State state, PhoneNetwork.ExtraState ex, int sk) {
        int acc = accentFor(page);
        g.drawCenteredString(font, Component.literal(pageTitle()).withStyle(ChatFormatting.BOLD), x + PW / 2, y + 26, 0xffa9fff2);
        String coins = state.hypeCoins() + " ДК";
        g.drawString(font, coins, x + PW - 14 - font.width(coins), y + 26, 0xffffe066, false);
        g.fill(x + 12, y + 41, x + PW - 12, y + 42, withAlpha(acc, 0x99));

        if (page.equals("group") || page.equals("octopus")) {
            boolean octopus = page.equals("octopus");
            boolean group = page.equals("group");
            if (group) g.drawString(font, "До +25 дофамина за сообщение", x + 14, y + 47, 0xffffa8e8, false);
            int boxTop = group ? y + 58 : y + 50;
            rr(g, x + 12, boxTop, x + PW - 12, boxTop + (group ? 86 : 84), 0xcc121d32);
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
            var lines = font.split(styled, PW - 34);
            int visible = group ? 8 : 8;
            int start = Math.max(0, lines.size() - visible);
            for (int i = start; i < lines.size(); i++) {
                g.drawString(font, lines.get(i), x + 16, boxTop + 4 + (i - start) * 10, octopus ? 0xffb7ffe6 : 0xffffcef5, false);
            }
            return;
        }

        String info = switch (page) {
            case "delivery" -> ex.deliverySeconds() > 0
                ? "В пути: " + ex.deliveryLabel() + "\nПрибудет через " + ex.deliverySeconds() + " с!"
                : "Экспресс-доставка еды и гаджетов за ДК (20-30 с):";
            case "skins" -> "Текущая тема: " + PhoneAppsService.SKIN_NAMES[sk] +
                "\nРингтон: " + PhoneAppsService.RINGTONE_NAMES[Math.floorMod(ex.ringtone(), PhoneAppsService.RINGTONE_NAMES.length)];
            case "tiktok" -> "Просмотров: " + state.views() + "/40 · Лайки: " + state.tiktokLikes() +
                (VideoFeed.isTikTokActive() ? "\nСейчас: " + VideoFeed.tikTokTitle() : "\nЛента на паузе.");
            case "youtube" -> "YouTube: +0.5 базового дофамина/сек" +
                (VideoFeed.isYouTubeActive() ? "\nСейчас: " + VideoFeed.youtubeTitle() : "\nПлеер закрыт.");
            case "dota" -> "MMR: " + state.dotaMmr() + " | Золото: " + state.dotaGold() + "g" +
                (state.dotaHero().isEmpty() ? "" : " | " + state.dotaHero()) +
                "\n" + (state.dotaLog().isEmpty() ? "Выберите действие." : state.dotaLog());
            case "crypto" -> {
                String arrow = state.dfCoinTrend() > 0 ? "+" : state.dfCoinTrend() < 0 ? "-" : "=";
                yield "DFCoin: " + state.dfCoins() + " шт. (" + state.dfCoinPrice() + " ДК " + arrow + ")\nПоставьте любой предмет на колесо:";
            }
            case "hype_shop" -> "Баланс: " + state.hypeCoins() + " ДК";
            case "stream" -> state.streamActive()
                ? "В ЭФИРЕ! Осталось: " + state.streamTimer() + " с\nЗрителей: " + state.streamViewers() + " · Сабы: " + state.streamSubs()
                : "Подписчики: " + state.streamSubs() + "\nОсталось лимита сегодня: " + Math.max(0, 100 - ex.streamDailyTicksUsed() / 20) + " с";
            case "spotify" -> spotifyMissing ? "Треки не найдены." :
                state.spotifyActive() ? (SpotifyPlayer.paused() ? "Музыка на паузе." : "Музыка играет.") : "Случайные треки.";
            case "adult" -> "Продолжить? Контент не показывается.";
            case "perks" -> "От 85: выберите до двух предметов.";
            case "taxi" -> state.taxiActive()
                ? "Маршрут: X=" + state.taxiX() + ", Z=" + state.taxiZ() + ". Бесплатно; отмена высадит у машины."
                : "Введите X/Z или выберите метку Xaero:";
            case "tg" -> "Контакты и звонки.";
            case "app" -> state.adultActive() ? "Осталось: " + state.adultTimer() + " с" : "Приложение завершено.";
            case "clicker" -> "Положите любой предмет: обменяйте на дофамин или рискните на колесе.";
            default -> "";
        };
        if (!info.isEmpty()) g.drawWordWrap(font, Component.literal(info), x + 14, y + 47, PW - 28, 0xffdefaff);

        if (page.equals("tg")) {
            g.drawWordWrap(font, Component.literal("Данил приедет через ~6 с. Карина подойдёт сама, где бы ни была."),
                x + 14, y + 182, PW - 28, 0xff8ea2c8);
        }
        if (page.equals("taxi") && !state.taxiActive()) {
            g.drawString(font, "X", x + 20, y + 85, 0xff68f3f2, false);
            g.drawString(font, "Z", x + 128, y + 85, 0xff68f3f2, false);
            if (cachedWaypoints.isEmpty()) g.drawString(font, "Метки Xaero не найдены", x + 14, y + 138, 0xff8ea2c8, false);
        }
        if (isPickerPage()) renderUpgraderInfo(g, x, y);
        if (statusPanelVisible()) {
            rr(g, x + 12, y + 228, x + PW - 12, y + 264, 0xcc10172d);
            g.fill(x + 12, y + 230, x + 14, y + 262, 0xfff782d1);
            var lines = font.split(Component.literal(state.status().replace(PhoneUpgrader.WIN_TAG, "").replace(PhoneUpgrader.LOSE_TAG, "").replace("ОКТОПУСА", "OCTOPUS").replace("ОКТОПУС", "OCTOPUS")), PW - 62);
            for (int i = 0; i < Math.min(3, lines.size()); i++)
                g.drawString(font, lines.get(i), x + 18, y + 232 + i * 10, 0xffffd5ee, false);
        }
    }

    /** Цена выбранного предмета, лента колеса и результат. */
    private void renderUpgraderInfo(GuiGraphics g, int x, int y) {
        boolean clicker = page.equals("clicker");
        int price = pickedPrice();
        int infoY = clicker ? y + 66 + pickerRows() * 20 + 4 : y + 78 + pickerRows() * 20 + 4;
        if (pickSlot < 0) {
            g.drawString(font, "Выберите предмет из инвентаря", x + 14, infoY, 0xff8ea2c8, false);
        } else if (clicker) {
            g.drawString(font, "Цена: " + price + " ДП = +" + Math.min(price, PhoneUpgrader.MAX_DOPAMINE_PER_EXCHANGE)
                + " дофамина · колесо: до " + (price * 32) + " ДК", x + 14, infoY, 0xffffe066, false);
        } else {
            g.drawString(font, "Цена " + price + " ДП → до x32 = " + (price * 32) + " ДК", x + 14, infoY, 0xffffe066, false);
        }
        int reelY = clicker ? y + 66 + pickerRows() * 20 + 66 : y + 78 + pickerRows() * 20 + 38;
        drawReel(g, x + CX, reelY, FW);
    }

    private void drawReel(GuiGraphics g, int rx, int ry, int rw) {
        int h = 16;
        rr(g, rx, ry, rx + rw, ry + h, 0xff05070e);
        pollSpin();
        long now = System.currentTimeMillis();
        boolean spinningNow = spinning();
        boolean finished = spinStart > 0L && landMult >= 0 && !spinningNow;
        float pos = finished ? landTarget : reelPos(now);
        int cell = 34;
        int center = rx + rw / 2;
        g.enableScissor(rx + 1, ry + 1, rx + rw - 1, ry + h - 1);
        for (int i = -6; i <= 6; i++) {
            int index = (int) Math.floor(pos) + i;
            float frac = pos - (float) Math.floor(pos);
            int cx0 = center - cell / 2 + Math.round((i - frac) * cell);
            int mult = REEL[Math.floorMod(index, REEL.length)];
            g.fill(cx0 + 1, ry + 1, cx0 + cell - 1, ry + h - 1, reelColor(mult));
            g.drawCenteredString(font, mult == 0 ? "0" : "x" + mult, cx0 + cell / 2, ry + 4, 0xffffffff);
        }
        g.disableScissor();
        g.fill(center - 1, ry - 2, center + 1, ry + h + 2, 0xffffe066);

        String line;
        int color;
        if (spinningNow) {
            line = "Колесо крутится...";
            color = 0xffffe066;
        } else if (finished) {
            // Текст берём из данных, пришедших в начале спина, — он появляется только когда колесо встало.
            if (landMult == 0) {
                line = landName + " сгорел (цена была " + landPrice + ")";
                color = 0xffff7a8c;
            } else {
                line = landName + ": цена " + landPrice + " ×" + landMult + " = +" + (landPrice * landMult) + " ДК";
                color = 0xff6dff9f;
            }
        } else {
            line = "Чаще всего 0, реже x2, ещё реже x4 · x8 · x16 · x32";
            color = 0xff7f95b8;
        }
        var lines = font.split(Component.literal(line), rw);
        for (int i = 0; i < Math.min(2, lines.size()); i++) g.drawString(font, lines.get(i), rx, ry + h + 4 + i * 10, color, false);
    }

    private String pageTitle() {
        return switch (page) {
            case "group" -> "Дабл Воперр";
            case "taxi" -> "Момо такси";
            case "spotify" -> "Spotify";
            case "adult" -> "18+";
            case "dota" -> "Dota 2";
            case "tiktok" -> "TikTok";
            case "youtube" -> "YouTube";
            case "crypto" -> "Крипта";
            case "hype_shop" -> "Магазин ДК";
            case "stream" -> "LIVE Стрим";
            case "delivery" -> "Доставка";
            case "clicker" -> "Апгрейдер";
            case "tg" -> "Telegram";
            case "skins" -> "Темы и звук";
            case "admin" -> "Управление";
            case "admin2" -> "Управление 2";
            case "perks" -> "Плюшки";
            case "shop" -> "Магазин OCTOPUS";
            case "octopus", "order" -> "OCTOPUS";
            default -> "Приложение";
        };
    }

    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) { }
    @Override public boolean isPauseScreen() { return false; }
}
