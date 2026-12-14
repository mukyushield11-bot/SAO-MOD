package com.example.saomod.aincrad;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * fix223: which Aincrad floors have already been generated.
 *
 * <p>The map is built on the first teleport to a floor only.
 * Once a floor is recorded here, later teleports never rebuild
 * (reload) it again -- not even when a newer MOD version changes
 * the generation marker block under the transfer gate, which
 * used to trigger a one-time rebuild (and overwrite player
 * builds) on the next visit. The record lives in the Aincrad
 * dimension's data storage, so it survives restarts.
 *
 * <p>It also remembers the most recently visited floors whose
 * transfer-gate chunks are kept force-loaded (see
 * {@link Aincrad#ensureFloor}), so flying back to a floor you
 * just came from does not reload its chunks from disk either.
 * Only a few floors are kept loaded; older ones are released.
 */
public class AincradFloorData extends SavedData {
    private static final String DATA_NAME = "saomod_aincrad_floors";

    /** How many recently visited floors stay force-loaded. */
    static final int KEPT_LOADED_FLOORS = 3;

    /** Bit (floor - 1) set = that floor has been generated. */
    private final BitSet generated = new BitSet(100);
    /** fix307: floors already converted to the peripheral-gate
     *  layout (no centre plaza / one arrival gate on floors 2+),
     *  so the one-time retrofit never repeats. */
    private final BitSet peripheralLayout = new BitSet(100);
    /** fix334: floors that already received the small-building /
     *  dungeon decoration pass, so the one-time retrofit onto
     *  already-generated floors never repeats. */
    private final BitSet decor334 = new BitSet(100);
    /** fix335: floors that already received the small-prop
     *  (planter / lantern / hanging decor) pass. */
    private final BitSet decor335 = new BitSet(100);
    /** fix444: floors that received the valley-scenery pass
     *  (terraced hills / half-timber houses / floating islets /
     *  snow cabins / red-wasteland ruins), once only. */
    private final BitSet decor444 = new BitSet(100);
    /** fix427: floors generated at the doubled size on the
     *  1024 grid. A generated floor without this bit was built
     *  at the old size/centre and regenerates once on visit. */
    private final BitSet layout427 = new BitSet(100);
    /** fix432: floors generated with the unified theme /
     *  whole-dungeon layout. A generated floor without this
     *  bit regenerates once on visit (like fix427). */
    private final BitSet layout432 = new BitSet(100);
    /** fix434: wide-field floors generated with open relief
     *  terrain / no labyrinth. A generated wide-field floor
     *  without this bit regenerates once on visit. */
    private final BitSet layout434 = new BitSet(100);
    /** fix436: named floors (55 west snow mountain / 75 Roman
     *  Corinea + colosseum / 100 Ruby Palace whole-floor boss
     *  room) generated with their fixed field. A generated one
     *  without this bit regenerates once on visit. */
    private final BitSet layout436 = new BitSet(100);
    /** fix439: floor 28 generated as the rocky wolf plain.
     *  A generated floor 28 without this bit regenerates
     *  once on visit. */
    private final BitSet layout439 = new BitSet(100);
    /** fix438: floor 50 generated as アルゲード main town.
     *  A generated floor 50 without this bit (whole-dungeon
     *  layout) regenerates once on visit. */
    private final BitSet layout438 = new BitSet(100);
    /** fix440: floor 35 generated as ミーシェ + 迷いの森.
     *  A generated floor 35 without this bit regenerates
     *  once on visit. */
    private final BitSet layout440 = new BitSet(100);
    /** fix441: floor 22 generated as コラルの村 + the SW log
     *  house by the lake (forest / water, no field monsters).
     *  A generated floor 22 without this bit regenerates once
     *  on visit. */
    private final BitSet layout441 = new BitSet(100);
    /** fix442: canonical floors that received the source-list
     *  theme/town overlay (named main towns + sub-locations). */
    private final BitSet layout442 = new BitSet(100);
    /** Recently visited floors, oldest first (gate chunks forced). */
    private final List<Integer> recent = new ArrayList<>();
    /** fix427: has this floor been generated at doubled size? */
    public boolean hasLayout427(int floor) {
        return floor >= 1 && floor <= 100 && layout427.get(floor - 1);
    }

    public void markLayout427(int floor) {
        if (floor >= 1 && floor <= 100 && !layout427.get(floor - 1)) {
            layout427.set(floor - 1);
            setDirty();
        }
    }

    /** fix432: has this floor been generated unified? */
    public boolean hasLayout432(int floor) {
        return floor >= 1 && floor <= 100 && layout432.get(floor - 1);
    }

    public void markLayout432(int floor) {
        if (floor >= 1 && floor <= 100 && !layout432.get(floor - 1)) {
            layout432.set(floor - 1);
            setDirty();
        }
    }

    /** fix434: has this floor been generated wide-field? */
    public boolean hasLayout434(int floor) {
        return floor >= 1 && floor <= 100 && layout434.get(floor - 1);
    }

    public void markLayout434(int floor) {
        if (floor >= 1 && floor <= 100 && !layout434.get(floor - 1)) {
            layout434.set(floor - 1);
            setDirty();
        }
    }

    /** fix436: has this named floor been generated fixed? */
    public boolean hasLayout436(int floor) {
        return floor >= 1 && floor <= 100 && layout436.get(floor - 1);
    }

    public void markLayout436(int floor) {
        if (floor >= 1 && floor <= 100 && !layout436.get(floor - 1)) {
            layout436.set(floor - 1);
            setDirty();
        }
    }

    /** fix438: has floor 50 been generated as アルゲード? */
    public boolean hasLayout438(int floor) {
        return floor >= 1 && floor <= 100 && layout438.get(floor - 1);
    }

    public void markLayout438(int floor) {
        if (floor >= 1 && floor <= 100 && !layout438.get(floor - 1)) {
            layout438.set(floor - 1);
            setDirty();
        }
    }

    /** fix439: has floor 28 been generated as wolf plain? */
    public boolean hasLayout439(int floor) {
        return floor >= 1 && floor <= 100 && layout439.get(floor - 1);
    }

    public void markLayout439(int floor) {
        if (floor >= 1 && floor <= 100 && !layout439.get(floor - 1)) {
            layout439.set(floor - 1);
            setDirty();
        }
    }

    /** fix440: has floor 35 been generated as ミーシェ? */
    public boolean hasLayout440(int floor) {
        return floor >= 1 && floor <= 100 && layout440.get(floor - 1);
    }

    public void markLayout440(int floor) {
        if (floor >= 1 && floor <= 100 && !layout440.get(floor - 1)) {
            layout440.set(floor - 1);
            setDirty();
        }
    }

    /** fix441: has floor 22 been generated as Coral village? */
    public boolean hasLayout441(int floor) {
        return floor >= 1 && floor <= 100 && layout441.get(floor - 1);
    }

    public void markLayout441(int floor) {
        if (floor >= 1 && floor <= 100 && !layout441.get(floor - 1)) {
            layout441.set(floor - 1);
            setDirty();
        }
    }

    /** fix442: has this canonical floor had the overlay? */
    public boolean hasLayout442(int floor) {
        return floor >= 1 && floor <= 100 && layout442.get(floor - 1);
    }

    public void markLayout442(int floor) {
        if (floor >= 1 && floor <= 100 && !layout442.get(floor - 1)) {
            layout442.set(floor - 1);
            setDirty();
        }
    }

    /**
     * fix427: before regenerating a floor at the doubled size,
     * forget its one-time retrofit passes (they run again as
     * part of the fresh build) and, on floor 55, the ice dragon
     * nest (it is rebuilt at the new centre).
     */
    public void clearRetrofitsForLayout427(int floor) {
        if (floor < 1 || floor > 100) {
            return;
        }
        peripheralLayout.clear(floor - 1);
        layout442.clear(floor - 1);
        decor334.clear(floor - 1);
        decor335.clear(floor - 1);
        decor444.clear(floor - 1);
        if (floor == 47) {
            memoryHillBuilt = false;
        }
        if (floor == 48) {
            lindarthBuilt = false;
        }
        if (floor == 35) {
            nicholasFirRespawnAt = 0;
        }
        if (floor == 55) {
            whiteWyrmNestBuilt = false;
            whiteWyrmRespawnAt = 0;
            whiteWyrmDungRefillAt = 0;
        }
        setDirty();
    }

    /** fix332: floor 55's ice dragon nest has been built (once,
     *  including the retrofit onto an already-generated floor). */
    private boolean whiteWyrmNestBuilt;
    /** fix332: game time the nest's ゼーファン may respawn at
     *  (0 = no respawn pending). */
    private long whiteWyrmRespawnAt;
    /** fix332: game time the nest's dung blocks refill at
     *  (0 = no refill pending). */
    private long whiteWyrmDungRefillAt;
    /** fix435: floor 47 思い出の丘 has been built (once,
     *  including the retrofit onto an already-generated floor). */
    private boolean memoryHillBuilt;
    /** fix440: giant-fir ニコラス respawn state (0 = never
     *  spawned, -2 = was alive, >0 = respawn game time). */
    private long nicholasFirRespawnAt;
    /** fix437: floor 48 リンダース main town has been built
     *  (once, including the retrofit onto an already-generated
     *  floor). */
    private boolean lindarthBuilt;

    public static AincradFloorData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                AincradFloorData::load, AincradFloorData::new, DATA_NAME);
    }

    public boolean isGenerated(int floor) {
        return floor >= 1 && floor <= 100 && generated.get(floor - 1);
    }

    public void markGenerated(int floor) {
        if (floor >= 1 && floor <= 100 && !generated.get(floor - 1)) {
            generated.set(floor - 1);
            setDirty();
        }
    }

    /** fix307: has this floor had the peripheral-gate retrofit? */
    public boolean hasPeripheralLayout(int floor) {
        return floor >= 1 && floor <= 100
                && peripheralLayout.get(floor - 1);
    }

    public void markPeripheralLayout(int floor) {
        if (floor >= 1 && floor <= 100
                && !peripheralLayout.get(floor - 1)) {
            peripheralLayout.set(floor - 1);
            setDirty();
        }
    }

    /** fix334: has this floor had the decoration retrofit? */
    public boolean hasDecor334(int floor) {
        return floor >= 1 && floor <= 100 && decor334.get(floor - 1);
    }

    public void markDecor334(int floor) {
        if (floor >= 1 && floor <= 100 && !decor334.get(floor - 1)) {
            decor334.set(floor - 1);
            setDirty();
        }
    }

    /** fix335: has this floor had the small-prop retrofit? */
    public boolean hasDecor335(int floor) {
        return floor >= 1 && floor <= 100 && decor335.get(floor - 1);
    }

    public void markDecor335(int floor) {
        if (floor >= 1 && floor <= 100 && !decor335.get(floor - 1)) {
            decor335.set(floor - 1);
            setDirty();
        }
    }

    /** fix444: has this floor had the valley-scenery pass? */
    public boolean hasDecor444(int floor) {
        return floor >= 1 && floor <= 100 && decor444.get(floor - 1);
    }

    public void markDecor444(int floor) {
        if (floor >= 1 && floor <= 100 && !decor444.get(floor - 1)) {
            decor444.set(floor - 1);
            setDirty();
        }
    }

    /** fix332: has floor 55's ice dragon nest been built? */
    public boolean hasWhiteWyrmNest() {
        return whiteWyrmNestBuilt;
    }

    public void markWhiteWyrmNest() {
        if (!whiteWyrmNestBuilt) {
            whiteWyrmNestBuilt = true;
            setDirty();
        }
    }

    public long whiteWyrmRespawnAt() {
        return whiteWyrmRespawnAt;
    }

    public void setWhiteWyrmRespawnAt(long gameTime) {
        if (whiteWyrmRespawnAt != gameTime) {
            whiteWyrmRespawnAt = gameTime;
            setDirty();
        }
    }

    /** fix435: has the floor-47 memory hill been built? */
    public boolean hasMemoryHill() {
        return memoryHillBuilt;
    }

    public void markMemoryHill() {
        if (!memoryHillBuilt) {
            memoryHillBuilt = true;
            setDirty();
        }
    }

    /** fix437: has the floor-48 リンダース town been built? */
    public boolean hasLindarth() {
        return lindarthBuilt;
    }

    public void markLindarth() {
        if (!lindarthBuilt) {
            lindarthBuilt = true;
            setDirty();
        }
    }

    public long nicholasFirRespawnAt() {
        return nicholasFirRespawnAt;
    }

    public void setNicholasFirRespawnAt(long gameTime) {
        if (nicholasFirRespawnAt != gameTime) {
            nicholasFirRespawnAt = gameTime;
            setDirty();
        }
    }

    public long whiteWyrmDungRefillAt() {
        return whiteWyrmDungRefillAt;
    }

    public void setWhiteWyrmDungRefillAt(long gameTime) {
        if (whiteWyrmDungRefillAt != gameTime) {
            whiteWyrmDungRefillAt = gameTime;
            setDirty();
        }
    }

    /**
     * Note a visit to {@code floor}: it becomes the most recent
     * kept-loaded floor. Returns the floors that fell out of the
     * kept-loaded set and should have their chunks released.
     */
    public List<Integer> touchRecent(int floor) {
        recent.remove(Integer.valueOf(floor));
        recent.add(floor);
        List<Integer> evicted = new ArrayList<>();
        while (recent.size() > KEPT_LOADED_FLOORS) {
            evicted.add(recent.remove(0));
        }
        setDirty();
        return evicted;
    }

    // ------------------------------------------------------------ NBT

    private static AincradFloorData load(CompoundTag tag) {
        AincradFloorData data = new AincradFloorData();
        data.generated.or(BitSet.valueOf(tag.getLongArray("generated")));
        data.layout441.or(BitSet.valueOf(tag.getLongArray("layout441")));
        data.layout442.or(BitSet.valueOf(tag.getLongArray("layout442")));
        data.peripheralLayout.or(
                BitSet.valueOf(tag.getLongArray("peripheral_layout")));
        data.decor334.or(BitSet.valueOf(tag.getLongArray("decor334")));
        data.decor335.or(BitSet.valueOf(tag.getLongArray("decor335")));
        data.decor444.or(BitSet.valueOf(tag.getLongArray("decor444")));
        data.layout427.or(BitSet.valueOf(tag.getLongArray("layout427")));
        data.layout432.or(BitSet.valueOf(tag.getLongArray("layout432")));
        data.layout434.or(BitSet.valueOf(tag.getLongArray("layout434")));
        data.layout436.or(BitSet.valueOf(tag.getLongArray("layout436")));
        data.layout439.or(BitSet.valueOf(tag.getLongArray("layout439")));
        data.layout438.or(BitSet.valueOf(tag.getLongArray("layout438")));
        data.layout440.or(BitSet.valueOf(tag.getLongArray("layout440")));
        data.whiteWyrmNestBuilt = tag.getBoolean("white_wyrm_nest");
        data.memoryHillBuilt = tag.getBoolean("memory_hill");
        data.nicholasFirRespawnAt = tag.getLong("nicholas_fir_respawn_at");
        data.lindarthBuilt = tag.getBoolean("lindarth");
        data.whiteWyrmRespawnAt = tag.getLong("white_wyrm_respawn_at");
        data.whiteWyrmDungRefillAt =
                tag.getLong("white_wyrm_dung_refill_at");
        for (int floor : tag.getIntArray("recent")) {
            if (floor >= 1 && floor <= 100
                    && !data.recent.contains(floor)) {
                data.recent.add(floor);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putLongArray("generated", generated.toLongArray());
        tag.putLongArray("layout441", layout441.toLongArray());
        tag.putLongArray("layout442", layout442.toLongArray());
        tag.putLongArray("peripheral_layout",
                peripheralLayout.toLongArray());
        tag.putLongArray("decor334", decor334.toLongArray());
        tag.putLongArray("decor335", decor335.toLongArray());
        tag.putLongArray("decor444", decor444.toLongArray());
        tag.putLongArray("layout427", layout427.toLongArray());
        tag.putLongArray("layout432", layout432.toLongArray());
        tag.putLongArray("layout434", layout434.toLongArray());
        tag.putLongArray("layout436", layout436.toLongArray());
        tag.putLongArray("layout439", layout439.toLongArray());
        tag.putLongArray("layout438", layout438.toLongArray());
        tag.putLongArray("layout440", layout440.toLongArray());
        tag.putBoolean("white_wyrm_nest", whiteWyrmNestBuilt);
        tag.putBoolean("memory_hill", memoryHillBuilt);
        tag.putLong("nicholas_fir_respawn_at", nicholasFirRespawnAt);
        tag.putBoolean("lindarth", lindarthBuilt);
        tag.putLong("white_wyrm_respawn_at", whiteWyrmRespawnAt);
        tag.putLong("white_wyrm_dung_refill_at", whiteWyrmDungRefillAt);
        tag.putIntArray("recent",
                recent.stream().mapToInt(Integer::intValue).toArray());
        return tag;
    }
}
