package com.example.saomod.ability;

import com.example.saomod.ModItems;
import com.example.saomod.ModSaopItems;
import com.example.saomod.SaoMod;
import com.example.saomod.item.GunItem;
import com.example.saomod.item.SilvaryEternityItem;
import com.example.saomod.network.ModNetwork;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * fix88: Better Combat-style combo combat, implemented in this mod so it
 * works WITHOUT Better Combat installed.
 *
 * <p>Left-click (or hold) with a saomod melee weapon plays a category
 * combo (e.g. sword: slash -> backslash -> thrust -> overhead) instead
 * of the vanilla single swing. The server is authoritative: it tracks
 * the combo step / cooldown per player, resolves an arc hit (reach and
 * arc by weapon category, like Better Combat), applies damage /
 * knockback / durability, and broadcasts the motion so every client
 * renders the same first-person and third-person animation.
 *
 * <p>When Better Combat IS installed this system stands down entirely
 * (client does not intercept clicks, server rejects combo packets) and
 * the fix48 {@code weapon_attributes} data drives Better Combat's own
 * animations instead -- never both at once.
 *
 * <p>Scope: saomod melee weapons only (the 70 fix48 weapons minus the
 * two bows, plus light blades). Guns, bows, アニヒレート・レイ and
 * vanilla items keep vanilla behaviour. Block breaking is untouched:
 * the client only intercepts clicks that are not aimed at a block.
 * Right-click charge (ソードスキル / 武装完全支配術) is untouched:
 * combo attacks are refused while an item is being used, and vice
 * versa the charge flow never sends combo packets.
 *
 * <p>Dual wielding: with swords in both hands each combo step swings
 * the next hand in alternation (fix13 behaviour, now with motions).
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class CombatManager {

    private CombatManager() {}

    /** True when Better Combat is installed: it owns combo combat then. */
    public static boolean betterCombatLoaded() {
        return ModList.get().isLoaded("bettercombat");
    }

    /** One swing motion. Ordinal is sent to clients; do not reorder. */
    public enum Motion {
        SLASH_RIGHT,   // forehand horizontal slash
        SLASH_LEFT,    // backhand horizontal slash
        THRUST,        // straight stab
        OVERHEAD,      // vertical chop
        UPPERCUT,      // rising slash
        SPIN           // wide spin slash (finisher)
    }

    /** Weapon category: combo sequence, reach bonus and hit arc. */
    public enum Category {
        SWORD(0.25, 100, Motion.SLASH_RIGHT, Motion.SLASH_LEFT,
                Motion.THRUST, Motion.OVERHEAD),
        RAPIER(0.5, 55, Motion.THRUST, Motion.THRUST,
                Motion.SLASH_RIGHT, Motion.THRUST),
        DAGGER(0.0, 80, Motion.SLASH_RIGHT, Motion.SLASH_LEFT,
                Motion.THRUST, Motion.SLASH_RIGHT),
        CURVED(0.25, 110, Motion.SLASH_RIGHT, Motion.SLASH_LEFT,
                Motion.SPIN),
        KATANA(0.5, 90, Motion.SLASH_RIGHT, Motion.OVERHEAD,
                Motion.SLASH_LEFT, Motion.THRUST),
        GREATSWORD(0.75, 120, Motion.SLASH_RIGHT, Motion.SLASH_LEFT,
                Motion.OVERHEAD),
        AXE(0.25, 90, Motion.OVERHEAD, Motion.SLASH_RIGHT,
                Motion.OVERHEAD),
        HAMMER(0.25, 90, Motion.OVERHEAD, Motion.SLASH_LEFT,
                Motion.OVERHEAD),
        LANCE(1.0, 45, Motion.THRUST, Motion.THRUST, Motion.OVERHEAD),
        SCYTHE(0.75, 130, Motion.SLASH_RIGHT, Motion.SLASH_LEFT,
                Motion.SPIN),
        FLAG(0.75, 110, Motion.SLASH_RIGHT, Motion.SLASH_LEFT,
                Motion.OVERHEAD),
        WHIP(1.0, 90, Motion.SLASH_RIGHT, Motion.SLASH_LEFT,
                Motion.OVERHEAD),
        STAFF(0.5, 70, Motion.THRUST, Motion.SLASH_RIGHT,
                Motion.OVERHEAD);

        public final double reachBonus;
        /** Hit arc in degrees, centred on the look direction. */
        public final double arcDeg;
        public final Motion[] combo;

        Category(double reachBonus, double arcDeg, Motion... combo) {
            this.reachBonus = reachBonus;
            this.arcDeg = arcDeg;
            this.combo = combo;
        }
    }

    /**
     * Combo category of a stack, or null when it is not a combo weapon
     * (guns other than light blades, bows, アニヒレート・レイ, vanilla
     * items, materials...). Common code: the client uses it to decide
     * click interception, the server re-derives it for validation.
     */
    public static Category categoryOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        if (stack.getItem() instanceof GunItem gun) {
            return gun.gunClass() == GunItem.GunClass.LIGHTBLADE
                    ? Category.SWORD : null;
        }
        if (stack.is(ModItems.SILVARY_ETERNITY.get())) {
            return switch (SilvaryEternityItem.formOf(stack)) {
                case SWORD -> Category.SWORD;
                case KATANA -> Category.KATANA;
                case RAPIER -> Category.RAPIER;
                case STAFF -> Category.STAFF;
            };
        }
        if (stack.is(ModItems.TWIN_WING_BLADE.get())) {
            return Category.DAGGER;
        }
        if (stack.is(ModItems.FROST_SCALE_WHIP.get())) {
            return Category.WHIP;
        }
        if (stack.is(ModItems.RADIANT_LIGHT.get())
                || stack.is(ModItems.LAMBENT_LIGHT.get())
                || stack.is(ModItems.BLACK_LILY_SWORD.get())) {
            return Category.RAPIER;
        }
        if (stack.is(ModItems.SWEEP_SABER.get())) {
            return Category.CURVED;
        }
        if (stack.is(ModItems.NIGHT_SKY_SWORD.get())
                || stack.is(ModItems.BLUE_ROSE_SWORD.get())
                || stack.is(ModItems.RED_ROSE_SWORD.get())
                || stack.is(ModItems.FRAGRANT_OLIVE_SWORD.get())
                || stack.is(ModItems.TIME_PIERCING_SWORD.get())
                || stack.is(ModItems.HEAVEN_PIERCING_SWORD.get())
                || stack.is(ModItems.VERDURAS_ANIMA.get())) {
            return Category.SWORD;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null || !SaoMod.MOD_ID.equals(id.getNamespace())) {
            return null;
        }
        String saop = ModSaopItems.CATEGORY.get(id.getPath());
        if (saop == null) {
            // fix98: any other saomod sword (new unique weapons etc.)
            // still combos as a plain sword instead of silently
            // falling back to the vanilla swing.
            return stack.getItem() instanceof net.minecraft.world.item.SwordItem
                    ? Category.SWORD : null;
        }
        return switch (saop) {
            case "SWORD" -> Category.SWORD;
            case "RAPIER" -> Category.RAPIER;
            case "DAGGER", "KNIFE", "THROWING" -> Category.DAGGER;
            case "CURVED" -> Category.CURVED;
            case "KATANA" -> Category.KATANA;
            case "GREATSWORD" -> Category.GREATSWORD;
            case "AXE" -> Category.AXE;
            case "HAMMER" -> Category.HAMMER;
            case "LANCE" -> Category.LANCE;
            case "SCYTHE" -> Category.SCYTHE;
            // fix132: 旗は設置型オブジェクトなのでコンボ対象外。
            case "FLAG" -> null;
            default -> null;
        };
    }

    /** Client gate: combo combat applies to this player right now. */
    public static boolean comboActive(Player player) {
        return !betterCombatLoaded()
                && categoryOf(player.getMainHandItem()) != null;
    }

    // ------------------------------------------------------- server state

    private static class ComboState {
        int step;
        int lastAttackTick = -100000;
        int nextAllowedTick;
        boolean nextMainHand = true;
        Category category;
    }

    private static final Map<UUID, ComboState> STATES = new HashMap<>();

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        STATES.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        STATES.clear();
    }

    /** Swing duration / cooldown factor per motion (thrusts are quick,
     *  overheads and spins commit longer, like Better Combat). */
    public static float motionSpeedFactor(Motion motion) {
        return switch (motion) {
            case THRUST -> 0.8F;
            case SLASH_RIGHT, SLASH_LEFT -> 1.0F;
            case UPPERCUT -> 1.05F;
            case OVERHEAD -> 1.15F;
            case SPIN -> 1.25F;
        };
    }

    /**
     * One combo swing, requested by the client on left-click / hold.
     * All validation is server-side; a forged packet can do no more
     * than a normal click could.
     */
    public static void handleComboAttack(ServerPlayer player) {
        if (betterCombatLoaded() || !player.isAlive() || player.isSpectator()
                || player.isUsingItem()) {
            return; // Better Combat owns combat / charging an art
        }
        ItemStack main = player.getMainHandItem();
        if (categoryOf(main) == null) {
            return;
        }
        // 金木犀の剣: no normal attack while petals are out (fix41);
        // the NBT flag is set server-side while its art runs.
        if (main.is(ModItems.FRAGRANT_OLIVE_SWORD.get()) && main.hasTag()
                && main.getTag().getBoolean(AbilityManager.PETALS_OUT_TAG)) {
            return;
        }
        // 天穿剣 beam mode owns left-click (client routes it elsewhere;
        // refuse here too so a stray packet cannot double up).
        if (main.is(ModItems.HEAVEN_PIERCING_SWORD.get()) && main.hasTag()
                && main.getTag().getBoolean("saomod_heaven_beam")) {
            return;
        }

        int now = player.server.getTickCount();
        ComboState state = STATES.computeIfAbsent(player.getUUID(),
                id -> new ComboState());
        if (now < state.nextAllowedTick) {
            return; // still recovering from the previous swing
        }

        boolean dual = DualWield.isDualWielding(player);
        InteractionHand hand = dual && !state.nextMainHand
                ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack stack = player.getItemInHand(hand);
        Category category = categoryOf(stack);
        if (category == null) {
            hand = InteractionHand.MAIN_HAND;
            stack = main;
            category = categoryOf(main);
        }

        // Combo continues only if the previous swing was recent and the
        // weapon category did not change; otherwise restart at step 0.
        float periodTicks = 20.0F / DualWield.weaponAttackSpeed(stack);
        int comboWindow = Math.max(24, (int) (periodTicks * 3.0F));
        if (state.category != category
                || now - state.lastAttackTick > comboWindow) {
            state.step = 0;
        }
        Motion motion = category.combo[state.step % category.combo.length];
        int duration = Math.max(4, Math.round(
                periodTicks * motionSpeedFactor(motion)));
        state.step++;
        state.category = category;
        state.lastAttackTick = now;
        state.nextAllowedTick = now + duration;
        if (dual) {
            state.nextMainHand = !state.nextMainHand;
        }

        // Broadcast the motion first so animation and hit line up.
        ModNetwork.CHANNEL.send(
                PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new ModNetwork.ComboAnimPacket(player.getId(),
                        hand == InteractionHand.MAIN_HAND,
                        motion.ordinal(), duration));
        // fix98: visible slash arc so the combo step reads clearly in
        // first and third person (the arm pose alone was too subtle /
        // got overwritten by vanilla setupAnim in third person).
        Vec3 arcPos = player.getEyePosition()
                .add(player.getLookAngle().scale(1.9));
        double sideOff = motion == Motion.SLASH_RIGHT ? 0.7
                : motion == Motion.SLASH_LEFT ? -0.7 : 0.0;
        Vec3 sideVec = new Vec3(-player.getLookAngle().z, 0,
                player.getLookAngle().x).normalize().scale(sideOff);
        player.serverLevel().sendParticles(
                net.minecraft.core.particles.ParticleTypes.SWEEP_ATTACK,
                arcPos.x + sideVec.x,
                arcPos.y + (motion == Motion.OVERHEAD ? 0.5
                        : motion == Motion.UPPERCUT ? -0.5 : 0.0),
                arcPos.z + sideVec.z, 1, 0.0, 0.0, 0.0, 0.0);
        player.resetAttackStrengthTicker();
        player.serverLevel().playSound(null, player.blockPosition(),
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS,
                0.7F, 0.9F + player.getRandom().nextFloat() * 0.25F);

        resolveArcHit(player, stack, hand, category, motion);
    }

    /** Arc hit: every living entity inside reach + arc takes the swing,
     *  like Better Combat's cleave. Damage follows the dual-wield
     *  conventions (weapon damage + enchantment bonus + strength). */
    private static void resolveArcHit(ServerPlayer player, ItemStack stack,
                                      InteractionHand hand, Category category,
                                      Motion motion) {
        double reach = (player.isCreative() ? 5.0 : 3.0)
                + category.reachBonus
                + SilvaryEternityItem.reachBonusOf(stack);
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        AABB box = player.getBoundingBox()
                .expandTowards(look.scale(reach)).inflate(reach * 0.6);
        List<Entity> candidates = player.serverLevel().getEntities(player, box,
                e -> e instanceof LivingEntity || e instanceof EnderDragonPart);
        double cosArc = Math.cos(Math.toRadians(category.arcDeg / 2.0));
        boolean crit = player.fallDistance > 0.0F && !player.onGround()
                && !player.isInWater() && !player.isSprinting();
        boolean hitAny = false;

        for (Entity entity : candidates) {
            LivingEntity target;
            EnderDragonPart part = null;
            if (entity instanceof EnderDragonPart dragonPart) {
                part = dragonPart;
                target = dragonPart.parentMob;
            } else {
                target = (LivingEntity) entity;
            }
            if (target == player || !target.isAlive()
                    || target.isSpectator()) {
                continue;
            }
            Vec3 center = entity.getBoundingBox().getCenter();
            Vec3 toTarget = center.subtract(eye);
            double dist = toTarget.length() - entity.getBbWidth() / 2.0;
            if (dist > reach) {
                continue;
            }
            // Point-blank always connects; otherwise the target centre
            // must lie inside the swing arc.
            if (dist > 1.0 && toTarget.normalize().dot(look) < cosArc) {
                continue;
            }
            if (!player.hasLineOfSight(entity) && dist > 1.5) {
                continue;
            }

            float damage = DualWield.weaponDamage(stack)
                    + EnchantmentHelper.getDamageBonus(stack,
                            target.getMobType());
            if (player.hasEffect(MobEffects.DAMAGE_BOOST)) {
                damage += 3.0F * (player.getEffect(MobEffects.DAMAGE_BOOST)
                        .getAmplifier() + 1);
            }
            if (motion == Motion.SPIN) {
                damage *= 1.15F; // finisher bonus
            }
            if (crit) {
                damage *= 1.5F;
            }
            var source = player.serverLevel().damageSources()
                    .playerAttack(player);
            boolean hurt = part != null
                    ? target instanceof EnderDragon dragon
                            && dragon.hurt(part, source, damage)
                    : target.hurt(source, damage);
            if (!hurt) {
                continue;
            }
            hitAny = true;
            int knockbackLevel = EnchantmentHelper.getItemEnchantmentLevel(
                    Enchantments.KNOCKBACK, stack);
            double knockPower = 0.4 + knockbackLevel * 0.5
                    + (player.isSprinting() ? 0.5 : 0.0);
            Vec3 push = look.add(0, 0.12, 0).normalize().scale(knockPower);
            if (motion == Motion.SLASH_RIGHT || motion == Motion.SLASH_LEFT) {
                Vec3 side = new Vec3(-look.z, 0, look.x).normalize()
                        .scale(motion == Motion.SLASH_RIGHT ? 0.25 : -0.25);
                push = push.add(side);
            }
            target.push(push.x, push.y * 0.6, push.z);
            int fireAspect = EnchantmentHelper.getItemEnchantmentLevel(
                    Enchantments.FIRE_ASPECT, stack);
            if (fireAspect > 0) {
                target.setSecondsOnFire(fireAspect * 4);
            }
        }

        if (hitAny) {
            player.serverLevel().playSound(null, player.blockPosition(),
                    crit ? SoundEvents.PLAYER_ATTACK_CRIT
                            : SoundEvents.PLAYER_ATTACK_STRONG,
                    SoundSource.PLAYERS, 1.0F, 1.0F);
            if (!player.isCreative()) {
                stack.hurtAndBreak(1, player,
                        p -> p.broadcastBreakEvent(hand));
            }
        }
    }
}
