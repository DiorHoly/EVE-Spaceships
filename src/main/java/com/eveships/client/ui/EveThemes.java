package com.eveships.client.ui;

import com.eveships.EveShipsMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Visual UI templates ("UI 样板" = theme): palette + component variants, one *.json
 * per file in {@code config/eveships-ui/}. Seven sample themes are generated on first
 * run; the folder is re-scanned whenever the in-game template picker opens.
 */
public final class EveThemes {
    private EveThemes() {
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static EveTheme active;

    public static Path folder() {
        return FMLPaths.CONFIGDIR.get().resolve("eveships-ui");
    }

    public static EveTheme active() {
        return active;
    }

    public static String activeName() {
        return active != null ? active.name : "";
    }

    private static final String[][] SAMPLES = {
            {"01-classic.json", """
                    {
                      "name": "EVE 经典 · 深空青",
                      "description": "默认样式：深蓝黑面板 · 青色角标 · 圆形电容环",
                      "colors": {
                        "panel": "#E6081219",
                        "panelHead": "#D80E1F2A",
                        "inset": "#66040A0E",
                        "row": "#9910202A",
                        "rowHover": "#D0163C4C",
                        "rowActive": "#CC1A4556",
                        "border": "#FF2A6072",
                        "borderDim": "#882A6072",
                        "accent": "#FF4FD8FF",
                        "accentDim": "#994FD8FF",
                        "text": "#FFD8EAF2",
                        "dim": "#FF7F97A6",
                        "gold": "#FFFFC65A",
                        "green": "#FF6FF0A4",
                        "red": "#FFFF5E5E",
                        "orange": "#FFFFA23C",
                        "shield": "#FF3E8FE8",
                        "armor": "#FFD9A431",
                        "hull": "#FFC84040",
                        "cap": "#FF32D8D8",
                        "btn": "#FF17303C",
                        "btnHover": "#FF24566A",
                        "track": "#FF16262E",
                        "barTrack": "#FF0A141A"
                      },
                      "components": {
                        "gauge": "ring",
                        "corners": true,
                        "frame": true,
                        "glow": true,
                        "targetFrame": true
                      }
                    }
                    """},
            {"02-amarr-gold.json", """
                    {
                      "name": "艾玛 · 黑金",
                      "description": "黑金面板 · 金色角标 · 圆形电容环（艾玛风）",
                      "colors": {
                        "panel": "#F00D0B08",
                        "panelHead": "#E01A1410",
                        "inset": "#70080503",
                        "row": "#991A1510",
                        "rowHover": "#D02A2118",
                        "rowActive": "#CC332619",
                        "border": "#FF7A5A22",
                        "borderDim": "#887A5A22",
                        "accent": "#FFE8C060",
                        "accentDim": "#99E8C060",
                        "text": "#FFF2E6C8",
                        "dim": "#FFA08A60",
                        "gold": "#FFFFD070",
                        "green": "#FFA8D070",
                        "red": "#FFFF6A50",
                        "orange": "#FFFFB040",
                        "shield": "#FF6FA8E0",
                        "armor": "#FFD8A030",
                        "hull": "#FFD05040",
                        "cap": "#FFE8C060",
                        "btn": "#FF2A2114",
                        "btnHover": "#FF4A3A20",
                        "track": "#FF2A2015",
                        "barTrack": "#FF14100A"
                      },
                      "components": {
                        "gauge": "ring",
                        "corners": true,
                        "frame": true,
                        "glow": true,
                        "targetFrame": true
                      }
                    }
                    """},
            {"03-caldari-blue.json", """
                    {
                      "name": "加达里 · 寒蓝",
                      "description": "深蓝面板 · 冰蓝强调色 · 圆形电容环（加达里风）",
                      "colors": {
                        "panel": "#F0050E18",
                        "panelHead": "#E00A1A2A",
                        "inset": "#70030A12",
                        "row": "#990C1A28",
                        "rowHover": "#D0142E44",
                        "rowActive": "#CC173B58",
                        "border": "#FF2E5C8A",
                        "borderDim": "#882E5C8A",
                        "accent": "#FF66B8FF",
                        "accentDim": "#9966B8FF",
                        "text": "#FFE0EEFF",
                        "dim": "#FF7C96B0",
                        "gold": "#FFFFD070",
                        "green": "#FF7FE0B0",
                        "red": "#FFFF6A6A",
                        "orange": "#FFFFB050",
                        "shield": "#FF4F9FF0",
                        "armor": "#FFD8B040",
                        "hull": "#FFD05050",
                        "cap": "#FF56D0F0",
                        "btn": "#FF10263A",
                        "btnHover": "#FF1E4466",
                        "track": "#FF152636",
                        "barTrack": "#FF0A1620"
                      },
                      "components": {
                        "gauge": "ring",
                        "corners": true,
                        "frame": true,
                        "glow": true,
                        "targetFrame": true
                      }
                    }
                    """},
            {"04-gallente-teal.json", """
                    {
                      "name": "盖伦特 · 青绿",
                      "description": "墨绿面板 · 青绿强调色 · 圆形电容环（盖伦特风）",
                      "colors": {
                        "panel": "#F0041210",
                        "panelHead": "#E00A201C",
                        "inset": "#70030A08",
                        "row": "#990D201C",
                        "rowHover": "#D0153A32",
                        "rowActive": "#CC1A4A3E",
                        "border": "#FF2A6A5A",
                        "borderDim": "#882A6A5A",
                        "accent": "#FF55E0B0",
                        "accentDim": "#9955E0B0",
                        "text": "#FFDDF5EC",
                        "dim": "#FF7FA89C",
                        "gold": "#FFFFD070",
                        "green": "#FF7FF0A0",
                        "red": "#FFFF665C",
                        "orange": "#FFFFAA50",
                        "shield": "#FF4FA8D8",
                        "armor": "#FFD8B040",
                        "hull": "#FFC85050",
                        "cap": "#FF55E0C0",
                        "btn": "#FF12302A",
                        "btnHover": "#FF1E5246",
                        "track": "#FF122420",
                        "barTrack": "#FF081410"
                      },
                      "components": {
                        "gauge": "ring",
                        "corners": true,
                        "frame": true,
                        "glow": true,
                        "targetFrame": true
                      }
                    }
                    """},
            {"05-minmatar-rust.json", """
                    {
                      "name": "米玛塔尔 · 锈红",
                      "description": "锈红面板 · 橙红强调色 · 圆形电容环（米玛塔尔风）",
                      "colors": {
                        "panel": "#F0120A08",
                        "panelHead": "#E022120C",
                        "inset": "#700A0503",
                        "row": "#991C120C",
                        "rowHover": "#D02E1E14",
                        "rowActive": "#CC3E281A",
                        "border": "#FF7A3A24",
                        "borderDim": "#887A3A24",
                        "accent": "#FFFF8A50",
                        "accentDim": "#99FF8A50",
                        "text": "#FFF5E6D8",
                        "dim": "#FFA88A78",
                        "gold": "#FFFFC060",
                        "green": "#FFA0D070",
                        "red": "#FFFF6050",
                        "orange": "#FFFFA040",
                        "shield": "#FF6FA0D8",
                        "armor": "#FFD0A040",
                        "hull": "#FFD05040",
                        "cap": "#FFFF8A50",
                        "btn": "#FF2A1A10",
                        "btnHover": "#FF4A2E1A",
                        "track": "#FF2A1A12",
                        "barTrack": "#FF140C08"
                      },
                      "components": {
                        "gauge": "ring",
                        "corners": true,
                        "frame": true,
                        "glow": true,
                        "targetFrame": true
                      }
                    }
                    """},
            {"06-flat-bars.json", """
                    {
                      "name": "极简 · 条形仪表",
                      "description": "无角标 · 无边框 · 条形仪表（平直灰调组件）",
                      "colors": {
                        "panel": "#E60E0E10",
                        "panelHead": "#D818181C",
                        "inset": "#70121216",
                        "row": "#9916161A",
                        "rowHover": "#D026262C",
                        "rowActive": "#CC2C2C34",
                        "border": "#FF3A3A44",
                        "borderDim": "#883A3A44",
                        "accent": "#FFC0C0D0",
                        "accentDim": "#99C0C0D0",
                        "text": "#FFE8E8F0",
                        "dim": "#FF909098",
                        "gold": "#FFFFD070",
                        "green": "#FF88E0A0",
                        "red": "#FFE06060",
                        "orange": "#FFF0A050",
                        "shield": "#FF6FA8E0",
                        "armor": "#FFC8A050",
                        "hull": "#FFC05858",
                        "cap": "#FF9AD8D8",
                        "btn": "#FF24242C",
                        "btnHover": "#FF3A3A48",
                        "track": "#FF2A2A30",
                        "barTrack": "#FF17171B"
                      },
                      "components": {
                        "gauge": "bars",
                        "corners": false,
                        "frame": false,
                        "glow": false,
                        "targetFrame": false
                      }
                    }
                    """},
            {"07-neon-purple.json", """
                    {
                      "name": "霓虹 · 紫电",
                      "description": "近黑紫面板 · 品红霓虹强调 · 圆形电容环",
                      "colors": {
                        "panel": "#F00A0514",
                        "panelHead": "#E0140A28",
                        "inset": "#7006030C",
                        "row": "#99140A24",
                        "rowHover": "#D0221140",
                        "rowActive": "#CC2A1650",
                        "border": "#FF5A3A9A",
                        "borderDim": "#885A3A9A",
                        "accent": "#FFE070FF",
                        "accentDim": "#99E070FF",
                        "text": "#FFF0E6FF",
                        "dim": "#FF9A8AC0",
                        "gold": "#FFFFE060",
                        "green": "#FF70F0C0",
                        "red": "#FFFF5A8A",
                        "orange": "#FFFFA050",
                        "shield": "#FF6FA0F0",
                        "armor": "#FFE0C050",
                        "hull": "#FFFF5A70",
                        "cap": "#FF60F0E0",
                        "btn": "#FF1A1030",
                        "btnHover": "#FF33205A",
                        "track": "#FF20142E",
                        "barTrack": "#FF0C0814"
                      },
                      "components": {
                        "gauge": "ring",
                        "corners": true,
                        "frame": true,
                        "glow": true,
                        "targetFrame": true
                      }
                    }
                    """},
    {"08-custom-widgets.json", """
{
  "name": "全自定义 · Widget 示例",
  "description": "用 hud 数组逐件摆放：圆环 + 速度 + 血条文字 + 模块栏 + 目标 + 横幅 + 自定义文字",
  "colors": {
    "panel": "#E6081219",
    "panelHead": "#D80E1F2A",
    "inset": "#66040A0E",
    "row": "#9910202A",
    "rowHover": "#D0163C4C",
    "rowActive": "#CC1A4556",
    "border": "#FF2A6072",
    "borderDim": "#882A6072",
    "accent": "#FF4FD8FF",
    "accentDim": "#994FD8FF",
    "text": "#FFD8EAF2",
    "dim": "#FF7F97A6",
    "gold": "#FFFFC65A",
    "green": "#FF6FF0A4",
    "red": "#FFFF5E5E",
    "orange": "#FFFFA23C",
    "shield": "#FF3E8FE8",
    "armor": "#FFD9A431",
    "hull": "#FFC84040",
    "cap": "#FF32D8D8",
    "btn": "#FF17303C",
    "btnHover": "#FF24566A",
    "track": "#FF16262E",
    "barTrack": "#FF0A141A"
  },
  "components": {
    "gauge": "ring",
    "corners": true,
    "frame": true,
    "glow": true,
    "targetFrame": true
  },
  "hud": [
    { "type": "ring", "x": 0.5, "y": 0.895, "scale": 1.0 },
    { "type": "speed", "x": 0.3875, "y": 0.839, "scale": 1.0 },
    { "type": "hp_text", "x": 0.3875, "y": 0.898, "scale": 1.0 },
    { "type": "module_rack", "x": 0.5604, "y": 0.857, "scale": 1.0, "columns": 5 },
    { "type": "target", "x": 0.5, "y": 0.085, "scale": 1.0 },
    { "type": "banner", "x": 0.008, "y": 0.011, "scale": 1.0 },
    { "type": "text", "x": 0.992, "y": 0.014, "align": "right",
      "text": "★ {ship}  ·  {speed} m/s", "color": "#FF9FE8FF" }
  ]
}
                    """},
    };

    private static final String README = """
            EVE Spaceships — UI 样板（视觉主题 / HUD Themes）文件夹
            ========================================================
            
            这个文件夹是模组自动生成的。每个 .json 文件就是一个「UI 样板」——它决定界面的**视觉风格**：
            配色（调色板）+ 组件的形态（圆形环 or 条形仪表、角标 / 边框 / 发光 / 目标描边）。
            
            怎么用
            ------
            1) 游戏里按 H 打开「HUD 布局编辑」→ 右上角「UI 样板 ▸」→ 列表里**点一行**即可切换（立即生效并自动保存）。
            2) 想自己做一个：复制这里的任意 .json → 改名 → 改里面的颜色 / 组件开关 → 回游戏里点「重新扫描」→ 就会出现并可选。
            3) 位置 / 大小 是另一套设置（在布局编辑器里拖动 / 滚轮缩放），与样板（风格）互不影响。
            
            样板 JSON 格式
            --------------
            {
              "name": "我的样板",
              "description": "一句话说明（可省略）",
              "colors": { ...见下... },
              "components": {
                "gauge": "ring",       "ring" = 圆形电容环 + 盾/甲/结构弧；"bars" = 条形仪表
                "corners": true,       false = 面板不画角标
                "frame": true,         false = 面板不画细边框
                "glow": true,          false = 激活模块不画发光双描边
                "targetFrame": true    false = 锁定目标面板不画金色脉动框
              }
            }
            
            颜色写法： "RRGGBB"（不透明）或 "AARRGGBB"（带透明度，前两位是 alpha，如 #E6 = 90% 不透明）。
            常用颜色键（都可以在 colors 里覆盖，没写的用默认值）：
              panel        面板底色           panelHead    标题栏底色       inset      内嵌底板
              row          列表行底色         rowHover     悬停行           rowActive  选中行
              border       面板边框           borderDim    弱边框
              accent       强调色（标题/高亮） accentDim    弱强调
              text         正文               dim          次要文字
              gold         金色（目标/选中）   green  green-ok  red  orange
              shield       护盾（蓝）         armor       装甲（金）       hull       结构（红）
              cap          电容（青）         btn         按钮底色         btnHover   按钮悬停
              track        环形仪表轨道       barTrack     条形仪表轨道
            
            提示：把相关颜色都改掉（面板、边框、强调色、文本、按钮）才能看出完整风格；只改 accent 会有混搭感。
            
            ──── 进阶：完全自定义 HUD（"hud" 数组）────
            样板里再加一个 "hud" 数组，就能逐件摆放 HUD 组件（没写 hud 时用原来的三元素布局 main/target/banner）。
            每个 widget 是一个对象："type" 必填，其余可选：
              type      ring | bars | speed | hp_text | module_rack | target | banner | text | panel | image
              x, y      锚点占屏幕的比例（0~1）。ring=环心 · bars=面板中心 · target=面板中心 · 其余=左上角
              scale     该 widget 的缩放（默认 1.0；还会再乘整体 uiScale）
              color     覆盖该 widget 的颜色（text = 文字色；panel = 边框色），如 "#FFFFD070"
              text      text 用：支持占位符 {ship} {class} {race} {speed} {maxspeed}
                        {shield} {armor} {hull} {cap} {maxcap} {waypoints} {firemode}
              align     text 对齐：left | center | right（锚点分别在文字左端 / 中点 / 右端）
              width,height  panel / image 的像素尺寸（image 写 0 = 用图片原尺寸）
              background  text 用：true = 文字后面画一块面板底
              image     image 用：config/eveships-ui/images/ 里的 PNG 文件名
              columns   module_rack 每行几个图标（默认 5）
              enabled   false = 隐藏这个 widget
            例子（完整例子见 08-custom-widgets.json）：
              "hud": [
                { "type": "ring", "x": 0.5, "y": 0.895, "scale": 1.0 },
                { "type": "speed", "x": 0.3875, "y": 0.839 },
                { "type": "module_rack", "x": 0.5604, "y": 0.857, "columns": 5 },
                { "type": "text", "x": 0.992, "y": 0.014, "align": "right",
                  "text": "★ {ship} · {speed} m/s", "color": "#FF9FE8FF" },
                { "type": "image", "x": 0.01, "y": 0.90, "image": "logo.png", "scale": 0.5 }
              ]
            自定义图片：把 PNG 放进 config/eveships-ui/images/（例如 logo.png），再用 image widget 引用。
            在游戏里按 H 进布局编辑：widget 模式同样可以拖动 / 滚轮缩放 / 方向键微调，改动会写回该样板的 .json。
            
            """;

    /** Old layout-preset templates (no "colors"/"components") are renamed to *.json.bak. */
    private static void migrateOldLayoutTemplates(Path dir) {
        try (Stream<Path> files = Files.list(dir)) {
            files.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase().endsWith(".json"))
                    .toList()
                    .forEach(p -> {
                        try {
                            String s = Files.readString(p, StandardCharsets.UTF_8);
                            if (s.contains("\"colors\"") || s.contains("\"components\"")) {
                                return;
                            }
                            Files.move(p, p.resolveSibling(p.getFileName() + ".bak"),
                                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        } catch (Exception ignored) {
                        }
                    });
        } catch (Exception ignored) {
        }
    }

    /** Create the template folder, README and the built-in sample themes (missing files only). */
    public static void ensureDefaults() {
        try {
            Path dir = folder();
            Files.createDirectories(dir);
            Files.createDirectories(dir.resolve("images"));
            migrateOldLayoutTemplates(dir);
            // always refresh the README so documentation updates reach existing installs
            Files.writeString(dir.resolve("README.txt"), README, StandardCharsets.UTF_8);
            for (String[] s : SAMPLES) {
                Path f = dir.resolve(s[0]);
                if (!Files.exists(f)) {
                    Files.writeString(f, s[1], StandardCharsets.UTF_8);
                }
            }
        } catch (Exception e) {
            EveShipsMod.LOGGER.warn("eveships-ui theme folder could not be prepared: {}", e.toString());
        }
    }

    /** All valid *.json theme templates in the folder, sorted by file name. */
    public static List<EveTheme> loadAll() {
        List<EveTheme> out = new ArrayList<>();
        Path dir = folder();
        if (!Files.isDirectory(dir)) {
            return out;
        }
        try (Stream<Path> files = Files.list(dir)) {
            files.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase().endsWith(".json"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase()))
                    .forEach(p -> {
                        try {
                            EveTheme t = GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8), EveTheme.class);
                            if (t != null) {
                                if (t.name == null || t.name.isBlank()) {
                                    t.name = p.getFileName().toString().replaceFirst("(?i)\\.json$", "");
                                }
                                if (t.description == null) {
                                    t.description = "";
                                }
                                if (t.colors == null) {
                                    t.colors = new EveTheme.Colors();
                                }
                                if (t.components == null) {
                                    t.components = new EveTheme.Components();
                                }
                                t.file = p.getFileName().toString();
                                out.add(t);
                            }
                        } catch (Exception e) {
                            EveShipsMod.LOGGER.warn("bad UI theme {}: {}", p.getFileName(), e.toString());
                        }
                    });
        } catch (Exception e) {
            EveShipsMod.LOGGER.warn("could not scan UI themes: {}", e.toString());
        }
        return out;
    }

    /** Apply a theme (palette + component variants) and remember it as active. */
    public static void apply(EveTheme t) {
        if (t == null) {
            t = EveTheme.defaultTheme();
        }
        EveUi.applyTheme(t);
        active = t;
    }

    /** Write the active theme (with any in-game widget edits) back to its JSON file. */
    public static void saveActiveTheme() {
        EveTheme t = active;
        if (t == null || t.file == null || t.file.isEmpty()) {
            return;
        }
        try {
            Files.createDirectories(folder());
            Files.writeString(folder().resolve(t.file), GSON.toJson(t), StandardCharsets.UTF_8);
        } catch (Exception e) {
            EveShipsMod.LOGGER.warn("could not save UI theme {}: {}", t.file, e.toString());
        }
    }

    /** Apply the theme with the given name; falls back to the built-in default theme. */
    public static void applyByName(String name) {
        if (name != null && !name.isBlank()) {
            for (EveTheme t : loadAll()) {
                if (name.equals(t.name)) {
                    apply(t);
                    return;
                }
            }
        }
        apply(EveTheme.defaultTheme());
    }
}
