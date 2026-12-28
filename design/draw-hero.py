"""Draws the character art of the Java version and writes it as text files, one letter per pixel.

Run from the project root:  python -P design/draw-hero.py
Writes design/sprites/hero/<category>/*.txt, each a 64x100 canvas with the feet on row 96.
Then run design/build-app-assets.py, which copies the art into web/SpriteData.java.

The text files can also be edited by hand, but running this script again overwrites the ones it draws.
The body is drawn from its joints (shoulder, elbow, hand ...), so a new pose is only a few numbers.
The letters are explained in design/sprites/hero/README.md.
"""
import math
import pathlib

OUT = pathlib.Path(__file__).resolve().parent / "sprites" / "hero"
W, H = 64, 100
CX, FEET = 32, 96  # where the drawing's (0, 0), the point between the feet, sits on the canvas


def rnd(v):
    return math.floor(v + .5)


class Art:
    """A canvas addressed from the point between the feet: x right, y down (so the body is at negative y)."""

    def __init__(self, dx=0, dy=0):
        self.px, self.dx, self.dy = {}, dx, dy

    def dot(self, x, y, c):
        self.px[x + self.dx, y + self.dy] = c

    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1):
            for x in range(x0, x1):
                self.dot(x, y, c)

    def plot(self, rows, x, y):
        for j, row in enumerate(rows):
            for i, c in enumerate(row):
                if c != ".":
                    self.dot(x + i, y + j, c)

    def poly(self, pts, c):
        for y in range(math.floor(min(p[1] for p in pts)), math.ceil(max(p[1] for p in pts)) + 1):
            s, xs = y + .5, []
            for a, b in zip(pts, pts[1:] + pts[:1]):
                if (a[1] <= s < b[1]) or (b[1] <= s < a[1]):
                    xs.append(a[0] + (s - a[1]) / (b[1] - a[1]) * (b[0] - a[0]))
            xs.sort()
            for a, b in zip(xs[::2], xs[1::2]):
                self.rect(rnd(a), y, rnd(b), y + 1, c)

    def limb(self, pts, radii, tones):
        """A rounded limb through the points; tones = main, light, dark. Light comes from the upper right."""
        r = max(radii) + 1
        for y in range(math.floor(min(p[1] for p in pts) - r), math.ceil(max(p[1] for p in pts) + r)):
            for x in range(math.floor(min(p[0] for p in pts) - r), math.ceil(max(p[0] for p in pts) + r)):
                best, light = 1e9, 0
                for i in range(len(pts) - 1):
                    (ax, ay), (bx, by) = pts[i], pts[i + 1]
                    dx, dy = bx - ax, by - ay
                    u = min(1, max(0, ((x + .5 - ax) * dx + (y + .5 - ay) * dy) / (dx * dx + dy * dy or 1e-6)))
                    rad = radii[i] + (radii[i + 1] - radii[i]) * u
                    ex, ey = x + .5 - ax - dx * u, y + .5 - ay - dy * u
                    d = math.hypot(ex, ey) - rad
                    if d < best:
                        best, light = d, (ex * .55 - ey * .83) / rad
                if best <= 0:
                    self.dot(x, y, tones[1] if light > .66 else tones[2] if light < -.45 else tones[0])

    def rows(self):
        assert all(-CX <= x < W - CX and -FEET <= y < H - FEET for x, y in self.px), "drawn outside the canvas"
        return ["".join(self.px.get((x - CX, y - FEET), ".") for x in range(W)) for y in range(H)]


