package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.network.ModNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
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
 * fix155: purple "S" tab attached to the right edge of the player
 * inventory screen. Clicking it opens ステイシアの窓 through the
 * existing {@link ModNetwork.OpenStaciaPacket}. No protocol change.
 *
 * fix504: the S mark is Underworld-only (in UW, E opens the
 * inventory/Stacia window with the S-tracing gesture). Outside UW
 * the tab is hidden; the window's functions stay reachable via
 * the V key / SAO menu until they move to each world's UI.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT)
public final class StaciaInventoryButton extends AbstractButton {

    private StaciaInventoryButton(int x, int y) {
        super(x, y, 20, 20, Component.literal("S"));
        setTooltip(net.minecraft.client.gui.components.Tooltip.create(
                Component.literal("ステイシアの窓")));
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof InventoryScreen)
                && !(event.getScreen()
                        instanceof CreativeModeInventoryScreen)) {
            return;
        }
        net.minecraft.client.Minecraft mc =
                net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null
                || !com.example.saomod.world.WorldKind
                        .staciaVisible(mc.player)) {
            return;
        }
        AbstractContainerScreen<?> screen =
                (AbstractContainerScreen<?>) event.getScreen();
        event.addListener(new StaciaInventoryButton(
                screen.getGuiLeft() + screen.getXSize(),
                screen.getGuiTop() + 8));
    }

    @Override
    public void onPress() {
        // fix445: close the inventory first so the S traced in the
        // air (server-side, 0.8 s) is visible before the window
        // opens.
        net.minecraft.client.Minecraft.getInstance().setScreen(null);
        ModNetwork.CHANNEL.sendToServer(new ModNetwork.OpenStaciaPacket());
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY,
                                float partialTick) {
        int bg = isHoveredOrFocused() ? 0xF2A81E9E : 0xE84A1668;
        g.fill(getX(), getY(), getX() + width, getY() + height, bg);
        int frame = 0xFFE14FD8;
        g.fill(getX(), getY(), getX() + width, getY() + 1, frame);
        g.fill(getX(), getY() + height - 1, getX() + width,
                getY() + height, frame);
        g.fill(getX(), getY(), getX() + 1, getY() + height, frame);
        g.fill(getX() + width - 1, getY(), getX() + width,
                getY() + height, frame);
        g.drawCenteredString(
                net.minecraft.client.Minecraft.getInstance().font,
                "S", getX() + width / 2, getY() + 6, 0xFFF6E9FF);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
