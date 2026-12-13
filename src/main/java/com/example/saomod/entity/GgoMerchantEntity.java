package com.example.saomod.entity;

import com.example.saomod.ModAttachmentItems;
import com.example.saomod.ModGunItems;
import com.example.saomod.ModItems;
import com.example.saomod.item.GunAttachmentItem;
import com.example.saomod.item.GunItem;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.RegistryObject;

/**
 * fix166: 総督府 (SBC Glocken) shop NPC. Three kinds stand in the
 * governor's-office tower hall and in city shop buildings:
 * WEAPON sells every GGO gun (+ ヘカートⅡ, which had no acquisition
 * route before), AMMO sells every ammo type, ITEM exchanges valuables
 * for クレジット (the GGO currency item) and sells supplies / armour.
 * Prices are placeholders. Trading uses the vanilla merchant screen.
 *
 * <p>Peaceful, invulnerable, never despawns, and stays at its counter
 * (no stroll goal) so shops cannot empty out.
 */
public class GgoMerchantEntity extends PathfinderMob implements Merchant {

    public enum Kind {
        WEAPON, AMMO, ITEM;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Kind byId(String id) {
            for (Kind kind : values()) {
                if (kind.id().equals(id)) {
                    return kind;
                }
            }
            return WEAPON;
        }
    }

    private static final EntityDataAccessor<Integer> DATA_KIND =
            SynchedEntityData.defineId(GgoMerchantEntity.class,
                    EntityDataSerializers.INT);

    @Nullable
    private Player tradingPlayer;
    @Nullable
    private MerchantOffers offers;

