package com.example.saomod.item;

import com.example.saomod.block.WeaponDisplayBlock;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * fix491: display fixture item. Placement checks the whole
 * footprint (wide / tall fixtures need every cell free and
 * supported, tabletop included) before the anchor is placed.
 */
public class WeaponDisplayBlockItem extends BlockItem {

    public WeaponDisplayBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    protected boolean canPlace(BlockPlaceContext context,
                               BlockState state) {
        if (!super.canPlace(context, state)) {
            return false;
        }
        if (!(getBlock() instanceof WeaponDisplayBlock display)) {
            return true;
        }
        return WeaponDisplayBlock.canPlaceFootprint(context.getLevel(),
                context.getClickedPos(), state, display.kind());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip,
                                TooltipFlag flag) {
        if (!(getBlock() instanceof WeaponDisplayBlock display)) {
            return;
        }
        String line = switch (display.kind()) {
            case PEDESTAL -> "剣を台座に刺して飾る";
            case ROTATING_PEDESTAL -> "剣を刺してゆっくり回す";
            case RACK -> "武器を横置きで1本飾る（リズベット武具店の陳列台）";
            case TWO_TIER_RACK -> "武器を横置きで2本飾る";
            case VERTICAL_STAND -> "目線の高さに2本飾る";
            case TABLETOP_STAND -> "机の上に置ける小さい武器掛け";
            case WALL_MOUNT -> "壁に武器を1本掛ける";
            case WALL_RAIL -> "壁に武器を3段掛ける";
            case WALL_HOOK -> "壁に武器を斜めに1本掛ける";
            case SHOWCASE_COUNTER -> "ガラスケースに武器を1本飾る";
            case SHOWCASE_VERTICAL -> "ガラスケースに武器を立てて飾る";
            case SHOWCASE_CUBE -> "ガラスケースに小物を飾る";
            case EXTENSION -> "";
        };
        if (!line.isEmpty()) {
            tooltip.add(Component.literal(line)
                    .withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.literal(display.kind().acceptAll
                        ? "右クリックで入れる／取り出す"
                        : "武器を持って右クリックで飾る／空手で外す")
                .withStyle(ChatFormatting.DARK_GRAY));
        if (!display.kind().wall) {
            tooltip.add(Component.literal("机の上にも置ける")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
