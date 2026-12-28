"""Exports the approved pixel UI to the Next.js app from the same source as the style guide.

Run from the project root:  python -P design/build-app-assets.py
Writes:
  src/app/pixel.css   — colour tokens, 9-slice frame images and textures as CSS custom properties
  src/lib/sprites.ts  — sprite data (hero, coin, icons) for the <Sprite> component
  java/src/main/java/web/SpriteData.java — the same for the Java version, with the newer character art
All of them are GENERATED — edit design/build-style-guide.py or design/sprites/ instead.
"""
import importlib.util
import json
import pathlib

ROOT = pathlib.Path(__file__).resolve().parent
APP = ROOT.parent
spec = importlib.util.spec_from_file_location("sg", ROOT / "build-style-guide.py")
sg = importlib.util.module_from_spec(spec)
spec.loader.exec_module(sg)
C = dict(sg.C)
C["butter-dark"] = "#8a6417"   # warning *text* on white (butter itself is too light to read)
C["rose-dark"] = "#9e3f47"     # late/danger *text* on white (rose itself is 3.8:1, under AA)

# Avatar layers (character creator): design/sprites/avatar/<category>/<key>.txt, each a 52x100 canvas,
# '.' = transparent. The starter art sits 8 rows down so hats have headroom. Names, prices, colours and
# draw order live in src/lib/avatar.ts.
AVATAR_W, AVATAR_H = 52, 100
AVATAR_SHADOW_TOP = 94


def avatar_layers():
    out = {}
    for f in sorted((ROOT / "sprites" / "avatar").glob("*/*.txt")):
        rows = f.read_text(encoding="utf-8").splitlines()
        key = f"{f.parent.name}/{f.stem}"
        assert len(rows) == AVATAR_H, f"{key}: {len(rows)} rows, expected {AVATAR_H}"
        for i, r in enumerate(rows):
            assert len(r) == AVATAR_W, f"{key} row {i}: {len(r)} chars, expected {AVATAR_W}"
        out[key] = rows
    return out


# The Java version's character: design/sprites/hero/<category>/<key>.txt, each a 64x100 canvas (see the README there).
# The app shows the middle 52 columns, so the cheering fists may reach outside the box.
HERO_CANVAS_W, HERO_CANVAS_H = 64, 100


def hero_layers():
    """name -> (x, y, rows), with the empty edges cut off to keep SpriteData.java small."""
    out = {}
    for f in sorted((ROOT / "sprites" / "hero").glob("*/*.txt")):
        rows = f.read_text(encoding="utf-8").splitlines()
        key = f"{f.parent.name}/{f.stem}"
        assert len(rows) == HERO_CANVAS_H, f"{key}: {len(rows)} rows, expected {HERO_CANVAS_H}"
        for i, r in enumerate(rows):
            assert len(r) == HERO_CANVAS_W, f"{key} row {i}: {len(r)} chars, expected {HERO_CANVAS_W}"
        ys = [i for i, r in enumerate(rows) if r.strip(".")]
        x0 = min(len(r) - len(r.lstrip(".")) for r in rows if r.strip("."))
        x1 = max(len(r.rstrip(".")) for r in rows)
        out[key] = (x0, ys[0], [r[x0:x1] for r in rows[ys[0]:ys[-1] + 1]])
    return out


# 11x12 achievement medal (original): slate ribbon, gold disc lit from top-left like the coin
MEDAL = [
    "ooo.....ooo",
    "ovo.....ovo",
    ".ovo...ovo.",
    "..ovo.ovo..",
    "...ooooo...",
    "..ogggggo..",
    ".ogwwggggo.",
    ".ogwggggso.",
    ".ogggggsso.",
    ".oggggssso.",
    "..ogsssso..",
    "...ooooo...",
]
assert all(len(r) == 11 for r in MEDAL) and len(MEDAL) == 12
MEDAL_PAL = {"o": C["ink"], "v": C["violet"], "g": C["butter"], "s": C["peach-dark"], "w": C["white"]}

# small 9x10 flame for the streak (original)
FLAME = [
    "....o....",
    "...oro...",
    "...orro..",
    "..orrro..",
    ".orryro..",
    ".oryyyro.",
    "oryywyyro",
    "oryywwyro",
    ".oryyyro.",
    "..ooooo..",
]
FLAME_PAL = {"o": C["ink"], "r": C["rose"], "y": C["butter"], "w": C["white"]}
LOCK = [
    "..ooo..",
    ".o...o.",
    ".o...o.",
    "ooooooo",
    "oyyyyyo",
    "oyyoyyo",
    "oyyoyyo",
    "ooooooo",
]


