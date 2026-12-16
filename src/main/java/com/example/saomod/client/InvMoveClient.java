package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.Input;
import net.minecraft.util.Mth;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * fix189: E opens the SAO menu instead of the inventory, and the
 * player can keep moving while a menu/inventory is open (InvMove
 * style).
 *
 * <p>E handling: vanilla opens the inventory screen from the
 * inventory keybind; {@link ScreenEvent.Opening} swaps that screen
 * for {@link SaoMenuScreen} when the inventory key is physically
 * held (so programmatic opens from other UI keep working). The
 * menu's 装備 entry opens the real inventory through
 * {@link #openVanillaInventory()}, which bypasses the swap. E
 * inside the SAO menu closes it (SaoMenuScreen.keyPressed); E
 * inside the vanilla inventory keeps its vanilla close behaviour.
 *
 * <p>Movement (fix199, after the supplied InvMove jar): InvMove
 * hooks the moment right after vanilla updates the movement
 * input (LocalPlayer.aiStep -&gt; Input.tick) and re-runs that
 * update from the raw physical key state, because key-mapping
 * state alone is cleared/ignored while a screen is open -- the
 * fix189 approach of only setDown()-ing the mappings at client
 * tick END did not move the player in the SAO menu. Forge's
 * {@link MovementInputUpdateEvent} fires at exactly that point,
 * so while the SAO menu or any container screen (inventory,
 * chest, crafting, ステイシアの窓, ...) is open, the input
 * fields are overwritten from the hardware key state there
 * (InvMove's inputTickRaw equivalent), and the mappings are also
 * synced so sprint logic later in aiStep sees the sprint key.
 * Text fields (creative search, anvil rename, ...) disable it so
 * typing WASD does not walk the player. On screen close the
 * mappings are re-synced to the physical state so nothing sticks.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT)
public final class InvMoveClient {

    /** Set while the SAO menu itself opens the vanilla inventory. */
    private static boolean allowVanillaInventory;

    private InvMoveClient() {
    }

    /** Open the real inventory (creative variant in creative mode),
     *  bypassing the E-key SAO menu swap once. */
    public static void openVanillaInventory() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        allowVanillaInventory = true;
        if (mc.player.isCreative()) {
            mc.setScreen(new CreativeModeInventoryScreen(mc.player,
                    mc.player.connection.enabledFeatures(),
                    mc.options.operatorItemsTab().get()));
        } else {
            mc.setScreen(new InventoryScreen(mc.player));
        }
        allowVanillaInventory = false;
    }

    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        Screen screen = event.getNewScreen();
        if (!(screen instanceof InventoryScreen)
                && !(screen instanceof CreativeModeInventoryScreen)) {
            return;
        }
        if (allowVanillaInventory) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        // Only the inventory key (E) is rerouted to the SAO menu;
        // opens from buttons/other mods stay vanilla.
        if (mc.player != null && mc.level != null
                && physicallyDown(mc, mc.options.keyInventory)) {
            // fix512: UW has no inventory/menu concept; E opens
            // the belongings sheet instead.
            event.setNewScreen(com.example.saomod.world.WorldKind
                    .of(mc.player) == com.example.saomod.world
                    .WorldKind.UNDERWORLD
                    ? new UwSheetScreen() : new SaoMenuScreen());
        }
    }

    /**
     * InvMove-style input overwrite: runs inside LocalPlayer.aiStep
     * immediately after Input.tick(), before the movement is
     * consumed, so WASD/jump/sneak/sprint work while the SAO menu
     * (or a container screen) is open and being mouse-operated.
     */
    @SubscribeEvent
    public static void onMovementInputUpdate(
            MovementInputUpdateEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen == null
                || event.getEntity() != mc.player) {
            return;
        }
        if (!isMovableScreen(mc.screen)
                || textFieldFocused(mc.screen)) {
            return;
        }
        // Sprint handling later in aiStep reads keySprint.isDown().
        syncMovementKeys(mc);
        var options = mc.options;
        Input input = event.getInput();
        input.up = physicallyDown(mc, options.keyUp);
        input.down = physicallyDown(mc, options.keyDown);
        input.left = physicallyDown(mc, options.keyLeft);
        input.right = physicallyDown(mc, options.keyRight);
        input.forwardImpulse = impulse(input.up, input.down);
        input.leftImpulse = impulse(input.left, input.right);
        input.jumping = physicallyDown(mc, options.keyJump);
        input.shiftKeyDown = physicallyDown(mc, options.keyShift);
        if (mc.player.isMovingSlowly()) {
            float sneakSpeed = Mth.clamp(0.3F + EnchantmentHelper
                    .getSneakingSpeedBonus(mc.player), 0.0F, 1.0F);
            input.leftImpulse *= sneakSpeed;
            input.forwardImpulse *= sneakSpeed;
        }
    }

    private static float impulse(boolean positive, boolean negative) {
        if (positive == negative) {
            return 0.0F;
        }
        return positive ? 1.0F : -1.0F;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        // START so the mappings are already correct when the player
        // ticks; END keeps them correct for rendering/other readers.
        if (event.phase != TickEvent.Phase.START
                && event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen == null) {
            return;
        }
        if (isMovableScreen(mc.screen) && !textFieldFocused(mc.screen)) {
            syncMovementKeys(mc);
        }
    }

    @SubscribeEvent
    public static void onScreenClosing(ScreenEvent.Closing event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !isMovableScreen(event.getScreen())) {
            return;
        }
        // Re-sync to hardware so a key released while the screen was
        // open does not leave the player walking after close, and a
        // key still held keeps walking seamlessly.
        syncMovementKeys(mc);
    }

    private static boolean isMovableScreen(Screen screen) {
        return screen instanceof SaoMenuScreen
                || screen instanceof AbstractContainerScreen;
    }

    private static boolean textFieldFocused(Screen screen) {
        if (screen.getFocused() instanceof EditBox editBox
                && editBox.isFocused()) {
            return true;
        }
        for (var child : screen.children()) {
            if (child instanceof EditBox editBox && editBox.isFocused()) {
                return true;
            }
        }
        return false;
    }

    private static void syncMovementKeys(Minecraft mc) {
        var options = mc.options;
        for (KeyMapping mapping : new KeyMapping[] {
                options.keyUp, options.keyDown, options.keyLeft,
                options.keyRight, options.keyJump, options.keyShift,
                options.keySprint}) {
            mapping.setDown(physicallyDown(mc, mapping));
        }
    }

    private static boolean physicallyDown(Minecraft mc,
                                          KeyMapping mapping) {
        InputConstants.Key key = mapping.getKey();
        long window = mc.getWindow().getWindow();
        return switch (key.getType()) {
            case KEYSYM -> InputConstants.isKeyDown(window, key.getValue());
            case MOUSE -> GLFW.glfwGetMouseButton(window, key.getValue())
                    == GLFW.GLFW_PRESS;
            // Scancode bindings cannot be polled by token; keep the
            // mapping's own state rather than forcing it off.
            case SCANCODE -> mapping.isDown();
        };
    }
}
