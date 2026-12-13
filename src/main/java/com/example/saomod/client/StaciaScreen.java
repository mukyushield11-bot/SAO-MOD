package com.example.saomod.client;

import com.example.saomod.ModItems;
import com.example.saomod.ModSaopItems;
import com.example.saomod.WeaponCategories;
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
        } else if (WeaponCategories.isUniqueItem(stack)) {
            // fix95: ユニークアイテム category + dedicated skill.
            lines.add(WeaponCategories.uniqueItemLine());
            String desc = id == null ? "" : switch (id.getPath()) {
                case "elucidator", "dark_repulser" ->
                        "右長押し=ソードスキル「ヴォーパル・ストライク」。エリュシデータ+ダークリパルサーの二刀流では右長押し=「スターバーストストリーム」16連撃";
                case "lambent_light" -> "右長押し=専用ソードスキル「スター・スプラッシュ」8連撃（中段3突き→下段往復→斜め斬り上げ→上段2突き）";
                case "sweep_saber" -> "右長押し=ソードスキル「水平斬り」";
                case "liberator_sword" ->
                        "剣単体では右長押し=ソードスキル「ヴォーパル・ストライク」。リベレイターの盾と両方装備ではガード保持でソードスキル「神聖剣」20秒カウンター状態（敵の攻撃を無効化して反撃）、盾は構えると大きく表示される";
                case "macuahuitl" -> "右長押し=専用ソードスキル「マザーズロザリオ」11連撃";
                case "variable_sickle" -> "ソードスキルなし。右長押しで溜めて投げる→貫通して手元に戻る（鎌）";
                default -> "右長押し=ソードスキル";
            };
            lines.add(Component.literal(desc));
        } else if (stack.getItem() instanceof AbilitySwordItem
                || stack.getItem() instanceof AbilityBowItem
                || stack.is(ModItems.SCORCHING_FLAME_BOW.get())
                || stack.is(ModItems.TWIN_WING_BLADE.get())) {
            String desc = id == null ? "" : switch (id.getPath()) {
                case "night_sky_sword" -> "右長押し=武装完全支配術（鋭さ/耐久エンチャント+黒枝拘束）、発動中X=記憶解放術（拘束強化）。スニーク+右長押し=ソードスキル「サイクロン」（旋回斬り）";
                case "blue_rose_sword", "red_rose_sword" -> "右長押し=武装完全支配術（薔薇の枝で氷結拘束、青→赤に変化）、発動中X=記憶解放術";
                case "time_piercing_sword" -> "右長押し=武装完全支配術「斬撃が残る/未来を斬る」、発動中X=記憶解放術「過去を斬る」（周囲5m）";
                case "heaven_piercing_sword" -> "右長押し=武装完全支配術（左クリック即着弾光線）、発動中X=記憶解放術（不動で無造作光線、自傷あり）";
                case "scorching_flame_bow" -> "常時フレイムの弓。X=武装完全支配術（無限+フレイム、射撃で火矢9本アローレイン+1本ホーミング）。記憶解放術なし";
                case "fragrant_olive_sword" -> "X=武装完全支配術（ホーミング花弁、通常攻撃不可）。右クリック=花の盾。記憶解放術なし";
                case "black_lily_sword" -> "右長押し=武装完全支配術（攻撃↑・敵ウィザー・自分再生）、発動中X=記憶解放術（再生なし・防御無視・素早さ↑）";
                case "twin_wing_blade" -> "両手必須。X=武装完全支配術（攻撃↑）、発動中X=記憶解放術（ファンネル、HP3秒に1）";
                case "frost_scale_whip" -> "右長押し=長リーチ攻撃。X=記憶解放術「本来の蛇の呼び覚まし」（自動追尾で標的・ドロップを引き寄せる）";
                case "radiant_light" -> "右長押し=マザーズロザリオ+バフ30秒。X=スーパーアカウント001:ステイシア（範囲選択してY上下）";
                case "annihilate_ray" -> "通常攻撃不可。持つとチャージ、完了後右長押し=スーパーアカウント002:ソルス。心意中X=ヘカートⅡ化（無限・威力50）";
                case "verduras_anima" -> "右長押し=スーパーアカウント003:テラリア（再生・攻撃↑・空きオフハンドにトーテム）";
                case "silvary_eternity" -> "X=形状変化（剣/刀/レイピア/杖）。右長押し=形態別ソードスキル";
                default -> "概念装備: 右長押し=武装完全支配術、発動中にX=記憶解放術";
            };
            lines.add(Component.literal("神器: " + desc));
            lines.add(Component.literal(
                    "クールタイム: 武装完全支配術60秒 / 記憶解放術5分"
                            + "（クリエイティブは無し）"));
        }
        if (id != null && ModSaopItems.CATEGORY.containsKey(id.getPath())
                && !WeaponCategories.isUniqueItem(stack)) {
            lines.add(Component.literal("SAOP武器 / カテゴリ: "
                    + ModSaopItems.CATEGORY.get(id.getPath())));
            // fix116: 片手直剣は階層スキル名を表示
            String skill = switch (id.getPath()) {
                case "small_sword", "short_sword", "bronze_sword" ->
                        "右長押し=ソードスキル「ソニックリープ」（上段突進・上方向可）";
                case "steel_blade", "anneal_blade" ->
                        "右長押し=ソードスキル「バーチカル・アーク」2連撃";
                case "elven_stout_sword", "sword_of_eventide",
                        "sword_of_volupta" ->
                        "右長押し=ソードスキル「シャープネイル」3連撃";
                case "queens_knightsword" ->
                        "右長押し=ソードスキル「バーチカル・スクエア」4連撃";
                case "stout_brand" ->
                        "大剣枠。右長押し=ソードスキル「カスケード」（単発上段斬り）";
                case "zanbatou" ->
                        "大剣枠。右長押し=ソードスキル「トーレント」（柄打撃で弾き飛ばす）";
                case "greatsword" ->
                        "大剣枠。右長押し=ソードスキル「カタラクト」上段斬り2連撃";
                case "object_eraser" ->
                        "大剣枠。右長押し=ソードスキル「アバランシュ」（上段ダッシュ斬り下ろし）";
                case "plain_rapier", "iron_rapier",
                        "wooden_rapier", "stone_rapier" ->
                        "右長押し=ソードスキル「リニアー」";
                case "steel_rapier", "guards_rapier",
                        "vanilla_iron_rapier" ->
                        "右長押し=ソードスキル「パラレル・スティング」2連突き";
                case "wind_fleuret", "taran_village_rapier",
                        "diamond_rapier" ->
                        "右長押し=ソードスキル「ニュートロン」5連撃";
                case "chivalric_rapier", "wintry_stroke",
                        "netherite_rapier" ->
                        "右長押し=ソードスキル「フラッシング・ペネトレイター」（助走8m必要）";
                case "nodachi" ->
                        "大剣枠。右長押し=ソードスキル「バックラッシュ」（回転水平斬り、背後の敵に大ダメージ）";
                case "katana", "muramasa", "masamune" ->
                        "刀。右長押し=ソードスキル「絶空」（単発重斬撃）";
                case "dojigiri_yasutsuna" ->
                        "刀。右長押し=ソードスキル「辻風」（高速突進斬り、アンデッド特効）";
                case "onimaru_kunitsuna" ->
                        "刀。右長押し=ソードスキル「緋扇」（扇状の炎斬り）";
                case "mikazuki_munechika" ->
                        "刀。右長押し=ソードスキル「幻月」3連撃";
                case "odenta_mitsuyo" ->
                        "刀。右長押し=ソードスキル「旋車」（回転斬り）";
                case "juzumaru_tsunetsugu" ->
                        "刀。右長押し=ソードスキル「浮舟」（打ち上げ斬り＋小回復）";
                case "scimitar", "cutlass" ->
                        "曲刀。右長押し=ソードスキル「リーパー」（振りかぶって斬る基本技）";
                case "talwar", "saber_of_santaram_knights" ->
                        "曲刀。右長押し=ソードスキル「フェル・クレセント」（高速突進斬り）";
                case "pale_edge" ->
                        "曲刀。右長押し=ソードスキル「トレブル・サイズ」（回転しながら3連続範囲攻撃）";
                case "harsh_hatchet" ->
                        "斧。右長押し=ソードスキル「蒼風斬」（右上から斬り下ろす単発斜め斬り）。スニーク+右長押し=左下からの抜き打ち斬り上げ";
                case "smith_hammer", "bronze_hammer", "iron_hammer",
                        "solingen_hammer" ->
                        "鍛冶道具（攻撃力低め）。リズベットの金床UIのハンマースロットに入れて加工（加工ごとに耐久-1）。右2秒長押し=ソードスキル「鍛冶撃」（強く溜めて叩く重撃）";
                case "smart_lance", "guard_lance" ->
                        "槍。右長押し=ソードスキル「フェイタル・スラスト」（踏み込み突き＋先端の衝撃波）";
                case "cross_spear", "jumonji_yari" ->
                        "槍。右長押し=ソードスキル「ヘリカル・トワイス」（前進回転攻撃2連撃）";
                case "guilty_thorn" ->
                        "槍。右長押し=ソードスキル「リヴォーブ・アーツ」（回転前進3連撃→叩き付け）";
                case "flag_of_valor" ->
                        "設置型オブジェクト（ソードスキルなし）。設置すると300m以内に耐性バフ。ギルド設定するとメンバーに耐性・攻撃力上昇・素早さバフ。/guild create <名前> でギルド作成、スニーク+右クリック（手ぶら）で旗にギルド設定";
                case "mate_chopper" ->
                        "専用ソードスキル「ラピッドバイト」5連撃。人を斬るほど成長（攻撃力3→10）";
                default -> "liberator_shield".equals(id.getPath())
                        ? "リベレイターの剣と両方装備でソードスキル「神聖剣」が使える（構えると盾が大きく表示される）。単体では通常の盾。剣だけの時は「ヴォーパル・ストライク」"
                        : "右長押し=ソードスキル（近くの敵へ自動で飛びかかる）";
            };
            lines.add(Component.literal(skill));
        }
        if (id != null && "muramasa_f9_pink".equals(id.getPath())) {
            lines.add(Component.literal(
                    "右長押し=ソードスキル「バーチカル・スクエア」4連撃"));
        }
        if (id != null && "nosada_n2".equals(id.getPath())) {
            lines.add(Component.literal(
                    "右長押し=ソードスキル「フォトン・スラッシュ」"));
        }
        if (stack.getItem() instanceof SilvaryEternityItem) {
            SilvaryEternityItem.Form form = SilvaryEternityItem.formOf(stack);
            lines.add(Component.literal("形態: " + form.label
                    + "（Xキーで剣→刀→レイピア→杖を切替）"));
            lines.add(Component.literal("形態補正: 攻撃"
                    + String.format("%+.1f", form.damageDelta)
                    + " / 速度" + String.format("%.1f", 4.0F + form.speedModifier)
                    + " / リーチ+" + String.format("%.1f", form.reachBonus)
                    + switch (form) {
                        case SWORD -> " / バーチカルスクエア";
                        case KATANA -> " / 絶空";
                        case RAPIER -> " / スター・スプラッシュ8連撃";
                        case STAFF -> " / ソードゴーレム召喚";
                    }));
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
