package de.cleanclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.Blocks;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.GizmoStyle;

public final class ModuleRegistry {
    private ModuleRegistry() {}
    public static final List<ClientModule> MODULES = new ArrayList<>(List.of(
        new ClientModule("Auto Inv Totem", "Utility"),
        new ClientModule("Auto Refill", "Utility"),
        new ClientModule("Auto Armor", "Utility"),
        new ClientModule("Auto Eat", "Utility"),
        new ClientModule("Fly", "Utility"),
        new ClientModule("Auto Mace", "Combat"),
        new ClientModule("Fast Crystal", "Combat"),
        new ClientModule("Fast Place", "Utility"),
        new ClientModule("Double Anchor", "Combat"),
        new ClientModule("Shield Breaker", "Combat"),
        new ClientModule("Stun Slam", "Combat"),
        new ClientModule("Auto Crystal", "Combat"),
        new ClientModule("Auto Swap", "Combat"),
        new ClientModule("Bigger Hitboxes", "Render"),
        new ClientModule("Player ESP", "Render"),
        new ClientModule("Anime Sword", "Cosmetics"),
        new ClientModule("Walk Animation", "Cosmetics"),
        new ClientModule("Aura Sky", "Cosmetics"),
        new ClientModule("Kill Lightning", "Cosmetics"),
        new ClientModule("Kill Sounds", "Cosmetics"),
        new ClientModule("Menu Voice", "Cosmetics"),
        new ClientModule("Lotus Halo", "Cosmetics"),
        new ClientModule("Sakura Wings", "Cosmetics"),
        new ClientModule("Lotus Steps", "Cosmetics"),
        new ClientModule("Blossom Slash", "Cosmetics"),
        new ClientModule("Bloom Kill", "Cosmetics"),
        new ClientModule("Pink Moon", "Cosmetics"),
        new ClientModule("Black Theme", "Cosmetics")
    ));

    static {
        getModule("Player ESP").range = 64.0;
        getModule("Auto Crystal").range = 5.0;
        getModule("Bigger Hitboxes").range = 6.0;
    }

    /** Client-side expansion used by local targeting. The server keeps its own hitboxes. */
    public static double hitboxExpansion(Player target) {
        Minecraft client = Minecraft.getInstance();
        ClientModule module = getModule("Bigger Hitboxes");
        if (!module.enabled || client.player == null || target == null || target == client.player
                || client.player.distanceTo(target) > module.range) return 0.0;
        return Math.max(0.0, Math.min(1.5, (module.visualHitboxSize - 1.0) * 0.3));
    }

    private static boolean eating;
    private static long lastArmorActionTick = -100L;
    private static long lastRefillActionTick = -100L;
    private static InventoryScreen totemScreen;
    private static long lastAutoCrystalTick = -100L;
    // One coordinator owns all automatic hotbar selection. This prevents helpers
    // from fighting over the selected slot and avoids overwriting manual changes.
    private static int assistPreviousSlot = -1;
    private static int assistAppliedSlot = -1;
    private static boolean assistManualOverride;
    private static boolean flyApplied;
    private static boolean flyWasFlying;
    private static float flyOriginalSpeed;
    private static final boolean[] WAS_DOWN = new boolean[GLFW.GLFW_KEY_LAST + 1];

