package com.example.saomod.entity;

import com.example.saomod.ModGunItems;
import com.example.saomod.ModItems;
import com.example.saomod.ModSaopItems;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * fix280: SAO NPC 11人 (supplied skins in SAO-NPC-11.zip, used
 * byte-identical, never repainted).
 *
 * <p>キリト(SAO) / アスナ(SAO) / クライン / エギル / リズベット /
 * シリカ / ユイ(SAO) / アルゴ live only in the Aincrad dimension,
 * シノン(ALO) / リーファ(ALO) in the fairy village -- all of them
 * are friendly mobs: no attack goal, no retaliation, right-click
 * to talk. デスガン is the exception: the desert one is hostile,
 * the one standing in the 総督府 (SBC Glocken) is neutral (fights
 * back only when attacked, vanilla NeutralMob anger).
 *
 * <p>Placement is ensured by SaoNpcPlacement (assigned Aincrad
 * floor towns / fairy village structure / beside the Glocken
 * merchants), except the hostile desert デスガン which spawns
 * naturally in desert biomes (biome modifier, never inside the
 * Glocken structure). Friendly/neutral NPCs are persistent, keep
 * a home position and return to it if they wander too far, and
 * drop nothing (equipment drop chance 0%). The hostile デスガン
 * despawns like a normal monster and drops credits.
 */
public class SaoNpcEntity extends PathfinderMob implements NeutralMob {

    public enum Behavior { FRIENDLY, NEUTRAL, HOSTILE }

    public enum Home { AINCRAD, FAIRY_VILLAGE, GLOCKEN, DESERT }

    public enum Kind {
        KIRITO_SAO("kirito_sao", "キリト", "Kirito", false, 1.0F,
                120.0, 10.0, Home.AINCRAD, 22, Behavior.FRIENDLY,
                "キリト「よお。22層は静かでいい所だろ」"),
        ASUNA_SAO("asuna_sao", "アスナ", "Asuna", true, 1.0F,
                110.0, 10.0, Home.AINCRAD, 22, Behavior.FRIENDLY,
                "アスナ「こんにちは。無理はしないでね」"),
        KLEIN("klein", "クライン", "Klein", false, 1.0F,
                100.0, 9.0, Home.AINCRAD, 1, Behavior.FRIENDLY,
                "クライン「おう！ 困ったことがあったら言ってくれ」"),
        AGIL("agil", "エギル", "Agil", false, 1.05F,
                140.0, 11.0, Home.AINCRAD, 50, Behavior.FRIENDLY,
                "エギル「いらっしゃい。掘り出し物があるぜ」"),
        LISBETH("lisbeth", "リズベット", "Lisbeth", true, 0.95F,
                90.0, 8.0, Home.AINCRAD, 48, Behavior.FRIENDLY,
                "リズベット「武器の修理なら任せて！」"),
        SILICA("silica", "シリカ", "Silica", true, 0.9F,
                80.0, 7.0, Home.AINCRAD, 35, Behavior.FRIENDLY,
                "シリカ「ピナも元気ですよ！」"),
        YUI_SAO("yui_sao", "ユイ", "Yui", true, 0.85F,
                80.0, 6.0, Home.AINCRAD, 22, Behavior.FRIENDLY,
                "ユイ「パパとママのそばが一番だよ」"),
        ARGO("argo", "アルゴ", "Argo", true, 0.95F,
                90.0, 8.0, Home.AINCRAD, 1, Behavior.FRIENDLY,
                "アルゴ「情報が欲しいなら、まずはコルだね」"),
        SINON_ALO("sinon_alo", "シノン", "Sinon", true, 1.0F,
                100.0, 9.0, Home.FAIRY_VILLAGE, 0, Behavior.FRIENDLY,
                "シノン「妖精の村も悪くないね」"),
        LEAFA_ALO("leafa_alo", "リーファ", "Leafa", true, 1.0F,
                100.0, 9.0, Home.FAIRY_VILLAGE, 0, Behavior.FRIENDLY,
                "リーファ「風が気持ちいいね！ 一緒に飛ぼう」"),
        DEATH_GUN("death_gun", "デスガン", "Death Gun", false, 1.0F,
                160.0, 12.0, Home.DESERT, 0, Behavior.HOSTILE,
                "デスガン「……」"),
        DEATH_GUN_GLOCKEN("death_gun_glocken", "デスガン", "Death Gun",
                false, 1.0F, 160.0, 12.0, Home.GLOCKEN, 0,
                Behavior.NEUTRAL,
                "デスガン「……今は、撃つ気はない」");

        private final String id;
        private final String displayName;
        private final String englishName;
        private final boolean slim;
        private final float scale;
        private final double health;
        private final double attack;
        private final Home home;
        private final int floor;
        private final Behavior behavior;
        private final String talkLine;

