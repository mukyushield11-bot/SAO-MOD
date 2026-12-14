package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix188: GGO counterpart of the purple "S" tab
 * ({@link StaciaInventoryButton}). A black / sky-blue "G" tab
 * attached to the right edge of the player inventory screen,
 * directly under the S tab. Clicking it opens the GGO CUSTOMIZE
 * GUI (総督府・装備強化施設: gun attachments + enhance / repair)
 * from the inventory, through {@link ModNetwork.OpenGgoPacket}.
 * Shown in survival and creative, like the S tab.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT)
public final class GgoInventoryButton extends AbstractButton {

    private GgoInventoryButton(int x, int y) {
        super(x, y, 20, 20, Component.literal("G"));
        // fix269: locked until シノン at the 総督府 unlocks it.
        setTooltip(Tooltip.create(Component.literal(locked()
                ? "GGOカスタマイズ（未開放：総督府のシノンに話しかけよう）"
                : "GGOカスタマイズ（アタッチメント／強化／修理）")));
    }

    private static boolean locked() {
        var player = Minecraft.getInstance().player;
        return !GgoClientState.unlocked()
                && (player == null || !player.isCreative());
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof InventoryScreen)
                && !(event.getScreen()
                        instanceof CreativeModeInventoryScreen)) {
            return;
        }
        AbstractContainerScreen<?> screen =
                (AbstractContainerScreen<?>) event.getScreen();
        // S tab sits at guiTop + 8 (20 px tall); G goes right under it.
        event.addListener(new GgoInventoryButton(
                screen.getGuiLeft() + screen.getXSize(),
                screen.getGuiTop() + 30));
    }

    @Override
    public void onPress() {
        ModNetwork.CHANNEL.sendToServer(new ModNetwork.OpenGgoPacket(false));
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY,
                                float partialTick) {
        // fix178 GGO palette: smoky black chip, sky-blue frame.
        int bg = isHoveredOrFocused() ? 0xF2143A52 : 0xE80A0E14;
        g.fill(getX(), getY(), getX() + width, getY() + height, bg);
        int frame = locked() ? 0xFF6A737D : 0xFF35B6F2;
        g.fill(getX(), getY(), getX() + width, getY() + 1, frame);
        g.fill(getX(), getY() + height - 1, getX() + width,
                getY() + height, frame);
        g.fill(getX(), getY(), getX() + 1, getY() + height, frame);
        g.fill(getX() + width - 1, getY(), getX() + width,
                getY() + height, frame);
        // Crosshair ticks in the corners, bullet-circle style.
        int tick = 0xFF8FE3FF;
        g.fill(getX() + 2, getY() + 2, getX() + 5, getY() + 3, tick);
        g.fill(getX() + 2, getY() + 2, getX() + 3, getY() + 5, tick);
        g.fill(getX() + width - 5, getY() + 2,
                getX() + width - 2, getY() + 3, tick);
        g.fill(getX() + width - 3, getY() + 2,
                getX() + width - 2, getY() + 5, tick);
        g.fill(getX() + 2, getY() + height - 3,
                getX() + 5, getY() + height - 2, tick);
        g.fill(getX() + 2, getY() + height - 5,
                getX() + 3, getY() + height - 2, tick);
        g.fill(getX() + width - 5, getY() + height - 3,
                getX() + width - 2, getY() + height - 2, tick);
        g.fill(getX() + width - 3, getY() + height - 5,
                getX() + width - 2, getY() + height - 2, tick);
        g.drawCenteredString(Minecraft.getInstance().font,
                "G", getX() + width / 2, getY() + 6, 0xFFF2FAFF);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
