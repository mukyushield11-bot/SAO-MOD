package com.example.saomod.client;

import com.example.saomod.ModItems;
import com.example.saomod.ModSaopItems;
import com.example.saomod.item.AbilityBowItem;
import com.example.saomod.item.AbilitySwordItem;
import com.example.saomod.item.BlueRoseSwordItem;
import com.example.saomod.item.GunItem;
import com.example.saomod.item.RedRoseSwordItem;
import com.example.saomod.item.SilvaryEternityItem;
import com.example.saomod.menu.StaciaMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * fix22 ステイシアの窓 screen: SAO menu style, drawn entirely in code
 * (translucent panel + teal frame, no texture). Left: the single
 * inspection slot + player inventory (real container slots). Right:
 * details of the placed item -- vanilla tooltip lines (name, attributes,
 * enchantments, durability) plus MOD-specific info (gun stats / ammo,
 * SAOP category, arts, rose counters).
 */
public class StaciaScreen extends AbstractContainerScreen<StaciaMenu> {

    private static final int PANEL = 0xC80A1420;
    private static final int FRAME = 0xFF2EE6C8;
    private static final int SLOT_BG = 0x80333F4A;

    private int scrollLines;

    public StaciaScreen(StaciaMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 340;
        imageHeight = 224;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick,
                            int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, PANEL);
        // Teal frame + title underline (SAO menu look).
        g.fill(x, y, x + imageWidth, y + 2, FRAME);
        g.fill(x, y + imageHeight - 2, x + imageWidth, y + imageHeight, FRAME);
        g.fill(x, y, x + 2, y + imageHeight, FRAME);
        g.fill(x + imageWidth - 2, y, x + imageWidth, y + imageHeight, FRAME);
        g.fill(x + 10, y + 22, x + imageWidth - 10, y + 23, 0x662EE6C8);
        // Inspection slot backdrop (bigger than the 16px item).
        int sx = x + StaciaMenu.SLOT_X;
        int sy = y + StaciaMenu.SLOT_Y;
        g.fill(sx - 5, sy - 5, sx + 21, sy + 21, SLOT_BG);
        g.fill(sx - 5, sy - 5, sx + 21, sy - 4, FRAME);
        g.fill(sx - 5, sy + 20, sx + 21, sy + 21, FRAME);
        g.fill(sx - 5, sy - 5, sx - 4, sy + 21, FRAME);
        g.fill(sx + 20, sy - 5, sx + 21, sy + 21, FRAME);
        // Inventory slot backdrops.
        for (int i = 1; i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            g.fill(x + slot.x - 1, y + slot.y - 1,
                    x + slot.x + 17, y + slot.y + 17, SLOT_BG);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 12, 8, 0xFF2EE6C8, false);
        g.drawString(font, Component.literal("アイテム詳細"),
                120, 30, 0xFFBFEFE6, false);
        // Wrapped detail lines, mouse-wheel scrollable (long tooltips
        // would otherwise push the MOD info off the panel).
        List<net.minecraft.util.FormattedCharSequence> wrapped = new java.util.ArrayList<>();
        for (Component line : detailLines(menu.staciaStack())) {
            wrapped.addAll(font.split(line, imageWidth - 132));
        }
        int maxScroll = Math.max(0, wrapped.size() - 7);
        scrollLines = Math.max(0, Math.min(scrollLines, maxScroll));
        int ly = 44;
        for (int i = scrollLines; i < wrapped.size() && ly <= INV_LABEL_Y; i++) {
            g.drawString(font, wrapped.get(i), 120, ly, 0xFFE8F4F2, false);
            ly += 10;
        }
        if (maxScroll > 0) {
            g.drawString(font, Component.literal("ホイールでスクロール"),
                    120, INV_LABEL_Y + 2, 0xFF7FA8A0, false);
        }
    }

    private static final int INV_LABEL_Y = 116;

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        scrollLines -= (int) Math.signum(delta);
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }

    /** Detail lines for the placed item (empty slot -> hint). */
    private List<Component> detailLines(ItemStack stack) {
        List<Component> lines = new ArrayList<>();
        if (stack.isEmpty()) {
            lines.add(Component.literal("スロットにアイテムを1個置くと")
                    .withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("詳細が表示されます。")
                    .withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("置いたまま閉じても消えません。")
                    .withStyle(ChatFormatting.DARK_GRAY));
            return lines;
        }
        // Vanilla tooltip: name, enchantments, attributes, durability,
        // plus each item's own hover text (magazine, rose counter...).
        lines.addAll(stack.getTooltipLines(
                minecraft != null ? minecraft.player : null,
                TooltipFlag.NORMAL));
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id != null) {
            lines.add(Component.literal(id.toString())
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        if (stack.isDamageableItem()) {
            lines.add(Component.literal("耐久: "
                    + (stack.getMaxDamage() - stack.getDamageValue())
                    + " / " + stack.getMaxDamage()));
        }
        // Attribute summary (main hand) if the tooltip did not cover it.
        var modifiers = stack.getAttributeModifiers(EquipmentSlot.MAINHAND);
        modifiers.forEach((attribute, modifier) -> {
            if (modifier.getOperation()
                    == AttributeModifier.Operation.ADDITION
                    && modifier.getAmount() != 0) {
                lines.add(Component.literal(
                        Component.translatable(attribute.getDescriptionId())
                                .getString() + ": "
                                + String.format("%+.1f", modifier.getAmount()))
                        .withStyle(ChatFormatting.BLUE));
            }
        });
        // ---- MOD-specific info ----
        if (stack.getItem() instanceof GunItem gun
                && gun.gunClass() != GunItem.GunClass.LIGHTBLADE) {
            lines.add(Component.literal("GGO銃 / " + gun.gunClass()
                    + " / スコープ: " + gun.scopeType()));
            lines.add(Component.literal("威力: " + gun.gunDamage()
                    + " / 連射間隔: " + gun.intervalTicks() + "tick"
                    + " / 弾倉: " + GunItem.magazineOf(stack)
                    + "/" + gun.magazineSize()));
            lines.add(Component.literal(
                    "右長押し=ADS / 左=射撃 / R=リロード"
                            + (gun.scopeType() == GunItem.ScopeType.HIGH
                                    ? " / ホイール・Z=倍率 / Shift=息止め" : "")));
            lines.add(Component.literal(
                    "移動中はバレットサークルがずれ・拡がります。"
                            + "静止・しゃがみ・ADS・息止めで収束。"));
        } else if (stack.getItem() instanceof AbilitySwordItem
                || stack.getItem() instanceof AbilityBowItem) {
            lines.add(Component.literal(
                    "概念装備: 右長押し=武装完全支配術、"
                            + "発動中にX=記憶解放術"));
            lines.add(Component.literal(
                    "クールタイム: 武装完全支配術60秒 / 記憶解放術5分"
                            + "（クリエイティブは無し）"));
        }
        if (id != null && ModSaopItems.CATEGORY.containsKey(id.getPath())) {
            lines.add(Component.literal("SAOP武器 / カテゴリ: "
                    + ModSaopItems.CATEGORY.get(id.getPath())));
            lines.add(Component.literal(
                    "右長押し=ソードスキル（近くの敵へ自動で飛びかかる）"));
        }
        if (stack.getItem() instanceof SilvaryEternityItem) {
            SilvaryEternityItem.Form form = SilvaryEternityItem.formOf(stack);
            lines.add(Component.literal("形態: " + form.label
                    + "（Cキーで剣→刀→槍→鎌を切替）"));
            lines.add(Component.literal("形態補正: 攻撃"
                    + String.format("%+.1f", form.damageDelta)
                    + " / 速度" + String.format("%.1f", 4.0F + form.speedModifier)
                    + " / リーチ+" + String.format("%.1f", form.reachBonus)
                    + (form == SilvaryEternityItem.Form.SCYTHE
                            ? " / 鎌は周囲にも半分ダメージ" : "")));
        }
        if (stack.is(ModItems.BLUE_ROSE_SWORD.get())) {
            lines.add(Component.literal("赤薔薇化まで: "
                    + (int) BlueRoseSwordItem.getCounter(stack)
                    + " / " + (int) BlueRoseSwordItem.THRESHOLD));
        }
        if (stack.is(ModItems.RED_ROSE_SWORD.get())
                && stack.hasTag()
                && stack.getTag().contains(RedRoseSwordItem.TAG_REVERT_TIME)
                && minecraft != null && minecraft.level != null) {
            long remain = stack.getTag().getLong(RedRoseSwordItem.TAG_REVERT_TIME)
                    - minecraft.level.getGameTime();
            lines.add(Component.literal("青薔薇に戻るまで: あと"
                    + Math.max(0, remain / 20) + "秒"));
        }
        lines.add(Component.literal(
                "心意: 2分以上の戦闘継続で自動発動、"
                        + "20秒以上戦闘が途切れると解除")
                .withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }
}