# ---------------------------------------------------------------- head (its own coordinates, 25x30)
HEAD = [
    "........HHHHHHH..........",
    ".....HHHJJHHJJHHHHH......",
    "...HHHJJHHJJHHJJHHJJHHH..",
    "..HHHJHHHJJHHJJHHJJHHHJHH",
    "..HHHHHHHHHHHHHHHHHHHHJHH",
    ".hhHHHHHHHHHHHHHHHHHHHHHH",
    ".hhhHHHhHHHhHHHhHHHHhHHH.",
    ".hhhessssHssssHssHsssHHH.",
    ".hhhesSSSSSSSSSSSSSSSshH.",
    ".hheeSSSSSSSSSSSSSSSSSh..",
    ".hheeSSSSSSSSSSSSSSSSSe..",
    ".hheeSSSSSSSSSSSSSSSSSS..",
    ".hheSSSSSSSSSSSSSSSSSSS..",
    ".hheSSSSSSSSSSSSSSSSSSS..",
    ".hhesSSSSSSSSSSSSSSSSSS..",
    "..hesSSSSSSSSSSSSSSSSSS..",
    ".sssSSSSSSSSSSSSSSSSSSS..",
    "sSSsSSSSSSSSSSSSSSSSSSS..",
    "sSdsSSSSSSSSSSSSSSSSSSS..",
    "sSdsSSSSSSSSSSSSSSSSSSS..",
    ".sSsSSSSSSSSSSSSSSSSSSS..",
    ".sssSSSSSSSSSSSSSSSSSSS..",
    "...sSSSSSSSSSSSSSSSSSSS..",
    "...sSSSSSSSSSSSSSSSSSS...",
    "...ssSSSSSSSSSSSSSSSSS...",
    "....ssSSSSSSSSSSSSSSSS...",
    ".....ssSSSSSSSSSSSSSS....",
    "......sssSSSSSSSSSSSS....",
    "........sssSSSSSSSSs.....",
    "..........sssssssss......",
]
HAIR_LETTERS = "HhJe"
# G/g = the glasses' frame: they go to their own layer
EYES = {
    "normal": ["GGGGGGGG..GGGGGGGG", "gSSssSSgGGgSssSSSg", "gSnnnnSg..gnnnnSSg", "gSWPpWSg..gWPpWSSg", "gSsPPsSg..gsPPsSSg", ".gggggg....gggggg."],
    "sharp": ["GGGGGGGG..GGGGGGGG", "gnssSSSgGGgSSssnSg", "gSnnnnSg..gnnnnSSg", "gSWPpnSg..gnPpWSSg", "gSSssSSg..gSssSSSg", ".gggggg....gggggg."],
    "happy": ["GGGGGGGG..GGGGGGGG", "gSSSSSSgGGgSSSSSSg", "gSSnnSSg..gSnnSSSg", "gSnSSnSg..gnSSnSSg", "gSSssSSg..gSssSSSg", ".gggggg....gggggg."],
    "blink": ["GGGGGGGG..GGGGGGGG", "gSSSSSSgGGgSSSSSSg", "gSssssSg..gssssSSg", "gSnnnnSg..gnnnnSSg", "gSSSSSSg..gSSSSSSg", ".gggggg....gggggg."],
}
MOUTHS = {
    "firm": [(13, 23, "mmmmm"), (11, 24, "dMMMMMMMd"), (13, 25, "mmmmm")],
    "smile": [(11, 23, "M........M"), (12, 24, "MMMMMMMM"), (13, 25, "mmmmmm")],
    "grin": [(11, 23, "MWWWWWWWWM"), (11, 24, ".MWWWWWWM."), (11, 25, "..MMMMMM..")],
}


def expression(eyes, mouth, angry=False):
    a = Art()
    for x, y, row in [(6, 10, "BBBBBB"), (7, 11, "BBBBBBB"), (18, 10, "BBBBB"), (17, 11, "BBBBB")] if not angry else \
            [(5, 9, "BBBBB"), (7, 10, "BBBBBB"), (10, 11, "BBBB"), (19, 9, "BBBBB"), (17, 10, "BBBBB"), (17, 11, "BBB")]:
        a.plot([row], x, y)
    a.plot([r.replace("G", ".").replace("g", ".") for r in EYES[eyes]], 6, 13)
    for x, y, row in MOUTHS[mouth]:
        a.plot([row], x, y)
    return a


def glasses(sun):
    a = Art()
    keep = {"G": "a", "g": "b"}
    a.plot(["".join(keep.get(c, ".") for c in r) for r in EYES["normal"]], 6, 13)
    a.plot(["aaa"], 3, 13)
    a.plot(["b"], 3, 14)
    if sun:
        for x in (6, 16):
            a.rect(x, 13, x + 8, 18, "a")
            a.rect(x + 1, 18, x + 7, 19, "a")
            a.rect(x + 4, 14, x + 6, 15, "b")
            a.rect(x + 3, 15, x + 5, 16, "b")
    return a