        Kind(String id, String displayName, String englishName,
             boolean slim, float scale, double health, double attack,
             Home home, int floor, Behavior behavior, String talkLine) {
            this.id = id;
            this.displayName = displayName;
            this.englishName = englishName;
            this.slim = slim;
            this.scale = scale;
            this.health = health;
            this.attack = attack;
            this.home = home;
            this.floor = floor;
            this.behavior = behavior;
            this.talkLine = talkLine;
        }

        public String id() { return id; }
        public String displayName() { return displayName; }
        public String englishName() { return englishName; }
        public boolean slim() { return slim; }
        public float scale() { return scale; }
        public Home home() { return home; }
        /** Assigned Aincrad floor (0 when not an Aincrad NPC). */
        public int floor() { return floor; }
        public Behavior behavior() { return behavior; }

        /** Skin file: both デスガン share death_gun.png. */
        public String texture() {
            return this == DEATH_GUN_GLOCKEN ? "death_gun" : id;
        }
    }

    private static final EntityDataAccessor<Integer>
            DATA_REMAINING_ANGER_TIME = SynchedEntityData.defineId(
                    SaoNpcEntity.class, EntityDataSerializers.INT);

    private final Kind kind;
    @Nullable
    private UUID persistentAngerTarget;
    @Nullable
    private BlockPos homePos;

