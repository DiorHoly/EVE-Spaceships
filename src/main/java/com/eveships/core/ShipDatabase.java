package com.eveships.core;

import com.eveships.EveShipsMod;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads all ship hull and module definitions from the data pack folder
 * data/eveships/ at startup and exposes them by id.
 *
 * The directory layout uses an index file (data/eveships/&lt;group&gt;/_index.json)
 * that lists the ids, because enumerating classpath directories is not
 * reliable inside a production jar.
 */
public final class ShipDatabase {
    private static final Gson GSON = new Gson();
    private static final Map<String, ShipHull> SHIPS = new LinkedHashMap<>();
    private static final Map<String, ModuleDef> MODULES = new LinkedHashMap<>();
    private static final List<ShipHull> SHIP_LIST = new ArrayList<>();
    private static final List<ModuleDef> MODULE_LIST = new ArrayList<>();
    private static boolean loaded;

    private ShipDatabase() {
    }

    public static void load() {
        if (loaded) {
            return;
        }
        try {
            loadShips();
            loadModules();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load EVE Spaceships data", e);
        }
        loaded = true;
        EveShipsMod.LOGGER.info("EVE Spaceships data loaded: {} ship hulls, {} modules",
                SHIP_LIST.size(), MODULE_LIST.size());
    }

    private static void loadShips() throws IOException {
        for (String id : readIndex("data/eveships/ships/_index.json")) {
            ShipHull hull = GSON.fromJson(readResource("data/eveships/ships/" + id + ".json"), ShipHull.class);
            if (hull.id != null && !hull.id.isEmpty() && !hull.id.equals(id)) {
                throw new IllegalArgumentException("Ship file " + id + ".json declares id " + hull.id);
            }
            hull.id = id;
            hull.validate();
            if (SHIPS.containsKey(id)) {
                throw new IllegalArgumentException("Duplicate ship id: " + id);
            }
            SHIPS.put(id, hull);
            SHIP_LIST.add(hull);
        }
        if (SHIP_LIST.isEmpty()) {
            throw new IllegalStateException("No ship hulls loaded; check data/eveships/ships/_index.json");
        }
    }

    private static void loadModules() throws IOException {
        for (String id : readIndex("data/eveships/modules/_index.json")) {
            ModuleDef def = GSON.fromJson(readResource("data/eveships/modules/" + id + ".json"), ModuleDef.class);
            if (def.id != null && !def.id.isEmpty() && !def.id.equals(id)) {
                throw new IllegalArgumentException("Module file " + id + ".json declares id " + def.id);
            }
            def.id = id;
            def.validate();
            if (MODULES.containsKey(id)) {
                throw new IllegalArgumentException("Duplicate module id: " + id);
            }
            MODULES.put(id, def);
            MODULE_LIST.add(def);
        }
    }

    private static List<String> readIndex(String path) throws IOException {
        JsonArray array = GSON.fromJson(readResource(path), JsonArray.class);
        List<String> ids = new ArrayList<>();
        for (JsonElement e : array) {
            ids.add(e.getAsString());
        }
        return ids;
    }

    private static Reader readResource(String path) throws IOException {
        InputStream in = ShipDatabase.class.getClassLoader().getResourceAsStream(path);
        if (in == null) {
            throw new IOException("Missing resource: " + path);
        }
        return new InputStreamReader(in, StandardCharsets.UTF_8);
    }

    public static ShipHull ship(String id) {
        return SHIPS.get(id);
    }

    public static ModuleDef module(String id) {
        return MODULES.get(id);
    }

    public static Collection<ShipHull> ships() {
        return SHIP_LIST;
    }

    public static Collection<ModuleDef> modules() {
        return MODULE_LIST;
    }

    public static List<ModuleDef> modulesByCategory(ModuleCategory category) {
        List<ModuleDef> out = new ArrayList<>();
        for (ModuleDef m : MODULE_LIST) {
            if (m.category() == category) {
                out.add(m);
            }
        }
        return out;
    }
}