    public static void tick(Minecraft client) {
        if (client.player == null || client.getWindow() == null) {
            assistPreviousSlot = -1;
            assistAppliedSlot = -1;
            assistManualOverride = false;
            return;
        }
        long window = client.getWindow().handle();
        for (ClientModule module : MODULES) {
            int key = module.keyCode;
            if (key <= 0 || key >= WAS_DOWN.length) continue;
            boolean down = GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS;
            // Do not toggle modules while the user is typing in a screen or chat.
            if (client.screen == null && down && !WAS_DOWN[key]) {
                module.enabled = !module.enabled;
                ConfigStore.save();
            }
            WAS_DOWN[key] = down;
        }

        runPermissionBasedFly(client);

        if (!ServerLock.allowed(client)) {
            restoreCombatAssistSlot(client);
            return;
        }
        if (client.level != null) drawBoxes(client);

        // Inventory actions are deliberately performed only while the player inventory is open.
        if (client.gameMode == null) return;

        runAutoTotem(client);
        if (isEnabled("Fast Place")) ((de.cleanclient.mixin.MinecraftAccessor) client).cleanclient$setRightClickDelay(0);

        // Combat helpers only select a hotbar item; they do not aim or attack.
        if (client.screen == null) {
            runCombatItemSelection(client);
            runAutoCrystal(client);
        } else {
            restoreCombatAssistSlot(client);
        }

        runAutoEat(client);

        if (client.screen instanceof InventoryScreen) {
            long tick = client.player.level().getGameTime();
            if (isEnabled("Auto Refill") && tick - lastRefillActionTick >= getModule("Auto Refill").delayTicks) {
                refillHotbar(client);
                lastRefillActionTick = tick;
            }
            if (isEnabled("Auto Armor")) equipBestArmorPiece(client);
        }
    }


