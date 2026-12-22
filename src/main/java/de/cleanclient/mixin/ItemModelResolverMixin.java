package de.cleanclient.mixin;

import de.cleanclient.ModuleRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Zeigt das eigene Schwert in der Hand als Anime Sword. Das Item selbst bleibt unverändert. */
@Mixin(ItemModelResolver.class)
public abstract class ItemModelResolverMixin {
    @ModifyVariable(method = "updateForTopItem", at = @At("HEAD"), argsOnly = true, require = 0)
    private ItemStack cleanclient$animeSword(ItemStack value, ItemStackRenderState state, ItemStack item,
            ItemDisplayContext context, Level level, ItemOwner owner, int seed) {
        boolean inHand = context.firstPerson()
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        if (!inHand || owner == null || owner != Minecraft.getInstance().player
                || !value.is(ItemTags.SWORDS) || !ModuleRegistry.isEnabled("Anime Sword")) return value;
        ItemStack copy = value.copy();
        copy.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("cleanclient", "anime_sword"));
        return copy;
    }
}