def frames():
    n = sg.nine
    f = {
        "panel": n(C["white"]), "panel-mint": n(C["mint"]), "panel-vl": n(C["violet-light"]),
        "dialog": sg.nine_double(C["white"]), "dialog-mint": sg.nine_double(C["mint"]),
        "banner": n(C["violet"]),
        "btn": n(C["violet"], edge=C["violet-dark"]), "btn-on": n(C["violet"], edge=C["violet-dark"], edge_top=True),
        "btn-sec": n(C["white"], edge=C["line"]), "btn-sec-on": n(C["white"], edge=C["line"], edge_top=True),
        "btn-buy": n(C["peach"], edge=C["peach-dark"]), "btn-buy-on": n(C["peach"], edge=C["peach-dark"], edge_top=True),
        "btn-danger": n(C["rose"], edge=C["ink"]), "btn-danger-on": n(C["rose"], edge=C["ink"], edge_top=True),
        "btn-off": n(C["line"], outline=C["gray"], edge=C["line"]),
        "input": n(C["white"], edge=C["mint"], edge_top=True),
        "input-focus": n(C["white"], outline=C["violet"], edge=C["mint"], edge_top=True),
        "slot": n(C["mint"], edge=C["mint-dark"], edge_top=True), "slot-locked": n(C["white"], outline=C["gray"]),
        "badge": n(C["white"], n=6, cut=1), "badge-rose": n(C["rose"], n=6, cut=1),
        "badge-violet": n(C["violet"], n=6, cut=1), "badge-butter": n(C["butter"], n=6, cut=1),
        "badge-mint": n(C["mint"], n=6, cut=1), "badge-vl": n(C["violet-light"], n=6, cut=1),
        "track": n(C["mint"], n=6, cut=1),
        "frame": n(C["white"]),
    }
    for r, fill, _ in sg.RANKS:
        f[f"rank-{r}"] = n(fill)
    return f


def css():
    out = ["/* GENERATED by design/build-app-assets.py — do not edit by hand. */", ":root {"]
    out += [f"  --{k}: {v};" for k, v in C.items()]
    out += [f'  --frame-{k}: url("{v}");' for k, v in frames().items()]
    store, stw = sg.stripes(C["white"], C["peach"])
    guild, _ = sg.stripes(C["white"], C["violet-light"])
    out += [
        f'  --tex-dots: url("{sg.DOTS}");',
        f'  --tex-store: url("{store}");',
        f'  --tex-guild: url("{guild}");',
        f"  --tex-stripe-size: {stw}px;",
        f'  --icon-arrow: url("{sg.uri(sg.runs_svg(sg.ARROW, {"#": C["ink"]}, 5, 3))}");',
        "}",
    ]
    return "\n".join(out) + "\n"


def ts():
    def sprite(name, rows, w, h):
        return f"export const {name}: SpriteData = {{ w: {w}, h: {h}, rows: {json.dumps(rows, indent=2)} }};\n"
    parts = [
        "// GENERATED by design/build-app-assets.py — do not edit by hand.\n",
        "export type SpriteData = { w: number; h: number; rows: string[] };\n",
        "export type Palette = Record<string, string>;\n\n",
        f"export const COLORS = {json.dumps(C, indent=2)} as const;\n\n",
        sprite("HERO", sg.HERO, sg.HERO_W, sg.HERO_H),
        sprite("HERO_SHADOW", sg.SHADOW, sg.HERO_W, 3),
        f"export const HERO_OUTFIT: Palette = {json.dumps(sg.OUTFIT, indent=2)};\n",
        f"export const HERO_SKINS: [string, string][] = {json.dumps([list(s) for s in sg.SKINS])};\n",
        f"export const HERO_HAIRS: [string, string][] = {json.dumps([list(h) for h in sg.HAIRS])};\n",
        f"export const HERO_SHADOW_TOP = {sg.SHADOW_TOP};\n",
        f"export const HERO_HAIR_NAMES: string[] = {json.dumps(sg.HAIR_NAMES)};\n\n",
        f"export const AVATAR_W = {AVATAR_W};\nexport const AVATAR_H = {AVATAR_H};\n",
        f"export const AVATAR_SHADOW_TOP = {AVATAR_SHADOW_TOP};\n",
        f"export const AVATAR_LAYERS: Record<string, string[]> = {json.dumps(avatar_layers(), indent=2)};\n\n",
        sprite("COIN", sg.COIN, 12, 12),
        f"export const COIN_PALETTE: Palette = {json.dumps(sg.COIN_PAL)};\n\n",
        sprite("ICON_CHECK", sg.CHECK, 7, 6),
        sprite("ICON_CURSOR", sg.CURSOR, 4, 7),
        sprite("ICON_FLAME", FLAME, 9, 10),
        f"export const FLAME_PALETTE: Palette = {json.dumps(FLAME_PAL)};\n\n",
        sprite("ICON_LOCK", LOCK, 7, 8),
        f"export const LOCK_PALETTE: Palette = {json.dumps({'o': C['ink'], 'y': C['butter']})};\n\n",
        sprite("ICON_MEDAL", MEDAL, 11, 12),
        f"export const MEDAL_PALETTE: Palette = {json.dumps(MEDAL_PAL)};\n\n",
        f"export const RANK_STYLE: Record<string, {{ fill: string; text: string }}> = "
        f"{json.dumps({r: {'fill': f, 'text': t} for r, f, t in sg.RANKS}, indent=2)};\n",
    ]
    return "".join(parts)


