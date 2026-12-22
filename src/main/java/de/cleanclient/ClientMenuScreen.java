package de.cleanclient;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ClientMenuScreen extends Screen {
    private static final String[] TABS = {"Favorites", "Utility", "Combat", "Render", "Cosmetics"};
    private static final int ROW = 26, TAB_W = 58;
    private static final int TEXT = 0xFF5A1F3D, SUB = 0xFFA8577E, BLUE = 0xFFFF4F9E;
    private static final Map<String, String> INFO = Map.ofEntries(
        Map.entry("Auto Inv Totem", "Puts a totem in your offhand"),
        Map.entry("Auto Refill", "Refills hotbar while inventory is open"),
        Map.entry("Auto Armor", "Equips armor while inventory is open"),
        Map.entry("Auto Eat", "Eats held food when hungry"),
        Map.entry("Fly", "Flight when the world/server grants permission"),
        Map.entry("Auto Mace", "Selects your mace while falling"),
        Map.entry("Fast Crystal", "Selects end crystals"),
        Map.entry("Fast Place", "Removes the place delay"),
        Map.entry("Double Anchor", "Selects anchor and glowstone"),
        Map.entry("Shield Breaker", "Selects your axe against shields"),
        Map.entry("Stun Slam", "Axe first, then mace"),
        Map.entry("Auto Crystal", "Places end crystals"),
        Map.entry("Auto Swap", "Selects the matching tool"),
        Map.entry("Bigger Hitboxes", "Bigger boxes, visual only"),
        Map.entry("Player ESP", "Shows players as boxes"),
        Map.entry("Anime Sword", "White and black katana, only you see it"),
        Map.entry("Walk Animation", "Hand sways while you walk"),
        Map.entry("Aura Sky", "White light ribbons in the sky"),
        Map.entry("Kill Lightning", "White bolt on kills, black in Black Theme"),
        Map.entry("Kill Sounds", "Sound on kill, special one every 3rd"),
        Map.entry("Menu Voice", "Plays when you open this menu"),
        Map.entry("Lotus Halo", "Blossom ring above your head (F5)"),
        Map.entry("Sakura Wings", "Petal wings on your back (F5)"),
        Map.entry("Lotus Steps", "Flowers bloom where you walk"),
        Map.entry("Blossom Slash", "Pink arc when you swing a sword"),
        Map.entry("Bloom Kill", "Petal burst on your kills"),
        Map.entry("Pink Moon", "Pink moon, stars and petal rain"),
        Map.entry("Black Theme", "Black lotus style and a darker sky"));

    private static final Identifier LOTUS = Identifier.fromNamespaceAndPath("cleanclient", "textures/gui/lotus.png");
    private static final FontDescription FONT =
        new FontDescription.Resource(Identifier.fromNamespaceAndPath("cleanclient", "menu"));
    private static final long SWITCH_MS = 700;
    /** Schalter-Fortschritt je Modul: 0 = aus, 1 = an */
    private final Map<ClientModule, Float> progress = new HashMap<>();
    private long lastFrame = System.currentTimeMillis();
    private final long openedAt = System.currentTimeMillis();
    private static final double SPAWN_SECONDS = 2.0, FALL_SECONDS = 8.0;

    private static Component txt(String value) {
        return Component.literal(value).withStyle(style -> style.withFont(FONT));
    }

    /** Alle 2 Sekunden löst sich oben eine Blüte und segelt durch das Fenster. */
    private void drawFallingLotus(GuiGraphics g) {
        double time = (System.currentTimeMillis() - openedAt) / 1000.0;
        int newest = (int) (time / SPAWN_SECONDS);
        g.enableScissor(px, py, px + pw, py + ph);
        for (int k = Math.max(0, newest - (int) (FALL_SECONDS / SPAWN_SECONDS)); k <= newest; k++) {
            double age = time - k * SPAWN_SECONDS;
            if (age >= FALL_SECONDS) continue;
            for (int trail = 3; trail >= 1; trail--) { // zarte Spur
                double past = age - trail * 0.22;
                if (past <= 0) continue;
                float[] at = path(k, past);
                round(g, at[0] - 1.5f, at[1] - 1, 3 - trail * 0.5f, 2, 0.8f, (110 - trail * 28) << 24 | 0xFF7AB8);
            }
            float[] at = path(k, age);
            // wächst beim Erscheinen und schrumpft kurz vor dem Ende
            double grow = Math.min(1, age / 0.8) * Math.min(1, (FALL_SECONDS - age) / 1.0);
            float scale = (float) (grow * grow * (3 - 2 * grow));
            g.pose().pushMatrix();
            g.pose().translate(at[0], at[1]);
            g.pose().rotate((float) (Math.sin(age * 1.7 + k) * 0.35));
            g.pose().scale(scale * (float) (0.82 + 0.18 * Math.cos(age * 2.3 + k)), scale); // leichtes Kippen
            g.blit(RenderPipelines.GUI_TEXTURED, LOTUS, -12, -12, 0, 0, 24, 24, 24, 24);
            g.pose().popMatrix();
        }
        g.disableScissor();
    }

    private float[] path(int k, double age) {
        double start = 0.08 + (k * 0.618034) % 1.0 * 0.84;
        float x = (float) (px + start * pw + Math.sin(age * 1.3 + k * 2) * 16);
        float y = (float) (py - 6 + age / FALL_SECONDS * (ph + 4));
        return new float[]{x, y};
    }

    private static final int BANNER_FRAMES = 9, BANNER_FRAME_MS = 450, SPLASH_MS = 2500;
    private final long shownAt = System.currentTimeMillis();

    /** Animiertes Banner, bildschirmfüllend und ohne Verzerrung. */
    private void drawBanner(GuiGraphics g) {
        int frame = (int) ((System.currentTimeMillis() - shownAt) / BANNER_FRAME_MS % BANNER_FRAMES);
        Identifier texture = Identifier.fromNamespaceAndPath("cleanclient", "textures/gui/banner/" + frame + ".png");
        int w = Math.max(width, height * 549 / 305);
        int h = w * 305 / 549;
        g.blit(RenderPipelines.GUI_TEXTURED, texture, (width - w) / 2, (height - h) / 2, 0, 0, w, h, w, h);
    }

    private boolean splash() {
        return System.currentTimeMillis() - shownAt < SPLASH_MS;
    }

    private float shownScroll, tabSlide = -1;
    private String tab = "Favorites";
    private ClientModule open;       // Modul mit aufgeklappten Einstellungen
    private Setting dragging;        // Regler, der gerade gezogen wird
    private String query = "";
    private int scroll;
    private ClientModule binding;
    private int px, py, pw, ph;

    private enum Kind { RANGE, FALL, DELAY, HUNGER, HITBOX, FLY_SPEED }

    private record Setting(ClientModule module, Kind kind, String label, double min, double max, double step) {
        double get() {
            return switch (kind) {
                case RANGE -> module.range;
                case FALL -> module.minFallHeight;
                case DELAY -> module.delayTicks;
                case HUNGER -> module.hungerThreshold;
                case HITBOX -> module.visualHitboxSize;
                case FLY_SPEED -> module.flySpeed;
            };
        }
        void set(double value) {
            double v = Math.max(min, Math.min(max, Math.round(value / step) * step));
            switch (kind) {
                case RANGE -> module.range = v;
                case FALL -> module.minFallHeight = v;
                case DELAY -> module.delayTicks = (int) v;
                case HUNGER -> module.hungerThreshold = (int) v;
                case HITBOX -> module.visualHitboxSize = v;
                case FLY_SPEED -> module.flySpeed = v;
            }
        }
    }

    private static List<Setting> settings(ClientModule m) {
        List<Setting> list = new ArrayList<>();
        String n = m.name;
        if (n.equals("Player ESP") || n.startsWith("Bigger")) list.add(new Setting(m, Kind.RANGE, "Range", 2, 64, 1));
        else if (List.of("Auto Mace", "Stun Slam", "Shield Breaker", "Auto Swap", "Auto Crystal", "Fast Crystal", "Double Anchor").contains(n))
            list.add(new Setting(m, Kind.RANGE, "Range", 2, 6, 0.5));
        if (n.equals("Auto Mace") || n.equals("Stun Slam")) list.add(new Setting(m, Kind.FALL, "Fall height", 0, 20, 0.5));
        if (List.of("Auto Refill", "Auto Armor", "Auto Crystal").contains(n))
            list.add(new Setting(m, Kind.DELAY, "Delay (ticks)", 1, 40, 1));
        if (n.equals("Auto Eat")) list.add(new Setting(m, Kind.HUNGER, "Eat at hunger", 1, 20, 1));
        if (n.equals("Bigger Hitboxes")) list.add(new Setting(m, Kind.HITBOX, "Box size", 1.0, 2.5, 0.1));
        if (n.equals("Fly")) list.add(new Setting(m, Kind.FLY_SPEED, "Fly speed", 0.01, 0.20, 0.01));
        return list;
    }

    private int rowHeight(ClientModule m) {
        return m == open ? ROW + settings(m).size() * 16 + 18 : ROW;
    }

    private int contentHeight(List<ClientModule> list) {
        return list.stream().mapToInt(this::rowHeight).sum();
    }

    public ClientMenuScreen() {
        super(Component.literal("CleanClient"));
        Cosmetics.playIntro(); // bei jedem Öffnen
    }

    @Override
    protected void init() {
        pw = Math.min(width - 16, 440);
        ph = Math.min(height - 12, 270);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        EditBox search = new EditBox(font, px + pw - 114, py + 14, 98, 10, Component.literal("Search"));
        search.setBordered(false);
        search.setTextColor(TEXT);
        search.setHint(txt("Search"));
        search.setValue(query);
        search.setResponder(value -> { query = value; scroll = 0; });
        addRenderableWidget(search);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        renderBlurredBackground(g); // Milchglas-Effekt wie im Vorbild
        drawBanner(g);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        long now = System.currentTimeMillis();
        float step = (now - lastFrame) / (float) SWITCH_MS;
        lastFrame = now;

        if (splash()) return; // Startbildschirm: nur das Banner
        float frameSeconds = Math.min(0.05f, step * SWITCH_MS / 1000f);
        float ease = 1 - (float) Math.exp(-frameSeconds * 14); // unabhängig von den FPS
        float appear = Math.min(1, (now - shownAt - SPLASH_MS) / 350f);
        g.pose().pushMatrix();
        g.pose().translate(0, (1 - appear) * (1 - appear) * 24);
        for (int i = 8; i >= 1; i--) // weicher pinker Schein um das Fenster
            round(g, px - i, py - i, pw + 2 * i, ph + 2 * i, 12 + i, 0x0CFF4F9E);
        round(g, px, py, pw, ph, 12, 0xE4FFEAF4);
        g.fillGradient(px + 3, py + 12, px + pw - 3, py + ph - 12, 0x00FFC2DD, 0x55FF9CC9);

        g.pose().pushMatrix();
        g.pose().translate(px + 14, py + 8);
        g.pose().scale(1.4f, 1.4f);
        g.drawString(font, txt("PvP"), 0, 0, BLUE, false);
        g.pose().popMatrix();
        g.drawString(font, txt("CleanClient"), px + 46, py + 11, SUB, false);
        crown(g, px + 46 + font.width(txt("CleanClient")) + 6, py + 11);
        g.drawString(font, txt("PvP macros, ESP and inventory helpers."), px + 14, py + 23, TEXT, false);

        round(g, px + pw - 172, py + 10, 36, 15, 7.5f, 0xF2FFF5FA);
        centered(g, txt("Reset"), px + pw - 154, py + 14, TEXT);
        round(g, px + pw - 130, py + 10, 118, 15, 7.5f, 0xF2FFF5FA);
        ring(g, px + pw - 122, py + 17);

        round(g, px + 12, py + 36, TABS.length * TAB_W + 8, 17, 8.5f, 0xF2FFF5FA);
        for (int i = 0; i < TABS.length; i++) {
            int x = px + 16 + i * TAB_W;
            boolean active = TABS[i].equals(tab);
            if (active) {
                tabSlide = tabSlide < 0 ? x - px : tabSlide + (x - px - tabSlide) * ease;
                round(g, px + tabSlide, py + 38, TAB_W, 13, 6.5f, 0xFFFFC2DD);
            }
            centered(g, txt(TABS[i]), x + TAB_W / 2, py + 41, active ? BLUE : TEXT);
        }
        g.drawString(font, txt(tab), px + 14, py + 58, TEXT, false);

        List<ClientModule> list = visible();
        scroll = Math.max(0, Math.min(scroll, contentHeight(list) - listHeight()));
        round(g, px + 12, listTop(), pw - 24, listHeight(), 8, 0xB8FFF5FA);
        g.enableScissor(px + 12, listTop(), px + pw - 12, listTop() + listHeight());
        shownScroll += (scroll - shownScroll) * ease;
        int y = listTop() - Math.round(shownScroll);
        if (list.isEmpty() && tab.equals("Favorites") && query.isEmpty()) {
            centered(g, txt("No favorites yet. Click the star on a module."), px + pw / 2, listTop() + 40, SUB);
        }
        for (ClientModule m : list) {
            float target = m.enabled ? 1f : 0f;
            float t = progress.getOrDefault(m, target);
            t = target > t ? Math.min(target, t + step) : Math.max(target, t - step);
            progress.put(m, t);

            int h = rowHeight(m);
            if (in(mouseX, mouseY, px + 12, y, pw - 24, h)) round(g, px + 14, y + 1, pw - 28, h - 2, 6, 0x20FF4F9E);
            g.drawString(font, txt(m.name.replace(" (visual)", "")), px + 20, y + 3, TEXT, false);
            g.drawString(font, txt(INFO.getOrDefault(m.name, "")), px + 20, y + 14, SUB, false);
            star(g, px + pw - 84, y + 13, 5, m.favorite ? 0xFFFFB400 : 0xFFDCC3D0);
            for (int dot = 0; dot < 3; dot++) // drei Punkte öffnen die Einstellungen
                round(g, px + pw - 68 + dot * 4, y + 12, 2.5f, 2.5f, 1.25f, m == open ? BLUE : 0xFFC48AA6);
            if (t > 0) { // aktive Module bekommen eine leuchtende Kante
                int glow = (int) (t * 255) << 24;
                round(g, px + 14, y + 4, 2.5f, ROW - 8, 1.25f, glow | 0xFF4F9E);
                round(g, px + pw - 48, y + 5, 28, 15, 7.5f, (int) (t * 60) << 24 | 0xFF4F9E);
            }
            drawSwitch(g, px + pw - 46, y + 7, t);

            if (m == open) {
                int sy = y + ROW;
                for (Setting set : settings(m)) {
                    g.drawString(font, txt(set.label()), px + 20, sy, TEXT, false);
                    float part = (float) ((set.get() - set.min()) / (set.max() - set.min()));
                    part = Math.max(0, Math.min(1, part));
                    int sx = px + 140, sw = pw - 200;
                    round(g, sx, sy + 3.5f, sw, 3, 1.5f, 0xFFDCC3D0);
                    round(g, sx, sy + 3.5f, Math.max(3, sw * part), 3, 1.5f, BLUE);
                    round(g, sx + sw * part - 5, sy + 1, 10, 8, 4, 0xFFFFFFFF);
                    String value = set.get() == Math.rint(set.get()) ? String.valueOf((int) set.get()) : String.valueOf(set.get());
                    g.drawString(font, txt(value), sx + sw + 12, sy, TEXT, false);
                    sy += 16;
                }
                String key = binding == m ? "Press a key..." : m.keyCode > 0
                    ? "Key: " + InputConstants.Type.KEYSYM.getOrCreate(m.keyCode).getDisplayName().getString()
                    : "Set key";
                round(g, px + 20, sy, 80, 12, 6, 0xFFFFFFFF);
                centered(g, txt(key), px + 60, sy + 2, TEXT);
            }
            g.fill(px + 20, y + h - 1, px + pw - 20, y + h, 0x2AC2478A);
            y += h;
        }
        g.disableScissor();
        drawFallingLotus(g);

        String status = "Modules available in this world/server";
        g.drawString(font, txt(status), px + 14, py + ph - 11, SUB, false);
        super.render(g, mouseX, mouseY, delta); // Suchfeld über dem Fenster zeichnen
        g.pose().popMatrix();
    }

    /** Flacher Schalter wie im Vorbild, gleitet in 0,7 Sekunden um. */
    private void drawSwitch(GuiGraphics g, int x, int y, float t) {
        float e = t < 0.5f ? 4 * t * t * t : 1 - (float) Math.pow(-2 * t + 2, 3) / 2;
        round(g, x, y, 24, 11, 5.5f, mix(0xFFD9BBCA, BLUE, e));
        float stretch = (float) Math.sin(Math.PI * e) * 3;
        round(g, x + 1 + e * 9 - stretch * e, y + 1, 13 + stretch, 9, 4.5f, 0xFFFFFFFF);
    }

    /** Kleine Lupe für das Suchfeld. */
    private void ring(GuiGraphics g, int x, int y) {
        round(g, x - 3, y - 3, 6, 6, 3, SUB);
        round(g, x - 2, y - 2, 4, 4, 2, 0xFFFFFFFF);
        g.fill(x + 2, y + 2, x + 4, y + 4, SUB);
    }

    private static int mix(int a, int b, float t) {
        int result = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int from = a >>> shift & 255, to = b >>> shift & 255;
            result |= Math.round(from + (to - from) * t) << shift;
        }
        return result;
    }

    private List<ClientModule> visible() {
        String q = query.toLowerCase(Locale.ROOT);
        return ModuleRegistry.MODULES.stream()
            .filter(m -> tab.equals("Favorites") ? m.favorite : m.category.equals(tab))
            .filter(m -> m.name.toLowerCase(Locale.ROOT).contains(q))
            .toList();
    }

    private int listTop() { return py + 68; }
    private int listHeight() { return (ph - 82) / ROW * ROW; } // nur ganze Zeilen

    /** Glatt abgerundetes Rechteck, in Viertel-Pixeln gezeichnet. */
    private static void round(GuiGraphics g, float x, float y, float w, float h, float r, int color) {
        g.pose().pushMatrix();
        g.pose().scale(0.25f, 0.25f);
        int left = Math.round(x * 4), top = Math.round(y * 4);
        int wide = Math.round(w * 4), high = Math.round(h * 4), radius = Math.round(r * 4);
        for (int row = 0; row < radius; row++) {
            double d = radius - row - 0.5;
            int inset = (int) Math.round(radius - Math.sqrt(radius * radius - d * d));
            g.fill(left + inset, top + row, left + wide - inset, top + row + 1, color);
            g.fill(left + inset, top + high - row - 1, left + wide - inset, top + high - row, color);
        }
        g.fill(left, top + radius, left + wide, top + high - radius, color);
        g.pose().popMatrix();
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (splash()) return true;
        if (super.mouseClicked(event, doubleClick)) return true;
        setFocused(null);
        double mx = event.x(), my = event.y();
        for (int i = 0; i < TABS.length; i++) {
            if (in(mx, my, px + 16 + i * TAB_W, py + 38, TAB_W, 13)) {
                tab = TABS[i];
                scroll = 0;
                open = null;
                binding = null;
                return true;
            }
        }
        if (in(mx, my, px + pw - 172, py + 10, 36, 15)) {
            ModuleRegistry.MODULES.forEach(m -> m.enabled = false);
            ConfigStore.save();
            return true;
        }
        if (event.button() != 0 || !in(mx, my, px + 12, listTop(), pw - 24, listHeight())) return false;
        int y = listTop() - scroll;
        for (ClientModule m : visible()) {
            int h = rowHeight(m);
            if (my >= y && my < y + h) {
                if (in(mx, my, px + pw - 92, y + 5, 16, 16)) m.favorite = !m.favorite;
                else if (in(mx, my, px + pw - 74, y + 5, 22, 16)) { open = open == m ? null : m; binding = null; }
                else if (my < y + ROW) m.enabled = !m.enabled;
                else if (m == open) clickSetting(m, mx, my, y + ROW);
                ConfigStore.save();
                return true;
            }
            y += h;
        }
        return false;
    }

    private void clickSetting(ClientModule m, double mx, double my, int sy) {
        for (Setting set : settings(m)) {
            if (in(mx, my, px + 134, sy - 2, pw - 188, 14)) {
                dragging = set;
                drag(mx);
                return;
            }
            sy += 16;
        }
        if (in(mx, my, px + 20, sy, 80, 12)) binding = m;
    }

    private void drag(double mx) {
        double part = (mx - (px + 140)) / (pw - 200);
        dragging.set(dragging.min() + Math.max(0, Math.min(1, part)) * (dragging.max() - dragging.min()));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(event, dx, dy);
        drag(event.x());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging == null) return super.mouseReleased(event);
        dragging = null;
        ConfigStore.save();
        return true;
    }

    private void centered(GuiGraphics g, Component text, int x, int y, int color) {
        g.drawString(font, text, x - font.width(text) / 2, y, color, false);
    }

    private static void crown(GuiGraphics g, int x, int y) {
        for (int i = 0; i < 5; i++) {
            g.fill(x + i, y + 2 + i / 2, x + i + 1, y + 7, 0xFFFF4F9E);
            g.fill(x + 10 - i, y + 2 + i / 2, x + 11 - i, y + 7, 0xFFFF4F9E);
        }
        g.fill(x + 5, y, x + 6, y + 7, 0xFFFF4F9E);
        g.fill(x, y + 8, x + 11, y + 9, 0xFFFF4F9E);
    }

    /** Gefüllter Stern, in Viertel-Pixeln gezeichnet. */
    private static void star(GuiGraphics g, float cx, float cy, float r, int color) {
        double[] xs = new double[10], ys = new double[10];
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5, len = (i % 2 == 0 ? r : r * 0.48) * 4;
            xs[i] = cx * 4 + Math.cos(a) * len;
            ys[i] = cy * 4 + Math.sin(a) * len;
        }
        g.pose().pushMatrix();
        g.pose().scale(0.25f, 0.25f);
        for (int row = (int) (cy * 4 - r * 4); row <= cy * 4 + r * 4; row++) {
            List<Double> cuts = new ArrayList<>();
            double line = row + 0.5;
            for (int i = 0; i < 10; i++) {
                int n = (i + 1) % 10;
                if ((ys[i] <= line) != (ys[n] <= line))
                    cuts.add(xs[i] + (line - ys[i]) / (ys[n] - ys[i]) * (xs[n] - xs[i]));
            }
            cuts.sort(null);
            for (int i = 0; i + 1 < cuts.size(); i += 2)
                g.fill((int) Math.round(cuts.get(i)), row, (int) Math.round(cuts.get(i + 1)), row + 1, color);
        }
        g.pose().popMatrix();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll -= (int) (scrollY * ROW); // Grenzen werden beim Zeichnen geprüft
        scroll = Math.max(0, scroll);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (binding == null) return super.keyPressed(event);
        binding.keyCode = event.key() == 256 ? 0 : event.key(); // ESC löscht die Taste
        binding = null;
        ConfigStore.save();
        return true;
    }

    @Override
    public void onClose() { ConfigStore.save(); super.onClose(); }
}