    /**
     * Chooses at most one contextual hotbar item per tick. Priority is shield breaker,
     * mace assists, Auto Crystal, Fast Crystal, anchor, then generic auto-swap.
     */
    private static void runCombatItemSelection(Minecraft client) {
        var player = client.player;
        int desired = -1;

        if (isEnabled("Shield Breaker") && client.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof Player target && target != player
                && target.isBlocking()
                && player.distanceTo(target) <= getModule("Shield Breaker").range) {
            desired = findHotbarItem(client, "_axe");
        }

        // Stun Slam: im Fall zuerst die Axt, wenn das Ziel blockt, danach die Mace.
        if (desired < 0 && isEnabled("Stun Slam") && client.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof Player target && target.isBlocking()
                && player.getDeltaMovement().y < 0.0
                && player.distanceTo(target) <= getModule("Stun Slam").range) {
            desired = findHotbarItem(client, "_axe");
        }

        if (desired < 0 && client.hitResult instanceof EntityHitResult hit
                && hit.getEntity() != player) {
            double distance = player.distanceTo(hit.getEntity());
            ClientModule mace = getModule("Auto Mace");
            ClientModule stun = getModule("Stun Slam");
            boolean falling = player.fallDistance >= 0.0f && player.getDeltaMovement().y < 0.0;
            if (isEnabled("Auto Mace") && distance <= mace.range
                    && player.fallDistance >= mace.minFallHeight && falling) {
                desired = findHotbarItem(client, "mace");
            } else if (isEnabled("Stun Slam") && !isEnabled("Auto Mace")
                    && distance <= stun.range && player.fallDistance >= stun.minFallHeight && falling) {
                desired = findHotbarItem(client, "mace");
            }
        }

        if (desired < 0 && isEnabled("Auto Crystal") && client.hitResult instanceof BlockHitResult hit) {
            var pos = hit.getBlockPos();
            ClientModule module = getModule("Auto Crystal");
            double distanceSq = player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            var state = client.level.getBlockState(pos);
            if (distanceSq <= module.range * module.range
                    && (state.is(Blocks.OBSIDIAN) || state.is(Blocks.BEDROCK))) {
                desired = findHotbarItem(client, "end_crystal");
            }
        }

        if (desired < 0 && isEnabled("Fast Crystal") && client.hitResult instanceof BlockHitResult hit) {
            var pos = hit.getBlockPos();
            ClientModule module = getModule("Fast Crystal");
            double distanceSq = player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            var state = client.level.getBlockState(pos);
            if (distanceSq <= module.range * module.range
                    && (state.is(Blocks.OBSIDIAN) || state.is(Blocks.BEDROCK))) {
                desired = findHotbarItem(client, "end_crystal");
            }
        }

        if (desired < 0 && isEnabled("Double Anchor") && client.hitResult instanceof BlockHitResult hit) {
            var pos = hit.getBlockPos();
            ClientModule module = getModule("Double Anchor");
            double distanceSq = player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            if (distanceSq <= module.range * module.range) {
                var state = client.level.getBlockState(pos);
                if (state.is(Blocks.RESPAWN_ANCHOR)) {
                    desired = findHotbarItem(client, "minecraft.glowstone");
                } else if (state.is(Blocks.OBSIDIAN) || state.is(Blocks.BEDROCK)) {
                    desired = findHotbarItem(client, "respawn_anchor");
                }
            }
        }

        if (desired < 0 && isEnabled("Auto Swap")) {
            ClientModule module = getModule("Auto Swap");
            if (client.hitResult instanceof EntityHitResult hit && hit.getEntity() != player
                    && player.distanceTo(hit.getEntity()) <= module.range) {
                desired = hit.getEntity() instanceof Player target && target.isBlocking()
                        ? findHotbarItem(client, "_axe") : findHotbarItem(client, "_sword");
            } else if (client.hitResult instanceof BlockHitResult hit) {
                var pos = hit.getBlockPos();
                if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)
                        <= module.range * module.range) {
                    desired = findHotbarItem(client, "_pickaxe");
                }
            }
        }

        // Respect a manual hotbar change and keep the assist from immediately taking
        // control back while the same target/condition remains active.
        if (assistPreviousSlot >= 0 && assistAppliedSlot >= 0
                && player.getInventory().getSelectedSlot() != assistAppliedSlot) {
            assistPreviousSlot = -1;
            assistAppliedSlot = -1;
            assistManualOverride = true;
        }

        if (desired >= 0) {
            if (assistManualOverride) return;
            if (assistPreviousSlot < 0) assistPreviousSlot = player.getInventory().getSelectedSlot();
            player.getInventory().setSelectedSlot(desired);
            assistAppliedSlot = desired;
        } else {
            restoreCombatAssistSlot(client);
            assistManualOverride = false;
        }
    }

    /**
     * Places an End Crystal through vanilla's normal use-on-block path. The server
     * still validates the placement; this does not bypass collision or server rules.
     */
    private static void runAutoCrystal(Minecraft client) {
        if (!isEnabled("Auto Crystal") || client.level == null
                || !(client.hitResult instanceof BlockHitResult hit)) return;

        var player = client.player;
        if (player.isSpectator()) return;
        var pos = hit.getBlockPos();
        ClientModule module = getModule("Auto Crystal");
        double distanceSq = player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        var state = client.level.getBlockState(pos);
        if (distanceSq > module.range * module.range
                || !(state.is(Blocks.OBSIDIAN) || state.is(Blocks.BEDROCK))) return;

        // Crystal placement requires the two blocks above the base to be clear.
        if (!client.level.getBlockState(pos.above()).isAir()
                || !client.level.getBlockState(pos.above(2)).isAir()) return;
        // Do not repeatedly send placement attempts when a crystal already occupies
        // the intended spawn space. This is a local check; vanilla/server rules still apply.
        AABB spawnSpace = new AABB(pos.getX(), pos.getY() + 1.0, pos.getZ(),
                pos.getX() + 1.0, pos.getY() + 3.0, pos.getZ() + 1.0);
        if (!client.level.getEntitiesOfClass(EndCrystal.class, spawnSpace).isEmpty()) return;
        if (!player.getMainHandItem().is(Items.END_CRYSTAL)) return;

        long now = player.level().getGameTime();
        if (now - lastAutoCrystalTick < module.delayTicks) return;
        client.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit);
        lastAutoCrystalTick = now;
    }

    private static void restoreCombatAssistSlot(Minecraft client) {
        if (assistPreviousSlot >= 0) {
            // Restore only if the player has not manually selected another hotbar slot.
            if (assistAppliedSlot >= 0 && client.player.getInventory().getSelectedSlot() == assistAppliedSlot) {
                client.player.getInventory().setSelectedSlot(assistPreviousSlot);
            }
            assistPreviousSlot = -1;
            assistAppliedSlot = -1;
        }
    }

    private static int findHotbarItem(Minecraft client, String itemNamePart) {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = client.player.getInventory().getItem(slot);
            if (!stack.isEmpty() && stack.getItem().getDescriptionId().toLowerCase(java.util.Locale.ROOT)
                    .contains(itemNamePart) && !stack.is(Items.GLOWSTONE_DUST)) return slot;
        }
        return -1;
    }

    private static ClientModule getModule(String name) {
        return MODULES.stream().filter(m -> m.name.equals(name)).findFirst().orElseThrow();
    }


    /**
     * Flight helper for worlds/servers that explicitly grant flight (Creative, Spectator,
     * or server-authorized flight). It does not spoof movement packets or bypass anticheat.
     */
    private static void runPermissionBasedFly(Minecraft client) {
        if (client.player == null) { flyApplied = false; return; }
        var abilities = client.player.getAbilities();
        boolean enabled = isEnabled("Fly") && ServerLock.allowed(client) && abilities.mayfly;
        if (enabled) {
            if (!flyApplied) {
                flyWasFlying = abilities.flying;
                flyOriginalSpeed = abilities.getFlyingSpeed();
                flyApplied = true;
            }
            abilities.flying = true;
            double configured = getModule("Fly").flySpeed;
            abilities.setFlyingSpeed((float) Math.max(0.01, Math.min(0.20, configured)));
        } else if (flyApplied) {
            abilities.flying = flyWasFlying;
            abilities.setFlyingSpeed(flyOriginalSpeed);
            flyApplied = false;
        }
    }

    public static boolean isEnabled(String name) {
        return MODULES.stream().anyMatch(m -> m.name.equals(name) && m.enabled);
    }


    /**
     * Holds the use key while eating. A single useItem call is not enough, because
     * the game stops eating as soon as the use key is not held down.
     */
    private static void runAutoEat(Minecraft client) {
        boolean wantsFood = isEnabled("Auto Eat") && client.screen == null
                && client.player.getFoodData().getFoodLevel() <= getModule("Auto Eat").hungerThreshold
                && client.player.getMainHandItem().has(DataComponents.FOOD);
        if (wantsFood) {
            client.options.keyUse.setDown(true);
            eating = true;
        } else if (eating) {
            client.options.keyUse.setDown(false);
            eating = false;
        }
    }

    /** ESP und größere Hitboxen als Rahmen, nur optisch. */
    private static void drawBoxes(Minecraft client) {
        ClientModule esp = getModule("Player ESP");
        ClientModule box = getModule("Bigger Hitboxes");
        for (Player other : client.level.players()) {
            if (other == client.player) continue;
            double distance = client.player.distanceTo(other);
            if (esp.enabled && distance <= esp.range) {
                Gizmos.cuboid(other.getBoundingBox(), GizmoStyle.stroke(0xFFFF9CC6)).setAlwaysOnTop();
            }
            if (box.enabled && distance <= box.range) {
                Gizmos.cuboid(other.getBoundingBox().inflate(0.3), GizmoStyle.stroke(0xAAFFE38A)).setAlwaysOnTop();
            }
        }
    }

    /** Öffnet das Inventar, legt ein Totem in die Zweithand und schließt es im nächsten Tick. */
    private static void runAutoTotem(Minecraft client) {
        if (totemScreen != null) {
            if (client.screen == totemScreen) client.setScreen(null);
            totemScreen = null;
            return;
        }
        var player = client.player;
        if (!isEnabled("Auto Inv Totem") || player.isSpectator() || player.isCreative() || !player.isAlive()
                || player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)
                || !player.getInventory().contains(new ItemStack(Items.TOTEM_OF_UNDYING))) return;
        if (client.screen == null) {
            totemScreen = new InventoryScreen(player);
            client.setScreen(totemScreen);
            moveTotemToOffhand(client);
        } else if (client.screen instanceof InventoryScreen) {
            moveTotemToOffhand(client);
        }
    }

    private static void moveTotemToOffhand(Minecraft client) {
        var player = client.player;
        var menu = player.inventoryMenu;
        // Player inventory menu slot 45 is the offhand slot.
        if (!menu.getSlot(45).getItem().isEmpty() && menu.getSlot(45).getItem().is(Items.TOTEM_OF_UNDYING)) return;
        for (int slot = 0; slot < menu.slots.size(); slot++) {
            if (slot == 45) continue;
            if (menu.getSlot(slot).hasItem() && menu.getSlot(slot).getItem().is(Items.TOTEM_OF_UNDYING)) {
                client.gameMode.handleInventoryMouseClick(menu.containerId, slot, 40, ClickType.SWAP, player);
                return;
            }
        }
    }

    /**
     * Equips at most one better armor piece every few ticks while the player inventory
     * is open. It uses ordinary PICKUP inventory clicks, so the server validates it.
     */
    private static void equipBestArmorPiece(Minecraft client) {
        var player = client.player;
        var menu = player.inventoryMenu;
        if (!menu.getCarried().isEmpty()) return;

        long now = player.level().getGameTime();
        if (now - lastArmorActionTick < getModule("Auto Armor").delayTicks) return;

        // Player inventory menu slots: helmet 5, chestplate 6, leggings 7, boots 8.
        int[] armorMenuSlots = {5, 6, 7, 8};
        EquipmentSlot[] equipmentSlots = {
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
        };

        for (int i = 0; i < armorMenuSlots.length; i++) {
            int targetSlot = armorMenuSlots[i];
            ItemStack current = menu.getSlot(targetSlot).getItem();
            double currentScore = armorScore(current);
            int bestSource = -1;
            double bestScore = currentScore;

            // Main inventory only; hotbar items are left untouched.
            for (int source = 9; source <= 35; source++) {
                ItemStack candidate = menu.getSlot(source).getItem();
                if (candidate.isEmpty()) continue;
                Equippable equippable = candidate.get(DataComponents.EQUIPPABLE);
                if (equippable == null || equippable.slot() != equipmentSlots[i]) continue;
                double score = armorScore(candidate);
                if (score > bestScore + 0.01) {
                    bestScore = score;
                    bestSource = source;
                }
            }

            if (bestSource >= 0) {
                // Pick up candidate, swap with armor slot, return old armor to source.
                client.gameMode.handleInventoryMouseClick(menu.containerId, bestSource, 0, ClickType.PICKUP, player);
                client.gameMode.handleInventoryMouseClick(menu.containerId, targetSlot, 0, ClickType.PICKUP, player);
                client.gameMode.handleInventoryMouseClick(menu.containerId, bestSource, 0, ClickType.PICKUP, player);
                lastArmorActionTick = now;
                return;
            }
        }
    }

    /**
     * Approximate vanilla armor ranking. Material tier is the main factor; remaining
     * durability breaks ties so nearly-broken pieces are less attractive.
     */
    private static double armorScore(ItemStack stack) {
        if (stack.isEmpty() || stack.get(DataComponents.EQUIPPABLE) == null) return -1.0;
        String id = stack.getItem().getDescriptionId().toLowerCase(java.util.Locale.ROOT);
        double tier = 0.0;
        if (id.contains("netherite")) tier = 600.0;
        else if (id.contains("diamond")) tier = 500.0;
        else if (id.contains("iron")) tier = 400.0;
        else if (id.contains("chainmail")) tier = 350.0;
        else if (id.contains("copper")) tier = 300.0;
        else if (id.contains("golden")) tier = 250.0;
        else if (id.contains("turtle")) tier = 220.0;
        else if (id.contains("leather")) tier = 200.0;
        else tier = 100.0;

        double durability = stack.isDamageableItem()
                ? 100.0 * (stack.getMaxDamage() - stack.getDamageValue()) / Math.max(1, stack.getMaxDamage())
                : 100.0;
        return tier + durability / 1000.0;
    }

    private static void refillHotbar(Minecraft client) {
        var player = client.player;
        var menu = player.inventoryMenu;
        for (int hotbar = 0; hotbar < 9; hotbar++) {
            int hotbarMenuSlot = 36 + hotbar;
            if (menu.getSlot(hotbarMenuSlot).hasItem()) continue;
            for (int source = 9; source <= 35; source++) {
                var stack = menu.getSlot(source).getItem();
                if (!stack.isEmpty()) {
                    client.gameMode.handleInventoryMouseClick(menu.containerId, source, hotbar, ClickType.SWAP, player);
                    break;
                }
            }
        }
    }
}