def face():
    a = Art()
    a.plot(["".join("." if c in HAIR_LETTERS else c for c in r) for r in HEAD], 0, 0)
    a.rect(15, 14, 16, 20, "s")  # straight, narrow nose with a pointed tip
    a.rect(16, 15, 17, 21, "l")
    a.rect(17, 19, 18, 21, "l")
    a.dot(18, 20, "l")
    a.rect(14, 20, 16, 21, "s")
    a.plot(["ddds"], 15, 21)
    a.dot(15, 18, "d")
    a.dot(22, 10, "e")  # belongs to the face, so the end of the eyebrow covers it
    return a


def tuft(a, x, y, w, h, c):
    a.poly([(x - w, y), (x + w, y), (x + w * .35, y - h)], c)


def hair(style):
    a = Art()
    a.plot(["".join(c if c in HAIR_LETTERS else "." for c in r) for r in HEAD], 0, 0)
    del a.px[22, 10]
    if style == "spiky":
        for x, y, h in ((4, 5, 8), (8, 3, 9), (13, 2, 9), (18, 3, 9), (22, 5, 8)):
            tuft(a, x, y, 3.2, h, "H")
            tuft(a, x + 1, y, 1.2, h - 3, "J")
    if style == "messy":
        for x, y, h in ((4, 3, 4), (10, 1, 4), (16, 1, 3), (21, 3, 4)):
            tuft(a, x, y, 3, h, "H")
        for x in (6, 11, 16, 20):
            a.rect(x, 6, x + 3, 9, "H")
            a.dot(x, 9, "H")
            a.dot(x + 1, 7, "J")
    if style == "long":
        for x0, y0, x1, y1, c in ((1, 6, 5, 25, "H"), (0, 9, 2, 27, "h"), (2, 25, 5, 28, "h"), (3, 8, 4, 20, "J"),
                                  (22, 6, 24, 24, "H"), (21, 8, 22, 12, "H"), (5, 6, 19, 9, "H"), (5, 9, 12, 10, "H"),
                                  (8, 6, 14, 7, "J")):
            a.rect(x0, y0, x1, y1, c)
    return a


def oval(a, x0, x1, y0, y1, cx, cy, rx, ry, colour):
    for y in range(y0, y1):
        for x in range(x0, x1):
            m = math.hypot((x + .5 - cx) / rx, (y + .5 - cy) / ry)
            c = colour(x, y, m)
            if c:
                a.dot(x, y, c)


def tuck_hair(a, y1):
    """'_' rubs out what is underneath, so spiky hair doesn't poke through a cap."""
    for y in range(-9, y1):
        for x in range(-4, 30):
            if (x, y) not in a.px:
                a.dot(x, y, "_")


def cap():
    a = Art()
    a.poly([(2, 8), (2, 3), (5, -1), (10, -3), (17, -3), (21, -1), (24, 3), (24, 8)], "H")
    oval(a, 1, 26, -4, 8, 13, 8, 12, 11.5,
         lambda x, y, m: m < 1 and ("c" if x < 6 else "b" if 15 < x < 20 and y < 3 else "a"))
    a.rect(1, 7, 25, 9, "c")
    a.rect(14, 7, 31, 9, "a")
    a.rect(15, 9, 31, 10, "c")
    a.rect(16, 7, 29, 8, "b")
    a.rect(12, -5, 15, -3, "c")
    tuck_hair(a, 3)
    return a


def beanie():
    a = Art()
    oval(a, 1, 26, -5, 5, 13, 6, 12.4, 11.5,
         lambda x, y, m: m < 1 and ("c" if x < 6 or x % 5 == 0 else "b" if x > 14 and y < 1 else "a"))
    a.rect(0, 4, 26, 9, "b")
    for x in range(1, 26, 3):
        a.rect(x, 5, x + 1, 9, "a")
    a.rect(0, 8, 26, 9, "c")
    a.rect(10, -8, 16, -4, "b")
    a.rect(10, -5, 16, -4, "c")
    tuck_hair(a, 3)
    return a


def crown():
    a = Art()
    a.plot(["d......d......d",
            "a......a......a",
            "aa....aaa....aa",
            "aaa..aaaaa..aaa",
            "baaaaaaaaaaaaad",
            "baaaaaaaaaaaaad",
            "bacaaaacaaaacad",
            "baaaaaaaaaaaaaa",
            "bbbbbbbbbbbbbbb"], 6, -7)
    return a


def headphones():
    a = Art()
    oval(a, -2, 27, -4, 14, 12, 12, 12.5, 14.5,
         lambda x, y, m: .86 < m < 1.02 and (x < 4 or y < 5) and ("b" if y < 0 else "a"))
    a.rect(-1, 12, 5, 22, "a")
    a.rect(0, 13, 2, 20, "b")
    a.rect(4, 13, 6, 21, "c")
    a.rect(23, 9, 25, 20, "a")
    return a