    public SaoNpcEntity(EntityType<? extends PathfinderMob> type,
                        Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        // fix293: Mob's constructor calls registerGoals() before
        // this.kind is assigned, so that call is guarded out and
        // goals are registered here instead (kind.behavior NPE).
        registerGoals();
        equipFixedGear();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            setDropChance(slot, 0.0F);
        }
        setCanPickUpLoot(false);
        if (kind.behavior != Behavior.HOSTILE) {
            setPersistenceRequired();
        }
    }

    public Kind kind() {
        return kind;
    }

    public static AttributeSupplier.Builder attributes(Kind kind) {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, kind.health)
                .add(Attributes.ATTACK_DAMAGE, kind.attack)
                .add(Attributes.MOVEMENT_SPEED,
                        kind.behavior == Behavior.HOSTILE ? 0.34 : 0.28)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
    }

    /** Fixed gear per character; never drops (0% above). */
    private void equipFixedGear() {
        ItemStack main = switch (kind) {
            case KIRITO_SAO -> new ItemStack(ModSaopItems.ELUCIDATOR.get());
            case ASUNA_SAO -> new ItemStack(ModItems.LAMBENT_LIGHT.get());
            case KLEIN, LEAFA_ALO ->
                    new ItemStack(ModSaopItems.KATANA.get());
            case AGIL -> new ItemStack(ModSaopItems.HARSH_HATCHET.get());
            case LISBETH -> new ItemStack(ModSaopItems.IRON_HAMMER.get());
            case SILICA, ARGO ->
                    new ItemStack(ModSaopItems.EBON_DAGGER.get());
            case SINON_ALO -> new ItemStack(Items.BOW);
            case DEATH_GUN, DEATH_GUN_GLOCKEN ->
                    new ItemStack(ModGunItems.FIVE_SEVEN.get());
            case YUI_SAO -> ItemStack.EMPTY;
        };
        setItemSlot(EquipmentSlot.MAINHAND, main);
        // fix486: デスガンはメイン Five-seveN + オフハンドに
        // レイピア (エストック) を構える。
        setItemSlot(EquipmentSlot.OFFHAND, switch (kind) {
            case KIRITO_SAO ->
                    new ItemStack(ModSaopItems.DARK_REPULSER.get());
            case DEATH_GUN, DEATH_GUN_GLOCKEN ->
                    new ItemStack(ModSaopItems.DEATH_GUN_RAPIER.get());
            default -> ItemStack.EMPTY;
        });
    }

    @Override
    protected void registerGoals() {
        if (kind == null) {
            return; // super-constructor call; see constructor
        }
        goalSelector.addGoal(0, new FloatGoal(this));
        if (kind.behavior != Behavior.FRIENDLY) {
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
        }
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        if (kind.behavior == Behavior.HOSTILE) {
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
                    this, Player.class, true));
        } else if (kind.behavior == Behavior.NEUTRAL) {
            // Neutral: only fight back (vanilla NeutralMob anger).
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
                    this, Player.class, 10, true, false, this::isAngryAt));
        }
        // Friendly: no target goals at all, never retaliates.
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level,
                                        DifficultyInstance difficulty,
                                        MobSpawnType spawnType,
                                        @Nullable SpawnGroupData spawnData,
                                        @Nullable CompoundTag dataTag) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty,
                spawnType, spawnData, dataTag);
        equipFixedGear();
        if (homePos == null) {
            homePos = blockPosition();
        }
        if (kind.behavior != Behavior.HOSTILE) {
            setPersistenceRequired();
            if (!hasCustomName()) {
                setCustomName(Component.literal(kind.displayName));
                setCustomNameVisible(true);
            }
        }
        return result;
    }

    /** Desert デスガン natural spawn: ground, and never inside the
     *  総督府 (Glocken) structure -- the city sits in desert biomes,
     *  and the Glocken デスガン is the neutral one. */
    public static boolean checkDeathGunSpawn(
            EntityType<SaoNpcEntity> type, ServerLevelAccessor level,
            MobSpawnType spawnType, BlockPos pos, RandomSource random) {
        if (!Mob.checkMobSpawnRules(type, level, spawnType, pos, random)) {
            return false;
        }
        if (spawnType == MobSpawnType.NATURAL
                || spawnType == MobSpawnType.CHUNK_GENERATION) {
            ServerLevel serverLevel = level.getLevel();
            var structure = serverLevel.registryAccess()
                    .registryOrThrow(net.minecraft.core.registries
                            .Registries.STRUCTURE)
                    .get(new net.minecraft.resources.ResourceLocation(
                            com.example.saomod.SaoMod.MOD_ID, "glocken"));
            if (structure != null && serverLevel.structureManager()
                    .getStructureAt(pos, structure).isValid()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public InteractionResult mobInteract(Player player,
                                         InteractionHand hand) {
        if (kind.behavior == Behavior.HOSTILE) {
            return super.mobInteract(player, hand);
        }
        if (level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            getLookControl().setLookAt(player, 30.0F, 30.0F);
            serverPlayer.sendSystemMessage(
                    Component.literal(kind.talkLine));
            playSound(SoundEvents.VILLAGER_YES, 0.8F, 1.2F);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        if (kind.behavior == Behavior.NEUTRAL) {
            updatePersistentAnger((ServerLevel) level(), true);
        }
        // Friendly/neutral NPCs stay near home: if they wander (or
        // get pushed) too far, walk/teleport back so they are not
        // lost in a dungeon or another town.
        if (kind.behavior != Behavior.HOSTILE && homePos != null
                && tickCount % 40 == 0 && getTarget() == null
                && blockPosition().distSqr(homePos) > 28 * 28) {
            teleportTo(homePos.getX() + 0.5, homePos.getY(),
                    homePos.getZ() + 0.5);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && kind.behavior == Behavior.NEUTRAL
                && source.getEntity() instanceof LivingEntity attacker) {
            setPersistentAngerTarget(attacker.getUUID());
            startPersistentAngerTimer();
            setTarget(attacker);
        }
        return hurt;
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting,
                                       boolean recentlyHit) {
        // Friendly/neutral NPCs drop nothing. The hostile desert
        // デスガン drops credits (never his gun: 0% equipment).
        if (kind.behavior == Behavior.HOSTILE) {
            spawnAtLocation(new ItemStack(ModItems.CREDIT.get(),
                    8 + random.nextInt(9)));
            // fix486: 敵対デスガンはレイピア (エストック) を
            // 確定ドロップ (銃は従来通りドロップしない)。
            if (kind == Kind.DEATH_GUN) {
                spawnAtLocation(new ItemStack(
                        ModSaopItems.DEATH_GUN_RAPIER.get()));
            }
        }
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return kind.behavior == Behavior.HOSTILE && !hasCustomName();
    }

    public void setHomePos(BlockPos pos) {
        homePos = pos;
    }

    // ---- NeutralMob anger plumbing (vanilla pattern) ----

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_REMAINING_ANGER_TIME, 0);
    }

    @Override
    public int getRemainingPersistentAngerTime() {
        return entityData.get(DATA_REMAINING_ANGER_TIME);
    }

    @Override
    public void setRemainingPersistentAngerTime(int time) {
        entityData.set(DATA_REMAINING_ANGER_TIME, time);
    }

    @Nullable
    @Override
    public UUID getPersistentAngerTarget() {
        return persistentAngerTarget;
    }

    @Override
    public void setPersistentAngerTarget(@Nullable UUID target) {
        persistentAngerTarget = target;
    }

    @Override
    public void startPersistentAngerTimer() {
        setRemainingPersistentAngerTime(400 + random.nextInt(400));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        addPersistentAngerSaveData(tag);
        if (homePos != null) {
            tag.putLong("SaoNpcHome", homePos.asLong());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        readPersistentAngerSaveData(level(), tag);
        if (tag.contains("SaoNpcHome")) {
            homePos = BlockPos.of(tag.getLong("SaoNpcHome"));
        }
        equipFixedGear();
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PLAYER_DEATH;
    }
}
