package com.eveships.client.ui;

/**
 * One HUD widget inside a visual template's {@code "hud"} array.
 *
 * Fields (all optional except type):
 *   type      ring | bars | speed | hp_text | module_rack | target | banner |
 *             text | panel | image
 *   x, y      anchor position as a fraction of the screen (0..1)
 *   scale     widget scale (1.0 = normal, multiplied by the global uiScale)
 *   color     hex colour override for the widget's accent / text ("#RRGGBB" or "#AARRGGBB")
 *   text      text content for "text" widgets: supports {ship} {class} {race} {speed}
 *             {maxspeed} {shield} {armor} {hull} {cap} {maxcap} {waypoints}
 *   align     left | center | right (text widgets; the anchor is the text's start/center/end)
 *   width,height   pixels (at scale 1) for "panel", "image" (0 = image's own size)
 *   show      comma separated parts to show, e.g. "shield,armor,hull,cap"
 *   background  text widget: draw a panel behind the text
 *   image     file name under config/eveships-ui/images/
 *   columns   module_rack: number of tiles per row
 *   enabled   false hides the widget
 */
public final class EveWidget {
    public String type = "text";
    public String id = "";
    public double x = 0.5;
    public double y = 0.5;
    public double scale = 1.0;
    public String color = "";
    public String text = "";
    public String align = "left";
    public double width = 0;
    public double height = 0;
    public String show = "";
    public boolean background = false;
    public String image = "";
    public int columns = 5;
    public boolean enabled = true;

    /** True when the widget should draw the given part (empty "show" = all parts). */
    public boolean shows(String part) {
        if (this.show == null || this.show.isBlank()) {
            return true;
        }
        for (String s : this.show.split(",")) {
            if (s.trim().equalsIgnoreCase(part)) {
                return true;
            }
        }
        return false;
    }
}