def scarf():
    a = Art()
    a.poly([(-1, 26), (24, 26), (27, 30), (25, 35), (14, 38), (2, 36), (-3, 31)], "a")
    a.poly([(-3, 31), (2, 36), (14, 38), (25, 35), (26, 33), (14, 35.5), (3, 33.5)], "c")
    a.poly([(3, 34), (10, 35), (11, 47), (4, 47)], "a")
    a.poly([(3, 34), (5, 34), (6, 47), (4, 47)], "c")
    a.rect(4, 42, 11, 44, "b")
    for x in range(4, 11, 2):
        a.dot(x, 47, "a")
    for x in (0, 1, 7, 8, 18, 19, 24, 25):  # woven stripes around the neck
        for y in range(27, 38):
            if a.px.get((x, y)) == "a":
                a.dot(x, y, "b")
    for x, y in [p for p in a.px if 0 <= p[1] < 30 and 0 <= p[0] < 25 and HEAD[p[1]][p[0]] != "."]:
        del a.px[x, y]  # the chin stays in front
    return a


# ---------------------------------------------------------------- body
NEAR, FAR = ("U", "u", "g"), ("g", "U", "k")
CHEST = [(0, 9), (.08, 14), (.2, 18.4), (.4, 19), (.62, 16.2), (.85, 13), (1.1, 12.6)]  # half width, neck to hip


def half_width(u):
    for (a, wa), (b, wb) in zip(CHEST, CHEST[1:]):
        if u <= b:
            return wa + (wb - wa) * (u - a) / (b - a)
    return CHEST[-1][1]


def shoulders(a, x, y):
    def side(m):
        return [(x, y - 2), (x + m * 9, y - 2), (x + m * 12, y - 1), (x + m * 15, y + .3), (x + m * 18, y + 3),
                (x + m * 20, y + 8), (x + m * 19, y + 16), (x, y + 16)]
    a.poly(side(-1), "U")
    a.poly(side(1), "U")
    a.poly([(x - 9, y - 2), (x - 12, y - 1), (x - 15, y + .3), (x - 18, y + 3), (x - 15, y + 1.3), (x - 12, y), (x - 9, y - .5)], "u")
    a.poly([(x + 9, y - 2), (x + 12, y - 1), (x + 15, y + .3), (x + 18, y + 3), (x + 19, y + 6), (x + 14, y + 4.3), (x + 9, y + 2)], "u")


def hand(a, x, y, far, up):
    main, light, dark, line = ("s", "S", "d", "d") if far else ("S", "l", "s", "d")
    x, y = rnd(x), rnd(y)
    a.rect(x - 3, y - 3, x + 3, y + 3, main)
    a.rect(x - 4, y - 2, x + 4, y + 2, main)
    if up:
        a.rect(x - 3, y - 3, x + 3, y - 2, light)
        for i in (-2, 0, 2):
            a.dot(x + i, y - 1, dark)
        a.rect(x - 3, y + 2, x + 3, y + 3, dark)
    else:
        a.rect(x + 1, y - 2, x + 4, y, light)
        a.rect(x - 3, y + 2, x + 3, y + 3, dark)
        for i in (-2, 0, 2):
            a.dot(x + i, y + 1, line)


def arm(a, s, e, h, far):
    dx, dy = h[0] - e[0], h[1] - e[1]
    q = math.hypot(dx, dy) or 1
    ux, uy = dx / q, dy / q
    a.limb([h, (h[0] + ux * 2.8, h[1] + uy * 2.8)], [3.6, 3.4], ("C", "C", "c"))
    a.limb([s, e, h], [6.95, 5.2, 4], FAR if far else NEAR)
    hand(a, h[0] + ux * 5.8, h[1] + uy * 5.8, far, uy < 0)


