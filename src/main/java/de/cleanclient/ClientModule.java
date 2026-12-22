package de.cleanclient;

public final class ClientModule {
    public final String name;
    public final String category;
    public boolean enabled;
    public boolean favorite;
    /** GLFW key code; 0 means unbound. */
    public int keyCode;
    public double range = 3.0;
    public double minFallHeight = 3.0;
    public int delayMs = 50;
    /** Tick interval for inventory automation actions. */
    public int delayTicks = 4;
    /** Auto Eat food-level threshold (0-20). */
    public int hungerThreshold = 10;
    /** Screen-space target marker scale; visual only, never changes game hitboxes. */
    public double visualHitboxSize = 1.5;
    /** Vanilla flight speed multiplier, used only when the server/world grants flight. */
    public double flySpeed = 0.05;
    /** HUD layout values; used by Render-category modules. */
    public int guiX = -1;
    public int guiY = -1;
    public int hudX = 8;
    public int hudY = 8;
    public int hudAlpha = 210;
    public int hudColor = 0x62B6FF;

    public ClientModule(String name, String category) {
        this.name = name;
        this.category = category;
    }
}
