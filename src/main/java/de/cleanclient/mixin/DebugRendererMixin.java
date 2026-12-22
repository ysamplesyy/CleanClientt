package de.cleanclient.mixin;

import de.cleanclient.Cosmetics;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zeichnet die Cosmetics bei jedem Bild statt nur 20-mal pro Sekunde. */
@Mixin(DebugRenderer.class)
public abstract class DebugRendererMixin {
    @Inject(method = "emitGizmos", at = @At("TAIL"), require = 0)
    private void cleanclient$cosmetics(Frustum frustum, double x, double y, double z, float partial, CallbackInfo info) {
        Cosmetics.frame(partial);
    }
}
