package com.eveships.client.ui;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Player-customisable HUD layout. Three movable elements (main instrument cluster,
 * target plate, ship banner) each store their anchor as a fraction of the screen
 * (0..1) plus a scale factor; persisted to {@code config/eveships-ui.json}.
 */
public final class HudLayout {
    private HudLayout() {
    }

    public static final String MAIN = "main";
    public static final String TARGET = "target";
    public static final String BANNER = "banner";
    public static final String[] IDS = {MAIN, TARGET, BANNER};

    public static final double MIN_SCALE = 0.5;
    public static final double MAX_SCALE = 2.0;
    public static final double MIN_UI_SCALE = 0.6;
    public static final double MAX_UI_SCALE = 1.8;

    /** Global UI scale: multiplies every HUD element and every mod screen. */
    public static double uiScale = 1.0;

    /** Name of the active visual UI template (样板 / theme). */
    public static String theme = "";

    public static final class Elem {
        public double fx;
        public double fy;
        public double scale;

        public Elem(double fx, double fy, double scale) {
            this.fx = fx;
            this.fy = fy;
            this.scale = scale;
        }

        public Elem() {
        }
    }

    private static final class Data {
        Elem main = new Elem(0.50, 0.895, 1.0);
        Elem target = new Elem(0.50, 0.085, 1.0);
        Elem banner = new Elem(0.008, 0.011, 1.0);
        double uiScale = 1.0;
        String theme = "";
    }

    public static Elem main = new Elem(0.50, 0.895, 1.0);
    public static Elem target = new Elem(0.50, 0.085, 1.0);
    public static Elem banner = new Elem(0.008, 0.011, 1.0);

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static boolean loaded;

    public static Elem get(String id) {
        switch (id) {
            case TARGET: return target;
            case BANNER: return banner;
            default: return main;
        }
    }

    public static void resetDefaults() {
        Data d = new Data();
        main = d.main;
        target = d.target;
        banner = d.banner;
        uiScale = 1.0;
        theme = "";
    }

    /** Effective scale of one element (its own scale times the global UI scale). */
    public static double effectiveScale(Elem e) {
        return e.scale * uiScale;
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("eveships-ui.json");
    }

    /** Load from config/eveships-ui.json (missing file -> defaults). */
    public static void load() {
        loaded = true;
        EveThemes.ensureDefaults(); // create config/eveships-ui/ + sample visual themes on first run
        try {
            Path p = file();
            if (Files.exists(p)) {
                Data d = GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8), Data.class);
                if (d != null) {
                    if (d.main != null) main = d.main;
                    if (d.target != null) target = d.target;
                    if (d.banner != null) banner = d.banner;
                    if (d.uiScale > 0) {
                        uiScale = clamp(d.uiScale, MIN_UI_SCALE, MAX_UI_SCALE);
                    }
                    if (d.theme != null) {
                        theme = d.theme;
                    }
                }
            }
        } catch (Exception ignored) {
            // a broken/corrupt layout file must never crash the HUD: keep the defaults
        }
        clampAll();
        EveThemes.applyByName(theme); // palette + component variants from the theme template
        if (EveThemes.active() != null) {
            theme = EveThemes.active().name;
        }
    }

    public static void save() {
        try {
            Data d = new Data();
            d.main = main;
            d.target = target;
            d.banner = banner;
            d.uiScale = uiScale;
            d.theme = theme;
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(d), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    private static void clampAll() {
        for (String id : IDS) {
            Elem e = get(id);
            e.fx = clamp(e.fx, 0.0, 1.0);
            e.fy = clamp(e.fy, 0.0, 1.0);
            e.scale = clamp(e.scale, MIN_SCALE, MAX_SCALE);
        }
    }

    private static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