def folded_arms(a, x, y):
    a.limb([(x + 15, y + 7), (x + 19, y + 17), (x - 5, y + 20)], [6.95, 5, 4], FAR)
    a.limb([(x + 6, y + 15), (x + 8.6, y + 14.8)], [3.9, 3.7], ("C", "C", "c"))
    a.limb([(x - 15, y + 7), (x - 19, y + 17), (x + 6, y + 15)], [6.95, 5.2, 4.2], NEAR)
    a.rect(x - 12, y + 20, x + 4, y + 21, "k")
    a.rect(x + 11, y + 11, x + 17, y + 18, "S")
    a.rect(x + 17, y + 12, x + 18, y + 17, "S")
    a.rect(x + 12, y + 11, x + 17, y + 12, "l")
    for j in (13, 15):
        a.rect(x + 13, y + j, x + 18, y + j + 1, "s")
    a.rect(x + 11, y + 17, x + 17, y + 18, "s")


def leg(a, hip, foot, far):
    d = math.hypot(foot[0] - hip[0], foot[1] - hip[1])
    m = max(7.7, d / 2 + .05)
    bend = math.sqrt(m * m - d * d / 4)  # the knee points to the right, the way the character faces
    knee = ((hip[0] + foot[0]) / 2 + (foot[1] - hip[1]) / d * bend, (hip[1] + foot[1]) / 2 - (foot[0] - hip[0]) / d * bend)
    a.limb([hip, knee, (foot[0], foot[1] - 1)], [6.5, 5.5, 4.5], ("t", "T", "t") if far else ("T", "v", "t"))
    shoe = ["..RFFFFF.......", ".RRFcFcFFf.....", ".RFFFFFFFFFff..", "FFFFFFFFFFFFFf.", "fffffffffffffff"]
    if far:
        shoe = [r.replace("c", "x").replace("f", "x").replace("F", "f").replace("R", "d") for r in shoe]
    a.plot(shoe, foot[0] - 6, foot[1])


def torso(a, neck, hip, outfit):
    (nx, ny), (px, py) = neck, hip
    h = py - ny
    at = lambda u: nx + (px - nx) * u
    bottom = rnd(py + h * .08)
    for y in range(ny, bottom + 1):
        u = (y - ny) / h
        c, w = at(u), half_width(u)
        for x in range(rnd(c - w), rnd(c + w)):
            r = (x + .5 - c) / w
            t = "g" if r < -.55 and u > .3 else "u" if .42 + u * .7 < r < .92 and u < .5 else "U"
            if y == bottom:
                t = "k" if r < -.1 else "g"
            a.dot(x, y, t)
        a.dot(rnd(c + 1), y, "g")
    X, Y = lambda u: rnd(at(u)), lambda u: rnd(ny + h * u)
    if outfit == "uniform":
        for u in (.44, .65, .86):
            x, y = rnd(at(u) + 1), Y(u)
            a.rect(x, y, x + 2, y + 2, "k")
            a.dot(x + 1, y, "L")
        a.rect(X(.4) - 9, Y(.42), X(.4) - 2, Y(.42) + 1, "g")
        a.rect(X(.4) + 6, Y(.42), X(.4) + 13, Y(.42) + 1, "U")
    if outfit == "hoodie":  # front pocket
        y = Y(.68)
        a.rect(X(.4) + 1, Y(0), X(.4) + 2, Y(1) + 1, "U")
        a.poly([(X(.7) - 6, y), (X(.7) + 8, y), (X(.8) + 11, Y(.96)), (X(.8) - 9, Y(.96))], "g")
        a.rect(X(.7) - 5, y, X(.7) + 7, y + 1, "u")
    if outfit == "deel":  # slanted trim and a sash
        a.rect(X(.4) + 1, Y(0), X(.4) + 2, Y(1) + 1, "U")
        for j in range(9):
            a.rect(X(.3) + 2 + j, Y(.3) + j, X(.3) + 4 + j, Y(.3) + j + 2, "L")
        w, y = half_width(.8), Y(.78)
        a.rect(rnd(at(.8) - w), y, rnd(at(.8) + w), y + 5, "K")
        a.rect(rnd(at(.8) - w), y + 4, rnd(at(.8) + w), y + 5, "D")
    if outfit == "track":  # zip and two stripes
        a.rect(X(.4) + 1, Y(.2), X(.4) + 2, Y(1), "L")
        for m in (-1, 1):
            a.rect(X(.4) + m * 9, Y(.3), X(.4) + m * 9 + 2, Y(.95), "L")


