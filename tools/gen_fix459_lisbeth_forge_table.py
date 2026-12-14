#!/usr/bin/env python3
"""fix459: リズベットの金床 -> リズベットの鍛冶台 (display name only).

Registry id lisbeth_anvil is kept so existing worlds/items keep working.
SAO weapon crafting is done at this forge table: stated in the item
tooltip and the forge screen guidance.
"""
import pathlib

ROOT = pathlib.Path(__file__).resolve().parent.parent

REPLACEMENTS = {
    "src/main/resources/assets/saomod/lang/ja_jp.json": [
        ("リズベットの金床", "リズベットの鍛冶台"),
    ],
    "src/main/resources/assets/saomod/lang/en_us.json": [
        ("Lisbeth's Anvil", "Lisbeth's Forge Table"),
    ],
    "src/main/java/com/example/saomod/item/HammerItem.java": [
        ("リズベットの金床の加工に必要", "リズベットの鍛冶台でのSAO武器クラフトに必要"),
    ],
    "src/main/java/com/example/saomod/ability/SkillTree.java": [
        ("リズベットの金床", "リズベットの鍛冶台"),
    ],
    "src/main/java/com/example/saomod/client/LisbethAnvilScreen.java": [
        ('"置いた物は金床の上に表示"', '"SAO武器クラフトはこの鍛冶台で"'),
        ("リズベットの金床", "リズベットの鍛冶台"),
    ],
    "src/main/java/com/example/saomod/block/LisbethAnvilBlock.java": [
        ('"アイテムと素材を金床に置いて"', '"アイテムと素材を鍛冶台に置いて"'),
        ("リズベットの金床", "リズベットの鍛冶台"),
    ],
}

for rel, pairs in REPLACEMENTS.items():
    path = ROOT / rel
    text = path.read_text(encoding="utf-8")
    for old, new in pairs:
        text = text.replace(old, new)
    path.write_text(text, encoding="utf-8")
    assert "リズベットの金床" not in text, rel
    assert "Lisbeth's Anvil" not in text, rel

# Item tooltip stating SAO weapon crafting happens here (idempotent).
mod_items = ROOT / "src/main/java/com/example/saomod/ModItems.java"
text = mod_items.read_text(encoding="utf-8")
if "fix459" not in text:
    text = text.replace(
        "import net.minecraft.tags.BlockTags;",
        "import java.util.List;\n"
        "import net.minecraft.network.chat.Component;\n"
        "import net.minecraft.tags.BlockTags;\n"
        "import net.minecraft.world.item.ItemStack;\n"
        "import net.minecraft.world.item.TooltipFlag;\n"
        "import net.minecraft.world.level.Level;\n"
        "import org.jetbrains.annotations.Nullable;",
        1)
    text = text.replace(
        """    public static final RegistryObject<Item> LISBETH_ANVIL = ITEMS.register("lisbeth_anvil",
            () -> new BlockItem(ModBlocks.LISBETH_ANVIL.get(), new Item.Properties()));""",
        """    // fix459: display name リズベットの鍛冶台 (id kept for save
    // compatibility). SAO weapon crafting is done at this table.
    public static final RegistryObject<Item> LISBETH_ANVIL = ITEMS.register("lisbeth_anvil",
            () -> new BlockItem(ModBlocks.LISBETH_ANVIL.get(), new Item.Properties()) {
                @Override
                public void appendHoverText(ItemStack stack, @Nullable Level level,
                                            List<Component> tooltip, TooltipFlag flag) {
                    tooltip.add(Component.literal("SAO武器のクラフトはこの鍛冶台で")
                            .withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            });""",
        1)
    mod_items.write_text(text, encoding="utf-8")
assert "SAO武器のクラフトはこの鍛冶台で" in mod_items.read_text(encoding="utf-8")
print("fix459 ok")
