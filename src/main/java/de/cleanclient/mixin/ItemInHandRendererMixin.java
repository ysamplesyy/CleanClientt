package de.cleanclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.cleanclient.ModuleRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Sanfte Lauf-Animation: Hand und Schwert schwingen beim Gehen und Sprinten mit. */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    private static float cleanclient$amount;
    private static double cleanclient$phase;
    private static long cleanclient$last;

    @ModifyVariable(method = "renderHandsWithItems", at = @At("HEAD"), argsOnly = true, require = 0)
    private PoseStack cleanclient$walk(PoseStack pose) {
        var player = Minecraft.getInstance().player;
        if (player == null || !ModuleRegistry.isEnabled("Walk Animation")) return pose;
        long now = System.nanoTime();
        float delta = Math.min(0.05f, (now - cleanclient$last) / 1_000_000_000f);
        cleanclient$last = now;
        double speed = Math.hypot(player.getDeltaMovement().x, player.getDeltaMovement().z);
        float target = player.onGround() ? (float) Math.min(1.3, speed * 6) : 0;
        cleanclient$amount += (target - cleanclient$amount) * Math.min(1, delta * 8);
        cleanclient$phase += delta * (player.isSprinting() ? 11 : 8);
        double swing = Math.sin(cleanclient$phase);
        pose.translate(swing * 0.035 * cleanclient$amount,
                (Math.abs(Math.cos(cleanclient$phase)) - 0.6) * 0.045 * cleanclient$amount,
                0.02 * cleanclient$amount);
        return pose;
    }
}
