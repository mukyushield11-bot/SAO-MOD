package com.example.saomod;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * fix279: 1,300-monster catalog foundation
 * (data/saomod/monsters.json: 300 base species x 4 stages
 * + 100 floor bosses, from the user's category list).
 * Families are implemented as textures are supplied; same-look
 * duplicates are removed and names follow the supplied look.
 * This loader is the single source for name / category / floor /
 * region / stage lookups when wiring spawns per family.
 */
public final class MonsterCatalog {
    public record Entry(String name, String category, int floor,
                        String region, int stage, boolean boss) {
    }

    private static List<Entry> entries;

    private MonsterCatalog() {
    }

    public static synchronized List<Entry> all() {
        if (entries == null) {
            entries = load();
        }
        return entries;
    }

    public static List<Entry> byFloor(int floor) {
        return all().stream().filter(e -> e.floor() == floor).toList();
    }

    public static List<Entry> byCategory(String category) {
        return all().stream()
                .filter(e -> e.category().equals(category)).toList();
    }

    private static List<Entry> load() {
        List<Entry> list = new ArrayList<>();
        try (var in = MonsterCatalog.class.getResourceAsStream(
                "/data/saomod/monsters.json")) {
            if (in == null) {
                return List.of();
            }
            JsonObject root = new Gson().fromJson(
                    new InputStreamReader(in, StandardCharsets.UTF_8),
                    JsonObject.class);
            JsonArray monsters = root.getAsJsonArray("monsters");
            monsters.forEach(el -> {
                JsonObject o = el.getAsJsonObject();
                list.add(new Entry(o.get("name").getAsString(),
                        o.get("category").getAsString(),
                        o.get("floor").getAsInt(),
                        o.get("region").getAsString(),
                        o.get("stage").getAsInt(),
                        o.get("boss").getAsBoolean()));
            });
        } catch (Exception ignored) {
            return List.of();
        }
        return List.copyOf(list);
    }
}
