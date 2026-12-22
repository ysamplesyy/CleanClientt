package de.cleanclient;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.tags.ItemTags;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** Rein optische und akustische Extras, nur auf diesem Client. */
public final class Cosmetics {
    private record Hit(Player target, long time) { }

    private static final Map<UUID, Hit> HITS = new HashMap<>();
    private static SoundInstance voice;
    private static int streak;
    private static boolean wasDead;
    // Render-smoothed movement response for attached cosmetic effects.
    private static float smoothedWingDrag;

    private record Mark(Vec3 pos, long time) { }

    private static final List<Mark> STEPS = new ArrayList<>();
    private static final List<Mark> BURSTS = new ArrayList<>();
    private static final List<Mark> BOLTS = new ArrayList<>();
    private static final int PINK = 0xFFFF6EB4, LIGHT = 0xFFFFC8E2;
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private Cosmetics() { }

    private static boolean black() {
        return ModuleRegistry.isEnabled("Black Theme");
    }

    /** Ersetzt im Black Theme eine Farbe und behält ihre Deckkraft. */
    private static int tint(int color, int dark) {
        return black() ? color & 0xFF000000 | dark : color;
    }

    public static void register() {
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (level.isClientSide() && entity instanceof Player target)
                HITS.put(target.getUUID(), new Hit(target, System.currentTimeMillis()));
            return InteractionResult.PASS;
        });
    }

    private static SoundInstance play(String name) {
        SoundEvent event = SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("cleanclient", name));
        SoundInstance sound = SimpleSoundInstance.forUI(event, 1.0f, 1.0f);
        Minecraft.getInstance().getSoundManager().play(sound);
        return sound;
    }

    /** Beim Öffnen des Menüs. Die Ansage läuft auch nach dem Schließen zu Ende. */
    public static void playIntro() {
        if (!ModuleRegistry.isEnabled("Menu Voice")) return;
        if (voice != null) Minecraft.getInstance().getSoundManager().stop(voice);
        voice = play("intro");
    }

    public static void tick(Minecraft client) {
        if (client.player == null || client.level == null) {
            HITS.clear();
            STEPS.clear();
            BURSTS.clear();
            BOLTS.clear();
            streak = 0;
            wasDead = false;
            smoothedWingDrag = 0.0f;
            return;
        }
        boolean dead = client.player.isDeadOrDying();
        if (dead && !wasDead) {
            streak = 0;
            HITS.clear();
        }
        wasDead = dead;

        long now = System.currentTimeMillis();
        var iterator = HITS.values().iterator();
        while (iterator.hasNext()) {
            Hit hit = iterator.next();
            if (hit.target().level() != client.level || now - hit.time() > 5000) {
                iterator.remove();
            } else if (hit.target().isDeadOrDying()) {
                iterator.remove();
                onKill(client, hit.target());
            }
        }
        // Ersatz, falls der Bild-für-Bild-Hook nicht greift
        if (now - lastFrameDraw > 500) draw(client, 1.0f);
    }

    private static long lastFrameDraw;

    /** Wird bei jedem Bild aufgerufen, damit die Effekte flüssig an dir haften. */
    public static void frame(float partial) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) return;
        lastFrameDraw = System.currentTimeMillis();
        draw(client, partial);
    }

    private static void draw(Minecraft client, float partial) {
        long now = System.currentTimeMillis();
        if (black()) drawDarkSky(client.player.getEyePosition(partial));
        if (ModuleRegistry.isEnabled("Aura Sky")) drawSky(client, partial);
        drawBlossoms(client, now, partial);
        drawBolts(now);
    }

    private static void onKill(Minecraft client, Player target) {
        streak++;
        if (ModuleRegistry.isEnabled("Bloom Kill"))
            BURSTS.add(new Mark(target.position().add(0, 1, 0), System.currentTimeMillis()));
        if (ModuleRegistry.isEnabled("Kill Sounds")) play(streak % 3 == 0 ? "triple" : "kill");
        if (ModuleRegistry.isEnabled("Kill Lightning")) {
            BOLTS.add(new Mark(target.position(), System.currentTimeMillis()));
            play("thunder"); // harter Einschlag
        }
    }

    private static void drawBlossoms(Minecraft client, long now, float partial) {
        var player = client.player;
        double time = now / 1000.0;
        Vec3 feet = player.getPosition(partial);
        boolean outside = !client.options.getCameraType().isFirstPerson();
        double yaw = Math.toRadians(Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot));
        // beim Laufen legen sich die Flügel nach hinten
        float targetDrag = (float) Math.min(1.0,
                Math.hypot(player.getDeltaMovement().x, player.getDeltaMovement().z) * 3.5);
        // Ease the wing response between frames instead of snapping with velocity.
        smoothedWingDrag = Mth.lerp(0.22f, smoothedWingDrag, targetDrag);
        double drag = smoothedWingDrag;
        Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 right = new Vec3(-forward.z, 0, forward.x);

        if (outside && ModuleRegistry.isEnabled("Lotus Halo")) {
            Vec3 center = feet.add(0, player.getBbHeight() + 0.35, 0);
            for (int i = 0; i < 8; i++) {
                double a = time + i * Math.PI / 4;
                Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
                petal(center.add(out.scale(0.42)), UP, out, 0.18, 0.07, i % 2 == 0 ? PINK : LIGHT);
                Gizmos.line(center.add(out.scale(0.42)),
                        center.add(Math.cos(a + Math.PI / 4) * 0.42, 0, Math.sin(a + Math.PI / 4) * 0.42), tint(LIGHT, 0xE1E1F0), 3f);
            }
        }
        if (outside && ModuleRegistry.isEnabled("Lotus Halo")) {
            for (int i = 0; i < 6; i++) {
                double a = -time * 1.6 + i * Math.PI / 3;
                Vec3 spark = feet.add(Math.cos(a) * 0.62, player.getBbHeight() + 0.45 + Math.sin(time * 3 + i) * 0.1,
                        Math.sin(a) * 0.62);
                Gizmos.line(spark, spark.add(0, 0.05, 0), tint(LIGHT, 0xF0F0FA), 4f);
            }
        }
        if (outside && ModuleRegistry.isEnabled("Sakura Wings")) {
            double flap = Math.sin(time * 2.5) * 0.18;
            Vec3 back = feet.add(0, 1.25, 0).subtract(forward.scale(0.28));
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 0; i < 9; i++) {
                    double t = i / 8.0;
                    Vec3 at = back.add(right.scale(side * (0.2 + t * 1.1)))
                            .add(0, Math.sin(t * 2.6) * 0.6 + flap * t, 0)
                            .subtract(forward.scale(t * (0.25 + drag * 0.7)));
                    Vec3 down = right.scale(side * t * 0.6).add(0, -1, 0).normalize();
                    petal(at, down, right, 0.75 - t * 0.4, 0.11, i % 2 == 0 ? PINK : LIGHT);
                    petal(at.subtract(forward.scale(0.04)), down, right, 0.38 - t * 0.2, 0.07, LIGHT);
                }
            }
        }
        if (ModuleRegistry.isEnabled("Lotus Steps")) {
            // Leave short-lived footprints only while actually moving on the ground.
            double horizontalSpeed = Math.hypot(player.getDeltaMovement().x, player.getDeltaMovement().z);
            if (player.onGround() && horizontalSpeed > 0.035
                    && (STEPS.isEmpty() || STEPS.getLast().pos().distanceTo(feet) > 0.75)) {
                STEPS.add(new Mark(feet.add(0, 0.025, 0), now));
            }
        }
        // Old footprints used to remain visible for 2.5 seconds and looked detached
        // from the player. A short fade makes them read as steps, not floating props.
        STEPS.removeIf(m -> now - m.time() > 850 || !ModuleRegistry.isEnabled("Lotus Steps"));
        for (Mark mark : STEPS) {
            double age = (now - mark.time()) / 850.0;
            double scale = 0.32 * (1.0 - age * 0.35);
            flower(mark.pos(), scale, fade(PINK, 1 - age));
        }
        if (ModuleRegistry.isEnabled("Blossom Slash") && player.swinging && player.getMainHandItem().is(ItemTags.SWORDS)) {
            Vec3 look = player.getViewVector(partial);
            Vec3 side = look.cross(UP).normalize();
            Vec3 up = side.cross(look).normalize();
            Vec3 center = player.getEyePosition(partial).add(look.scale(1.6));
            double progress = player.getAttackAnim(partial);
            Vec3 last = null;
            for (int i = 0; i <= 20; i++) {
                double t = i / 20.0 * Math.max(0.25, progress);
                double a = Math.PI * (0.15 + t * 0.7);
                Vec3 point = center.add(side.scale(Math.cos(a) * 1.0)).add(up.scale(Math.sin(a) * 0.6 - 0.45));
                if (last != null) {
                    Vec3 thick = up.scale(i * 0.009);
                    quad(last.subtract(thick), last.add(thick), point.add(thick), point.subtract(thick),
                            tint(fade(PINK, i / 22.0), 0x9696AC));
                    Gizmos.line(last, point, tint(fade(LIGHT, i / 20.0), 0xF0F0FA), 3f);
                }
                last = point;
            }
        }
        BURSTS.removeIf(m -> now - m.time() > 1200);
        for (Mark burst : BURSTS) {
            double age = (now - burst.time()) / 1200.0;
            for (int i = 0; i < 40; i++) {
                double a = i * Math.PI / 20, b = (i + 1) * Math.PI / 20, size = 0.4 + age * 4;
                Vec3 ground = burst.pos().add(0, -0.9, 0);
                Gizmos.line(ground.add(Math.cos(a) * size, 0, Math.sin(a) * size),
                        ground.add(Math.cos(b) * size, 0, Math.sin(b) * size),
                        tint(fade(LIGHT, 1 - age), 0xE1E1F0), 6f);
            }
            for (int i = 0; i < 48; i++) {
                double y = 1 - (i + 0.5) / 24.0, r = Math.sqrt(1 - y * y), a = i * 2.39996;
                Vec3 dir = new Vec3(Math.cos(a) * r, y, Math.sin(a) * r);
                petal(burst.pos().add(dir.scale(0.3 + age * 2.4)), dir, dir.cross(UP).normalize(),
                        0.3, 0.09, fade(i % 2 == 0 ? PINK : LIGHT, 1 - age));
            }
        }
        if (ModuleRegistry.isEnabled("Pink Moon")) drawMoon(player.getEyePosition(partial), time);
    }

    /** Gezackter Blitz mit Seitenästen: weiß, im Black Theme schwarz mit silbernem Rand. */
    private static void drawBolts(long now) {
        BOLTS.removeIf(m -> now - m.time() > 700);
        for (Mark bolt : BOLTS) {
            double fade = 1 - (now - bolt.time()) / 700.0;
            Random random = new Random(bolt.time()); // gleiche Form, solange der Blitz sichtbar ist
            Vec3 last = bolt.pos();
            for (int i = 1; i <= 14; i++) {
                Vec3 next = bolt.pos().add((random.nextDouble() - 0.5) * 1.8, i * 1.3, (random.nextDouble() - 0.5) * 1.8);
                boltLine(last, next, 1.0f, fade);
                if (i % 3 == 0) {
                    Vec3 branch = next.add((random.nextDouble() - 0.5) * 4, -1.2, (random.nextDouble() - 0.5) * 4);
                    boltLine(next, branch, 0.5f, fade);
                }
                last = next;
            }
        }
    }

    private static void boltLine(Vec3 a, Vec3 b, float size, double fade) {
        if (black()) {
            Gizmos.line(a, b, fade(0xE1E1F0, fade * 0.7), 44f * size); // silberner Rand
            Gizmos.line(a, b, fade(0x000000, fade), 30f * size);
        } else {
            Gizmos.line(a, b, fade(0xFFFFFF, fade * 0.3), 48f * size); // Leuchten
            Gizmos.line(a, b, fade(0xFFFFFF, fade), 22f * size);
        }
    }

    /** Dunkle Kuppel über dem Spieler. Nur optisch, die Weltzeit bleibt unverändert. */
    private static void drawDarkSky(Vec3 eye) {
        int sides = 24, rings = 8;
        for (int r = 0; r < rings; r++) {
            double low = Math.toRadians(-4 + r * 94.0 / rings), high = Math.toRadians(-4 + (r + 1) * 94.0 / rings);
            int color = (int) (195 + 55 * r / (double) rings) << 24 | 0x04030A; // oben dunkler
            for (int i = 0; i < sides; i++) {
                double a = i * Math.PI * 2 / sides, b = (i + 1) * Math.PI * 2 / sides;
                quad(dome(eye, a, low), dome(eye, b, low), dome(eye, b, high), dome(eye, a, high), color);
            }
        }
    }

    private static Vec3 dome(Vec3 eye, double around, double up) {
        return eye.add(Math.cos(around) * Math.cos(up) * 100, Math.sin(up) * 100, Math.sin(around) * Math.cos(up) * 100);
    }

    private static void drawMoon(Vec3 eye, double time) {
        Vec3 dir = new Vec3(0.55, 0.45, 0.7).normalize();
        Vec3 side = dir.cross(UP).normalize();
        Vec3 up = side.cross(dir).normalize();
        Vec3 center = eye.add(dir.scale(60));
        disc(center, side, up, 7.5, tint(0x22FFAAD2, 0xE8E8F4));
        disc(center, side, up, 6.0, tint(0x44FFAAD2, 0xE8E8F4));
        disc(center.subtract(dir.scale(0.05)), side, up, 5.0, tint(0xFFFFB4D8, 0xE8E8F4));
        Vec3 front = center.subtract(dir.scale(0.1));
        disc(front.add(side.scale(-1.8)).add(up.scale(1.6)), side, up, 1.0, tint(0xFFF08CC0, 0xAAAABE));
        disc(front.add(side.scale(1.7)).add(up.scale(-0.6)), side, up, 1.4, tint(0xFFF08CC0, 0xAAAABE));
        disc(front.add(side.scale(-0.4)).add(up.scale(-2.4)), side, up, 0.7, tint(0xFFF08CC0, 0xAAAABE));
        for (int i = 0; i < 90; i++) { // Sterne
            double a = i * 2.39996, height = 0.25 + (i * 0.618034 % 1.0) * 0.7;
            Vec3 star = eye.add(new Vec3(Math.cos(a), height, Math.sin(a)).normalize().scale(55));
            double twinkle = 0.55 + 0.45 * Math.sin(time * 3 + i * 1.7);
            Gizmos.line(star, star.add(0, 0.25, 0), fade(0xFFF0F8, twinkle), 1.5f + (float) twinkle * 2);
        }
        for (int i = 0; i < 40; i++) { // Blütenregen
            double fall = (time * 0.12 + i * 0.618034) % 1.0;
            double a = i * 2.39996, r = 3 + i % 7 * 1.5;
            Vec3 at = eye.add(Math.cos(a) * r + Math.sin(time + i) * 0.4, 6 - fall * 8, Math.sin(a) * r);
            petal(at, new Vec3(Math.cos(time * 2 + i), Math.sin(time * 2 + i), 0), new Vec3(0, 0, 1), 0.14, 0.05, PINK);
        }
    }

    private static void disc(Vec3 center, Vec3 side, Vec3 up, double radius, int color) {
        for (int i = 0; i < 32; i += 2) {
            double a = i * Math.PI / 16, b = (i + 1) * Math.PI / 16, c = (i + 2) * Math.PI / 16;
            quad(center, onCircle(center, side, up, radius, a), onCircle(center, side, up, radius, b),
                    onCircle(center, side, up, radius, c), color);
        }
    }

    private static Vec3 onCircle(Vec3 center, Vec3 side, Vec3 up, double radius, double angle) {
        return center.add(side.scale(Math.cos(angle) * radius)).add(up.scale(Math.sin(angle) * radius));
    }

    /** Gefülltes Blütenblatt mit weichem Leuchtrand. */
    private static void petal(Vec3 base, Vec3 along, Vec3 across, double length, double width, int color) {
        Vec3 tip = base.add(along.scale(length));
        Vec3 mid = base.add(along.scale(length * 0.45));
        Vec3 a = mid.add(across.scale(width)), b = mid.subtract(across.scale(width));
        int alpha = color >>> 24;
        quad(base, a, tip, b, tint(alpha * 3 / 4 << 24 | color & 0xFFFFFF, 0x0C0A10));
        color = tint(color, 0xE1E1F0);
        int glow = alpha / 4 << 24 | color & 0xFFFFFF;
        Vec3[] edge = {base, a, tip, b, base};
        for (int i = 0; i < 4; i++) {
            Gizmos.line(edge[i], edge[i + 1], glow, 8f);
            Gizmos.line(edge[i], edge[i + 1], color, 2f);
        }
    }

    /** Gefüllte Fläche, von beiden Seiten sichtbar. */
    private static void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {
        Gizmos.rect(a, b, c, d, GizmoStyle.fill(color));
        Gizmos.rect(d, c, b, a, GizmoStyle.fill(color));
    }

    private static void flower(Vec3 center, double size, int color) {
        for (int i = 0; i < 7; i++) {
            double a = i * Math.PI * 2 / 7;
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
            petal(center, out, out.cross(UP), size, size * 0.3, color);
        }
    }

    private static int fade(int color, double amount) {
        int alpha = (int) (255 * Math.max(0, Math.min(1, amount)));
        return alpha << 24 | color & 0xFFFFFF;
    }

    /** Weiße, wabernde Lichtbänder rund um den Spieler am Himmel. */
    private static void drawSky(Minecraft client, float partial) {
        double time = System.currentTimeMillis() / 1000.0;
        Vec3 center = client.player.getPosition(partial);
        for (int band = 0; band < 3; band++) {
            Vec3 last = null;
            for (int i = 0; i <= 48; i++) {
                double angle = i / 48.0 * Math.PI * 2;
                double wave = Math.sin(angle * 3 + time * 0.6 + band * 2) * 5 + Math.sin(angle * 7 - time + band) * 2;
                double radius = 48 + band * 6 + Math.sin(angle * 5 + time * 0.4) * 4;
                Vec3 point = center.add(Math.cos(angle) * radius, 20 + band * 7 + wave, Math.sin(angle) * radius);
                if (last != null) {
                    Gizmos.line(last, point, 0x30FFFFFF, 14f);
                    Gizmos.line(last, point, 0x80FFFFFF, 6f);
                    Gizmos.line(last, point, 0xFFFFFFFF, 2f);
                }
                last = point;
            }
        }
    }
}
