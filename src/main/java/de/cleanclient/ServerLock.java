package de.cleanclient;

import net.minecraft.client.Minecraft;

/** Compatibility helper: modules are no longer restricted to singleplayer.
 * Individual actions still follow vanilla/server permissions and validation. */
public final class ServerLock {
    private ServerLock() {}

    public static boolean allowed(Minecraft client) {
        return true;
    }
}
