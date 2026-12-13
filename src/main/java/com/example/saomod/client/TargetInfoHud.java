package com.example.saomod.client;

import com.example.saomod.ModItems;
import com.example.saomod.ModSaopItems;
import com.example.saomod.SaoMod;
import com.example.saomod.WeaponCategories;
import com.example.saomod.entity.BossEntity;
import com.example.saomod.item.GunItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * fix156: ステイシア target indicator, top-left (below the 心意 gauge
 * while that is up). Whatever the crosshair is on -- block, mob or
 * dropped item -- shows as a small purple system window with its icon,
 * CLASS, durability and object level. For blocks the object level is
 * the tool tier needed to break / harvest it (e.g. obsidian =
 * Lv.3, diamond pickaxe or better), read from the vanilla
 * needs_*_tool + mineable_with_* tags, with a can / cannot marker for
 * the tool currently in hand. Entities show HP as durability and a
 * threat level from max HP (bosses highest); dropped items reuse the
 * ステイシアの窓 class tiers （神器 38 / ユニーク 36 / SAO・GGO 24 /
 * item 10). Pure client display: no packets, no protocol change.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public final class TargetInfoHud {

    // Purple system-window palette, matching StaciaScreen (fix155).
    private static final int BG = 0xD82A1145;
    private static final int FRAME = 0xFFE14FD8;
    private static final int FRAME_DIM = 0xFF8E2FA8;
    private static final int PANEL = 0xD84A1668;
    private static final int SLOT_BG = 0xC83A1454;
    private static final int TEXT = 0xFFF6E9FF;
    private static final int TEXT_DIM = 0xFFC9A6E8;
    private static final int CYAN = 0xFF35D6F2;
    private static final int GREEN = 0xFF5CF28A;
    private static final int RED = 0xFFFF6B6B;

    private static final int W = 208;
    private static final int H = 62;

    private TargetInfoHud() {
    }

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(new ResourceLocation(SaoMod.MOD_ID,
                        "incarnation_gauge"), "target_info",
                (gui, guiGraphics, partialTick, screenWidth, screenHeight) ->
                        draw(guiGraphics));
    }

    /** One target readout, already resolved to display strings. */
    private record Info(ItemStack icon, AbstractClientPlayer face,
                        String name, String classLine,
                        String durabilityLine, float durabilityFrac,
                        String objectLine, int objectColor) {
    }

    private static void draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui
                || mc.screen != null || !mc.player.isAlive()
                || ClientSetup.isAdsActive()) {
            return;
        }
        Info info = resolve(mc);
        if (info == null) {
            return;
        }
        int x = 8;
        // Sit under the 心意 gauge (8,8,132x30) while it is showing.
        int y = ClientSetup.isIncarnationHudVisible() ? 42 : 8;

        // Panel + double magenta frame + corner brackets.
        g.fill(x, y, x + W, y + H, BG);
        frame(g, x, y, W, H, FRAME_DIM);
        frame(g, x + 2, y + 2, W - 4, H - 4, FRAME);
        g.fill(x, y, x + W, y + 2, 0x66FF8AF2);

        // Icon slot (left), item rendered at 2x, player face for players.
        int sx = x + 6;
        int sy = y + 6;
        g.fill(sx, sy, sx + 36, sy + 36, SLOT_BG);
        frame(g, sx, sy, 36, 36, FRAME_DIM);
        if (info.face() != null) {
            ResourceLocation skin = info.face().getSkinTextureLocation();
            g.blit(skin, sx + 4, sy + 4, 28, 28, 8.0F, 8.0F, 8, 8,
                    64, 64);
            g.blit(skin, sx + 4, sy + 4, 28, 28, 40.0F, 8.0F, 8, 8,
                    64, 64);
        } else if (!info.icon().isEmpty()) {
            g.pose().pushPose();
            g.pose().translate(sx + 2, sy + 2, 0);
            g.pose().scale(2.0F, 2.0F, 1.0F);
            g.renderItem(info.icon(), 0, 0);
            g.pose().popPose();
        } else {
            g.drawString(mc.font, "?", sx + 15, sy + 14, TEXT_DIM, false);
        }

        int tx = x + 48;
        int tw = W - 48 - 8;
        String name = info.name();
        if (mc.font.width(name) > tw) {
            name = mc.font.plainSubstrByWidth(name, tw - 8) + "…";
        }
        g.drawString(mc.font, name, tx, y + 6, TEXT, false);
        g.drawString(mc.font, info.classLine(), tx, y + 17, TEXT_DIM,
                false);
        g.drawString(mc.font, info.durabilityLine(), tx, y + 28, TEXT,
                false);
        // Segmented magenta-to-cyan durability bar (StaciaScreen style).
        int barX = tx;
        int barY = y + 39;
        int barW = tw;
        int segments = 14;
        int segW = barW / segments;
        float frac = Math.max(0.0F, Math.min(1.0F, info.durabilityFrac()));
        for (int i = 0; i < segments; i++) {
            int bx = barX + i * segW;
            boolean lit = (i + 0.5F) / segments <= frac;
            int color = lit
                    ? (i < segments / 2 ? FRAME : CYAN)
                    : 0xFF3A1454;
            g.fill(bx, barY, bx + segW - 1, barY + 4, color);
        }
        // Object level runs the full panel width along the bottom so
        // "オブジェクトLv.3 ダイヤ以上のツルハシ ●可" never truncates.
        String object = info.objectLine();
        if (mc.font.width(object) > W - 12) {
            object = mc.font.plainSubstrByWidth(object, W - 20) + "…";
        }
        g.drawString(mc.font, object, x + 6, y + 47, info.objectColor(),
                false);
    }

    private static void frame(GuiGraphics g, int x, int y, int w, int h,
                              int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static Info resolve(Minecraft mc) {
        HitResult hit = mc.hitResult;
        if (hit == null || hit.getType() == HitResult.Type.MISS) {
            return null;
        }
        if (hit instanceof BlockHitResult blockHit) {
            return blockInfo(mc, blockHit.getBlockPos());
        }
        if (hit instanceof EntityHitResult entityHit) {
            Entity entity = entityHit.getEntity();
            if (entity == mc.player || !entity.isAlive()) {
                return null;
            }
            return entityInfo(entity);
        }
        return null;
    }

    // ---- blocks -----------------------------------------------------

    private static Info blockInfo(Minecraft mc, BlockPos pos) {
        BlockState state = mc.level.getBlockState(pos);
        if (state.isAir()) {
            return null;
        }
        ItemStack icon = new ItemStack(state.getBlock().asItem());
        if (icon.is(Items.AIR)) {
            icon = state.is(Blocks.WATER) ? new ItemStack(Items.WATER_BUCKET)
                    : state.is(Blocks.LAVA)
                            ? new ItemStack(Items.LAVA_BUCKET)
                            : ItemStack.EMPTY;
        }
        float hardness = state.getDestroySpeed(mc.level, pos);
        boolean unbreakable = hardness < 0.0F;

        // Object level = required tool tier (vanilla tags). Obsidian
        // carries needs_diamond_tool + mineable_with_pickaxe -> Lv.3.
        int level;
        String tierName;
        if (unbreakable) {
            level = -1;
            tierName = "破壊不可";
        } else if (state.is(BlockTags.NEEDS_DIAMOND_TOOL)) {
            level = 3;
            tierName = "ダイヤ以上";
        } else if (state.is(BlockTags.NEEDS_IRON_TOOL)) {
            level = 2;
            tierName = "鉄以上";
        } else if (state.is(BlockTags.NEEDS_STONE_TOOL)) {
            level = 1;
            tierName = "石以上";
        } else if (state.requiresCorrectToolForDrops()) {
            level = 0;
            tierName = "木以上";
        } else {
            level = 0;
            tierName = "素手可";
        }
        String tool = state.is(BlockTags.MINEABLE_WITH_PICKAXE) ? "ツルハシ"
                : state.is(BlockTags.MINEABLE_WITH_AXE) ? "斧"
                : state.is(BlockTags.MINEABLE_WITH_SHOVEL) ? "シャベル"
                : state.is(BlockTags.MINEABLE_WITH_HOE) ? "クワ"
                : "";
        int classValue = switch (level) {
            case 3 -> 38;
            case 2 -> 26;
            case 1 -> 18;
            case -1 -> 40;
            default -> 10;
        };
        boolean canHarvest = !unbreakable
                && (!state.requiresCorrectToolForDrops()
                        || mc.player.getMainHandItem()
                                .isCorrectToolForDrops(state)
                        || mc.player.isCreative());
        String objectLine = unbreakable
                ? "オブジェクトLv.- 破壊不可"
                : "オブジェクトLv." + level + " " + tierName
                        + (tool.isEmpty() ? "" : "の" + tool)
                        + (state.requiresCorrectToolForDrops()
                                ? (canHarvest ? " ●可" : " ●不可") : "");
        String durability = unbreakable
                ? "耐久値 ∞（破壊不可）"
                : "耐久値（硬度） " + trim(hardness);
        // Log-ish scale so dirt (0.5) and obsidian (50) both read.
        float frac = unbreakable ? 1.0F
                : (float) Math.min(1.0,
                        Math.log1p(Math.max(0.0F, hardness))
                                / Math.log1p(50.0));
        return new Info(icon, null,
                state.getBlock().getName().getString(),
                "[ CLASS: " + classValue + " ] OBJECT",
                durability, frac, objectLine,
                unbreakable ? RED : canHarvest ? GREEN : TEXT);
    }

    // ---- entities ---------------------------------------------------

    private static Info entityInfo(Entity entity) {
        if (entity instanceof ItemEntity itemEntity) {
            ItemStack stack = itemEntity.getItem();
            int classValue = itemClassValue(stack);
            String durability = stack.isDamageableItem()
                    ? "耐久値 " + (stack.getMaxDamage()
                            - stack.getDamageValue())
                            + " / " + stack.getMaxDamage()
                    : "耐久値 ∞";
            float frac = stack.isDamageableItem()
                    ? 1.0F - (float) stack.getDamageValue()
                            / stack.getMaxDamage()
                    : 1.0F;
            return new Info(stack, null,
                    stack.getHoverName().getString()
                            + (stack.getCount() > 1
                                    ? " ×" + stack.getCount() : ""),
                    "[ CLASS: " + classValue + " ] "
                            + itemCategory(stack),
                    durability, frac,
                    "オブジェクトLv." + (classValue
                            + stack.getEnchantmentTags().size() * 2), TEXT);
        }

        ItemStack icon = entityIcon(entity);
        AbstractClientPlayer face = entity instanceof AbstractClientPlayer p
                ? p : null;
        boolean boss = entity instanceof BossEntity;
        MobCategory category = entity.getType().getCategory();
        String classLabel = boss ? "BOSS"
                : entity instanceof Player ? "PLAYER"
                : switch (category) {
                    case MONSTER -> "MONSTER";
                    case CREATURE, WATER_CREATURE, UNDERGROUND_WATER_CREATURE,
                            AXOLOTLS, WATER_AMBIENT, AMBIENT -> "CREATURE";
                    default -> "OBJECT";
                };
        int classValue = boss ? 38
                : entity instanceof Player ? 24
                : category == MobCategory.MONSTER ? 24 : 10;

        String durability;
        float frac;
        int objectLevel;
        if (entity instanceof LivingEntity living) {
            float hp = Math.max(0.0F, living.getHealth());
            float max = Math.max(1.0F, living.getMaxHealth());
            durability = "耐久値（HP） " + trim(hp) + " / " + trim(max);
            frac = hp / max;
            objectLevel = boss ? 6
                    : max > 300 ? 6
                    : max > 100 ? 5
                    : max > 40 ? 4
                    : max > 20 ? 3
                    : max > 10 ? 2 : 1;
        } else {
            durability = "耐久値 -";
            frac = 1.0F;
            objectLevel = 1;
        }
        return new Info(icon, face,
                entity.getDisplayName().getString(),
                "[ CLASS: " + classValue + " ] " + classLabel,
                durability, frac,
                "オブジェクトLv." + objectLevel
                        + (boss ? " ボス" : ""), TEXT);
    }

    /** Spawn-egg icon for mobs (boss eggs included), same-name item
     *  for vehicles etc., empty when neither exists. */
    private static ItemStack entityIcon(Entity entity) {
        SpawnEggItem egg = SpawnEggItem.byId(entity.getType());
        if (egg != null) {
            return new ItemStack(egg);
        }
        ResourceLocation typeId =
                ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (typeId != null) {
            Item eggItem = ForgeRegistries.ITEMS.getValue(
                    new ResourceLocation(typeId.getNamespace(),
                            typeId.getPath() + "_spawn_egg"));
            if (eggItem != null && eggItem != Items.AIR) {
                return new ItemStack(eggItem);
            }
            Item sameName = ForgeRegistries.ITEMS.getValue(typeId);
            if (sameName != null && sameName != Items.AIR) {
                return new ItemStack(sameName);
            }
        }
        return ItemStack.EMPTY;
    }

    // ---- dropped-item class tiers (same as StaciaScreen fix155) -----

    private static String itemCategory(ItemStack stack) {
        if (WeaponCategories.isUniqueItem(stack)) {
            return "UNIQUE";
        }
        if (WeaponCategories.isShinkiNoGlow(stack)
                || stack.is(ModItems.RADIANT_LIGHT.get())) {
            return "SHINKI";
        }
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id != null && ModSaopItems.CATEGORY.containsKey(id.getPath())) {
            return "SAO";
        }
        if (stack.getItem() instanceof GunItem) {
            return "GGO";
        }
        return "ITEM";
    }

    private static int itemClassValue(ItemStack stack) {
        return switch (itemCategory(stack)) {
            case "SHINKI" -> 38;
            case "UNIQUE" -> 36;
            case "SAO", "GGO" -> 24;
            default -> 10;
        };
    }

    private static String trim(float v) {
        return v == Math.floor(v) ? Integer.toString((int) v)
                : String.format("%.1f", v);
    }
}