def collar(a, x, y, outfit):
    if outfit == "hoodie":
        a.poly([(x - 13, y - 6), (x + 14, y - 6), (x + 13, y + 2), (x + 6, y + 7), (x - 5, y + 7), (x - 12, y + 2)], "g")
        a.poly([(x - 12, y - 6), (x + 13, y - 6), (x + 11, y + 1), (x + 5, y + 4), (x - 4, y + 4), (x - 11, y + 1)], "U")
        a.poly([(x - 7, y - 6), (x + 9, y - 6), (x + 6, y + 2), (x + 1, y + 4), (x - 4, y + 2)], "k")
        a.rect(x - 3, y + 6, x - 2, y + 12, "C")
        a.rect(x + 4, y + 6, x + 5, y + 11, "C")
        a.poly([(x - 5, y - 9), (x + 7, y - 9), (x + 5, y), (x + 1, y + 2), (x - 3, y)], "s")
        return
    a.poly([(x - 8, y - 4), (x + 10, y - 4), (x + 9, y + 3), (x + 2, y + 5), (x - 7, y + 2)], "g")
    a.poly([(x + 6, y - 4), (x + 10, y - 4), (x + 9, y + 3), (x + 5, y + 3)], "U")
    a.poly([(x - 6, y - 5), (x + 8, y - 5), (x + 6, y + 1), (x + 2, y + 4), (x - 3, y + 1)], "C")
    a.rect(x - 6, y - 4, x - 5, y - 1, "c")
    a.poly([(x - 5, y - 9), (x + 7, y - 9), (x + 7, y - 3), (x + 2, y + 1), (x - 3, y - 2)], "s")
    a.rect(x - 5, y - 9, x + 7, y - 4, "d")
    a.rect(x + 4, y - 4, x + 6, y - 2, "S")


def body(outfit, breath=0, cheer=None):
    """Everything below the head. cheer = None (arms folded) or how far up the fists are, -1 to 1."""
    a = Art()
    hip = (0, -21 + (1 if cheer is not None and cheer < -.3 else 0))
    y0 = hip[1] - 27 + breath  # base of the neck
    neck = (0, y0 - 4)
    shoulders(a, *neck)
    if cheer is not None:
        up = lambda v, f: (v[0], y0 + v[1] - 4 * f)
        arm(a, (15, neck[1] + 8), up((26, 4 - cheer), .85), up((25, -6 - cheer * 3), .6), True)
    foot = 10 if cheer is None else 11
    leg(a, (6, hip[1] + 1), (foot, -5), True)
    leg(a, (-6, hip[1] + 1), (-foot, -5), False)
    torso(a, neck, hip, outfit)
    collar(a, 1, y0 + 2, outfit)
    if cheer is None:
        folded_arms(a, 0, neck[1] + 1)
    else:
        arm(a, (-15, neck[1] + 8), up((-26, 4 - cheer), .85), up((-24, -6 - cheer * 3), .6), False)
    return a


HEAD_AT = (-10, -79)  # where the head's corner sits while standing still


def save(name, a):
    f = OUT / f"{name}.txt"
    f.parent.mkdir(parents=True, exist_ok=True)
    f.write_text("\n".join(a.rows()) + "\n", encoding="utf-8")


def on_body(a):
    moved = Art(*HEAD_AT)
    for (x, y), c in a.px.items():
        moved.dot(x, y, c)
    return moved


def main():
    save("body/base", on_body(face()))
    for name, mouth in (("normal", "firm"), ("sharp", "firm"), ("happy", "smile")):
        angry = name == "sharp"
        save(f"eyes/{name}", on_body(expression(name, mouth, angry)))
        save(f"eyes/{name}-blink", on_body(expression("happy" if name == "happy" else "blink", mouth, angry)))
        save(f"eyes/{name}-cheer", on_body(expression(name, "grin", angry)))
    for style in ("short", "messy", "long", "spiky"):
        save(f"hair/{style}", on_body(hair(style)))
    for name, a in (("hat/cap", cap()), ("hat/beanie", beanie()), ("hat/crown", crown()), ("glasses/round", glasses(False)),
                    ("glasses/sun", glasses(True)), ("extra/scarf", scarf()), ("extra/headphones", headphones())):
        save(name, on_body(a))
    for outfit in ("uniform", "hoodie", "track", "deel"):
        save(f"outfit/{outfit}", body(outfit))
        save(f"outfit/{outfit}-breath", body(outfit, breath=1))
        for i, up in enumerate((0, .7071, 1, -.7071, -1)):
            save(f"outfit/{outfit}-cheer{i + 1}", body(outfit, cheer=up))
    print("wrote design/sprites/hero")


if __name__ == "__main__":
    main()
