package com.eveships.client.ui;

/**
 * One visual UI template ("UI 样板"): a colour palette plus component variants
 * (circular ring gauges vs bar gauges, panel corners / frame, active-module glow,
 * locked-target frame). Loaded from config/eveships-ui/*.json.
 */
public final class EveTheme {
    public String name = "EVE 经典 · 深空青";
    public String description = "默认样式：深蓝黑面板 · 青色角标 · 圆形电容环";
    public Colors colors = new Colors();
    public Components components = new Components();
    /** Optional custom HUD: a list of widgets. Non-empty => the legacy 3-element HUD is not used. */
    public java.util.List<EveWidget> hud = new java.util.ArrayList<>();
    /** Source file name inside config/eveships-ui/ (not serialised). */
    public transient String file = "";

    /** All colours are hex strings: "RRGGBB" (opaque) or "AARRGGBB". */
    public static final class Colors {
        public String panel = "#E6081219";
        public String panelHead = "#D80E1F2A";
        public String inset = "#66040A0E";
        public String row = "#9910202A";
        public String rowHover = "#D0163C4C";
        public String rowActive = "#CC1A4556";
        public String border = "#FF2A6072";
        public String borderDim = "#882A6072";
        public String accent = "#FF4FD8FF";
        public String accentDim = "#994FD8FF";
        public String text = "#FFD8EAF2";
        public String dim = "#FF7F97A6";
        public String gold = "#FFFFC65A";
        public String green = "#FF6FF0A4";
        public String red = "#FFFF5E5E";
        public String orange = "#FFFFA23C";
        public String shield = "#FF3E8FE8";
        public String armor = "#FFD9A431";
        public String hull = "#FFC84040";
        public String cap = "#FF32D8D8";
        public String btn = "#FF17303C";
        public String btnHover = "#FF24566A";
        public String track = "#FF16262E";
        public String barTrack = "#FF0A141A";
    }

    /** Visual component variants. */
    public static final class Components {
        /** "ring" = circular capacitor ring + shield/armor/hull arcs; "bars" = stacked bar gauges. */
        public String gauge = "ring";
        /** Corner brackets on panels. */
        public boolean corners = true;
        /** Thin panel border. */
        public boolean frame = true;
        /** Bright double border on active module tiles. */
        public boolean glow = true;
        /** Gold pulsing frame around the locked-target plate. */
        public boolean targetFrame = true;
    }

    public static EveTheme defaultTheme() {
        return new EveTheme();
    }

    /** Parse a hex colour ("RRGGBB" or "AARRGGBB"); returns fallback when invalid. */
    public static int parseColor(String s, int fallback) {
        if (s == null) {
            return fallback;
        }
        s = s.trim();
        if (s.startsWith("#")) {
            s = s.substring(1);
        }
        try {
            long v = Long.parseLong(s, 16);
            if (s.length() <= 6) {
                v |= 0xFF000000L;
            }
            return (int) v;
        } catch (Exception e) {
            return fallback;
        }
    }
}
