package com.example.saomod.ability;

import com.example.saomod.SaoMod;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.village.VillagerTradesEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix227: エンチャント制限＋制作系の素材返却。
 *
 * <p>エンチャントは制作スキル《付与》（Bキーで手持ちにランダム
 * 付与）だけから付ける。そのためバニラの経路を封じる:
 * <ul>
 *   <li>エンチャントテーブルはクラフト不可
 *       （data/minecraft/recipes/enchanting_table.json を
 *       forge:conditional の常時falseで上書き）で、既に設置されて
 *       いる物（村など）も右クリックで開けない</li>
 *   <li>エンチャント本はルート（レアチェスト・釣り・モブ等）から
 *       出ない（loot/NoEnchantedBooksModifier のグローバル
 *       ルートモディファイアが全ルートテーブルから除去）し、
 *       司書の取引からも消す</li>
 *   <li>金床ではエンチャント本の合成と、エンチャント済み同士の
 *       合成（レベル上げ）ができない。素材修理・改名は従来通り</li>
 * </ul>
 * クリエイティブはテスト用に制限を免除する。
 *
 * <p>制作系5段階（かけだし10%〜マスタースミス40%）は、作業台
 * （2x2含む）でクラフトしたときに確率で使用した素材が全部残る。
 * イベントは素材が消費される前に発火するので、素材のコピーを
 * 返却する形になる。容器が残る素材（牛乳入りバケツ等）は
 * 容器と二重にならないよう返却対象から除く。
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class CraftingAndEnchantRules {

    private CraftingAndEnchantRules() {}

    /** 制作系: クラフト時に確率で素材が残る。 */
    @SubscribeEvent
    public static void onItemCrafted(
            PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || player.isCreative()) {
            return;
        }
        int chance = SkillTree.craftRefundChance(player);
        if (chance <= 0
                || player.getRandom().nextInt(100) >= chance) {
            return;
        }
        Container grid = event.getInventory();
        boolean refunded = false;
        for (int i = 0; i < grid.getContainerSize(); i++) {
            ItemStack ingredient = grid.getItem(i);
            if (ingredient.isEmpty()
                    || !ingredient.getCraftingRemainingItem()
                            .isEmpty()) {
                continue;
            }
            ItemStack back = ingredient.copy();
            back.setCount(1);
            if (!player.getInventory().add(back)) {
                player.drop(back, false);
            }
            refunded = true;
        }
        if (refunded) {
            player.displayClientMessage(Component.literal(
                    "制作の腕前で素材が残った！"), true);
        }
    }

    /** 金床: エンチャント本の合成・エンチャント済み同士の合成は不可。 */
    @SubscribeEvent
    public static void onAnvilUpdate(AnvilUpdateEvent event) {
        if (event.getPlayer() != null
                && event.getPlayer().isCreative()) {
            return;
        }
        ItemStack left = event.getLeft();
        ItemStack right = event.getRight();
        boolean book = right.is(Items.ENCHANTED_BOOK);
        boolean mergeEnchanted = left.isEnchanted()
                && right.isEnchanted();
        if (book || mergeEnchanted) {
            event.setCanceled(true);
        }
    }

    /** 既に設置されているエンチャントテーブルも開けない。 */
    @SubscribeEvent
    public static void onRightClickBlock(
            PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide
                || event.getEntity().isCreative()
                || !event.getLevel().getBlockState(event.getPos())
                        .is(Blocks.ENCHANTING_TABLE)) {
            return;
        }
        event.setCanceled(true);
        if (event.getEntity() instanceof ServerPlayer player) {
            player.displayClientMessage(Component.literal(
                    "エンチャントテーブルは使えない"
                            + "（制作スキル《付与》で付ける）"), true);
        }
    }

    /** 司書の取引からエンチャント本を消す。 */
    @SubscribeEvent
    public static void onVillagerTrades(VillagerTradesEvent event) {
        for (var listings : event.getTrades().values()) {
            listings.removeIf(listing -> listing.getClass()
                    .getSimpleName().contains("EnchantedBook"));
        }
    }
}