    public GgoMerchantEntity(EntityType<? extends PathfinderMob> type,
                             Level level) {
        super(type, level);
        setInvulnerable(true);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        refreshHeldItem();
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_KIND, Kind.WEAPON.ordinal());
    }

    public Kind kind() {
        int ordinal = entityData.get(DATA_KIND);
        Kind[] kinds = Kind.values();
        return ordinal >= 0 && ordinal < kinds.length
                ? kinds[ordinal] : Kind.WEAPON;
    }

    public void setKind(Kind kind) {
        entityData.set(DATA_KIND, kind.ordinal());
        offers = null;
        refreshHeldItem();
    }

    private void refreshHeldItem() {
        Item held = switch (kind()) {
            case WEAPON -> ModGunItems.AK47.get();
            case AMMO -> ModGunItems.AMMO_556.get();
            case ITEM -> ModItems.CREDIT.get();
        };
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(held));
        setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    public Component getName() {
        if (hasCustomName()) {
            return super.getName();
        }
        return Component.translatable(
                "merchant.saomod." + kind().id());
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (isAlive() && tradingPlayer == null) {
            getLookControl().setLookAt(player, 30.0F, 30.0F);
            setTradingPlayer(player);
            openTradingScreen(player, getName(), 1);
            playSound(SoundEvents.VILLAGER_TRADE, 0.8F, 1.0F);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source,
                        float amount) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("MerchantKind", kind().id());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("MerchantKind")) {
            setKind(Kind.byId(tag.getString("MerchantKind")));
        }
    }

    // ------------------------------------------------------------ Merchant

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        tradingPlayer = player;
    }

    @Nullable
    @Override
    public Player getTradingPlayer() {
        return tradingPlayer;
    }

    @Override
    public MerchantOffers getOffers() {
        if (offers == null) {
            offers = buildOffers(kind());
        }
        return offers;
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {
        this.offers = offers;
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        playSound(SoundEvents.VILLAGER_YES, 0.8F, 1.0F);
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {
        if (!level().isClientSide
                && getAmbientSound() != null
                && random.nextInt(5) == 0) {
            playSound(SoundEvents.VILLAGER_TRADE, 0.8F, 1.0F);
        }
    }

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.VILLAGER_YES;
    }

    @Override
    public boolean isClientSide() {
        return level().isClientSide;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.VILLAGER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(
            net.minecraft.world.damagesource.DamageSource source) {
        return SoundEvents.VILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.VILLAGER_DEATH;
    }

    // ------------------------------------------------------------ offers

    private static MerchantOffer sell(Item result, int count, int credits) {
        return new MerchantOffer(
                new ItemStack(ModItems.CREDIT.get(), credits),
                new ItemStack(result, count), 9999, 0, 0.0F);
    }

    private static MerchantOffer exchange(Item cost, int costCount,
                                          int credits) {
        return new MerchantOffer(new ItemStack(cost, costCount),
                new ItemStack(ModItems.CREDIT.get(), credits),
                9999, 0, 0.0F);
    }

    /** Placeholder credit prices by gun class. */
    private static int gunPrice(GunItem gun) {
        return switch (gun.gunClass()) {
            case HANDGUN -> 12;
            case SMG -> 18;
            case SHOTGUN -> 20;
            case ASSAULT_RIFLE -> 24;
            case BATTLE_RIFLE -> 28;
            case LIGHTBLADE -> 30;
            case LMG -> 32;
            case GRENADE_LAUNCHER -> 36;
            case SNIPER -> 40;
            case ANTIMATERIEL -> 56;
        };
    }

    private static MerchantOffers buildOffers(Kind kind) {
        MerchantOffers offers = new MerchantOffers();
        switch (kind) {
            case WEAPON -> {
                // fix258: offers grouped by gun category.
                for (RegistryObject<Item> obj
                        : ModGunItems.gunsByCategory()) {
                    Item item = obj.get();
                    int price = item instanceof GunItem gun
                            ? gunPrice(gun) : 24;
                    offers.add(sell(item, 1, price));
                }
                // ヘカートⅡ: アニヒレート・レイ material, previously
                // creative-only; the 総督府 is its acquisition route.
                offers.add(sell(ModItems.HECATE_II.get(), 1, 64));
            }
            case AMMO -> {
                for (RegistryObject<Item> obj : ModGunItems.ALL_AMMO) {
                    String id = obj.getId().getPath();
                    switch (id) {
                        case "ammo_50bmg", "ammo_338", "ammo_40mm",
                             "ammo_rare" ->
                                offers.add(sell(obj.get(), 8, 6));
                        case "energy_cell" ->
                                offers.add(sell(obj.get(), 4, 4));
                        // fix255: shotguns burn 6 rounds per shot,
                        // so 12-gauge sells in a bigger bundle.
                        case "ammo_12gauge" ->
                                offers.add(sell(obj.get(), 48, 2));
                        default -> offers.add(sell(obj.get(), 16, 2));
                    }
                }
            }
            case ITEM -> {
                // Valuables -> クレジット (the way in to the GGO economy).
                offers.add(exchange(Items.EMERALD, 1, 4));
                offers.add(exchange(Items.DIAMOND, 1, 16));
                offers.add(exchange(Items.GOLD_INGOT, 1, 2));
                offers.add(exchange(Items.IRON_INGOT, 4, 2));
                offers.add(exchange(Items.NETHERITE_INGOT, 1, 64));
                // Supplies and armour for credits.
                offers.add(sell(Items.GOLDEN_APPLE, 1, 12));
                offers.add(sell(Items.GOLDEN_CARROT, 4, 4));
                offers.add(sell(Items.COOKED_BEEF, 8, 4));
                offers.add(sell(Items.ENDER_PEARL, 4, 8));
                offers.add(sell(Items.NAME_TAG, 1, 8));
                offers.add(sell(Items.SADDLE, 1, 12));
                offers.add(sell(Items.SHIELD, 1, 10));
                offers.add(sell(Items.IRON_HELMET, 1, 14));
                offers.add(sell(Items.IRON_CHESTPLATE, 1, 24));
                offers.add(sell(Items.IRON_LEGGINGS, 1, 20));
                offers.add(sell(Items.IRON_BOOTS, 1, 12));
                offers.add(sell(Items.DIAMOND_CHESTPLATE, 1, 48));
                // fix171: gun attachments (swap in ステイシアの窓 or
                // at the 総督府 equipment workbench).
                for (RegistryObject<Item> obj : ModAttachmentItems.ALL) {
                    int price = obj.get() instanceof GunAttachmentItem a
                            ? a.price() : 20;
                    offers.add(sell(obj.get(), 1, price));
                }
            }
        }
        return offers;
    }
}
