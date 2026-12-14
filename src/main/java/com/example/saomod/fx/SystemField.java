package com.example.saomod.fx;

import com.example.saomod.SaoMod;
import com.example.saomod.ability.AbilityManager;
import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix147: 範囲系の武装完全支配術／記憶解放術で、自分を中心とする
 * ものは、効果範囲全体を大きい円1つ＋小さい円/ウィンドウ数個の
 * システムウィンドウで覆う (fix149; 参考画像 image-3a1e9666。
 * fix147の1ブロック1枚・fix148のタイトルバー付き1枚は廃止)。
 *
 * Server side only: while such an art is active this re-sends the
 * field (centre = the user, radius = the art's real effect radius,
 * colour = the weapon colour) every 10 ticks; the client
 * (Bloom.field) draws one big circle over the whole disc with
 * smaller overlapping sub-windows, rotating dashed rings, a
 * waveform and data rows, draped over the
 * terrain. The packet life (30 ticks) is
 * longer than the refresh interval so the field fades in once,
 * stays while the art lasts (including late trackers), and fades
 * out shortly after the art ends -- no explicit stop packet.
 *
 * Radii mirror AbilityManager exactly (fix305: 範囲系を少し
 * 小さく、従来の約8割に縮小):
 *   青薔薇 記憶24のみ (fix301: Xを押して記憶解放術になってから表示。
 *     武装完全支配術の間は出さない。self-freeze, 天命吸収)
 *   赤薔薇 武装16 / 記憶24
 *   夜空   武装13 / 記憶20 (黒い枝の拘束)
 *   金木犀 武装20 (花弁ホーミング)
 *   天穿   記憶20 (無造作な光線の届く範囲)
 *   雙翼刃 記憶13 (ファンネル)
 *   霜鱗鞭 記憶20 (引き寄せ)
 * Self-buff-only / directional arts (黒百合・時穿・熾焔弓・
 * 天穿武装の光線・雙翼刃武装) get no field.
 *
 * AbilityManager's state table is read reflectively, the same way
 * Cast already does, so this stays decoupled from its internals.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class SystemField {

    private static final Map<?, ?> STATES;
    private static final Field WEAPON;
    private static final Field PHASE;
    private static final Field END_TICK;

    static {
        try {
            Field states = AbilityManager.class.getDeclaredField("STATES");
            states.setAccessible(true);
            STATES = (Map<?, ?>) states.get(null);
            Class<?> stateClass = Class.forName(
                    "com.example.saomod.ability.AbilityManager$State");
            WEAPON = stateClass.getDeclaredField("weapon");
            WEAPON.setAccessible(true);
            PHASE = stateClass.getDeclaredField("phase");
            PHASE.setAccessible(true);
            END_TICK = stateClass.getDeclaredField("endTick");
            END_TICK.setAccessible(true);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    /** Players whose field was sent on the last refresh, so an art
     *  ending early can be cancelled instead of fading on its own. */
    private static final Set<UUID> ACTIVE = new HashSet<>();

    private SystemField() {}

    /** Effect radius of a self-centred area art, or 0 for none. */
    private static int radius(String weapon, boolean memory) {
        return switch (weapon) {
            // fix301: 青薔薇のシステムウィンドウはXを押して
            // 記憶解放術になってから表示する (武装中は出さない)。
            case "BLUE_ROSE" -> memory ? 24 : 0;
            case "RED_ROSE" -> memory ? 24 : 16;
            case "NIGHT_SKY" -> memory ? 20 : 13;
            case "FRAGRANT_OLIVE" -> memory ? 0 : 20;
            case "HEAVEN_PIERCING" -> memory ? 20 : 0;
            case "TWIN_WING" -> memory ? 13 : 0;
            case "FROST_WHIP" -> memory ? 20 : 0;
            default -> 0;
        };
    }

    /** Weapon colour, matching the cast dials in Cast. */
    private static int color(String weapon) {
        return switch (weapon) {
            case "NIGHT_SKY" -> 0x9853ff;
            case "BLUE_ROSE" -> 0x32baff;
            case "RED_ROSE" -> 0xff2858;
            case "FRAGRANT_OLIVE" -> 0xffb723;
            case "HEAVEN_PIERCING" -> 0xffed85;
            case "TWIN_WING" -> 0x81e6ff;
            default -> 0x65ffd8; // 霜鱗鞭
        };
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        int now = event.getServer().getTickCount();
        if (now % 10 != 0 || (STATES.isEmpty() && ACTIVE.isEmpty())) {
            return;
        }
        Set<UUID> current = new HashSet<>();
        for (Map.Entry<?, ?> entry : STATES.entrySet()) {
            Object state = entry.getValue();
            try {
                if (now >= END_TICK.getInt(state)) {
                    continue;
                }
                String weapon = ((Enum<?>) WEAPON.get(state)).name();
                boolean memory = ((Enum<?>) PHASE.get(state)).name()
                        .equals("MEMORY_RELEASE");
                int radius = radius(weapon, memory);
                if (radius <= 0) {
                    continue;
                }
                ServerPlayer player = event.getServer().getPlayerList()
                        .getPlayer((UUID) entry.getKey());
                if (player == null || !player.isAlive()
                        || player.isSpectator()) {
                    continue;
                }
                Arts.field(player, radius, color(weapon), 30);
                current.add(player.getUUID());
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        for (UUID id : ACTIVE) {
            if (!current.contains(id)) {
                ServerPlayer player = event.getServer().getPlayerList()
                        .getPlayer(id);
                if (player != null) {
                    Arts.cancel(player);
                }
            }
        }
        ACTIVE.clear();
        ACTIVE.addAll(current);
    }
}