def java():
    """The same sprite data as a Java class, for the Java web version (java/src/main/java/web/SpriteData.java)."""
    def rows(name, r):
        assert all('"' not in x and "\\" not in x for x in r)
        body = ",\n".join(f'        "{x}"' for x in r)
        return f"    static final String[] {name} = {{\n{body}\n    }};\n"

    def chars(name, p):
        items = ", ".join(f"entry('{k}', \"{v}\")" for k, v in p.items())
        return f"    static final Map<Character, String> {name} = Map.ofEntries({items});\n"

    def strings(name, p):
        items = ",\n        ".join(f'entry("{k}", "{v}")' for k, v in p.items())
        return f"    static final Map<String, String> {name} = Map.ofEntries(\n        {items});\n"

    def layers(name, data):
        parts = []
        for key, (x, y, r) in data.items():
            assert all('"' not in line and "\\" not in line for line in r)
            body = ",\n".join(f'            "{line}"' for line in r)
            parts.append(f'        entry("{key}", new Layer({x}, {y}, new String[] {{\n{body}\n        }}))')
        return f"    static final Map<String, Layer> {name} = Map.ofEntries(\n" + ",\n".join(parts) + ");\n"
    parts = [
        "// GENERATED by design/build-app-assets.py — do not edit by hand.\n",
        "package web;\n\nimport static java.util.Map.entry;\n\nimport java.util.Map;\n\n",
        "/** Pixel-art data: each string is one row, each letter a palette colour, '.' = transparent. */\n",
        "final class SpriteData {\n\n    private SpriteData() {}\n\n",
        "    /** One piece of the character and where its top left corner sits on the canvas. */\n",
        "    record Layer(int x, int y, String[] rows) {}\n\n",
        strings("COLORS", C),
        f"    static final int CANVAS_W = {HERO_CANVAS_W};\n",
        f"    static final int AVATAR_W = {AVATAR_W};\n",
        f"    static final int AVATAR_H = {HERO_CANVAS_H};\n",
        f"    static final int AVATAR_SHADOW_TOP = {AVATAR_SHADOW_TOP};\n",
        layers("HERO_LAYERS", hero_layers()),
        rows("HERO_SHADOW", sg.SHADOW),
        rows("COIN", sg.COIN),
        chars("COIN_PALETTE", sg.COIN_PAL),
        rows("ICON_CHECK", sg.CHECK),
        rows("ICON_CURSOR", sg.CURSOR),
        rows("ICON_FLAME", FLAME),
        chars("FLAME_PALETTE", FLAME_PAL),
        rows("ICON_LOCK", LOCK),
        chars("LOCK_PALETTE", {"o": C["ink"], "y": C["butter"]}),
        rows("ICON_MEDAL", MEDAL),
        chars("MEDAL_PALETTE", MEDAL_PAL),
        strings("RANK_TEXT", {r: t for r, _, t in sg.RANKS}),
        "}\n",
    ]
    return "".join(parts)


if __name__ == "__main__":
    (APP / "src" / "app" / "pixel.css").write_text(css(), encoding="utf-8")
    (APP / "src" / "lib" / "sprites.ts").write_text(ts(), encoding="utf-8")
    java_out = APP / "java" / "src" / "main" / "java" / "web" / "SpriteData.java"
    java_out.parent.mkdir(parents=True, exist_ok=True)
    java_out.write_text(java(), encoding="utf-8")
    print("wrote src/app/pixel.css, src/lib/sprites.ts and java/.../web/SpriteData.java")
