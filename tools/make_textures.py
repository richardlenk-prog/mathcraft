#!/usr/bin/env python3
"""Zeichnet die Texturen der drei Wächter (64x64, Aufbau wie ein Spieler-Skin, breite Arme).

Aufruf:  python3 tools/make_textures.py            schreibt die PNGs in die Mod
         python3 tools/make_textures.py ORDNER     zusätzlich eine Vorschau nach ORDNER
"""
import os
import sys

from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "mathcraft", "textures", "entity")

SKIN, SKIN_D = "#c99572", "#a87656"
CHAIN, CHAIN_D, CHAIN_L = "#8a8f97", "#5d6168", "#a9aeb6"
LEATHER, LEATHER_D = "#6b4a2a", "#4a321c"
PANTS, PANTS_D = "#474349", "#35323a"
BOOT, BOOT_D = "#3a2a1b", "#2a1e13"
RED, RED_D, CREAM = "#a8372c", "#7a2720", "#e8e2d2"
GREEN, GREEN_D = "#4f6b3a", "#3f5a2f"
GOLD = "#d4a93c"

# Position jeder Fläche in der Textur: (x, y, Breite, Höhe)
def box(u, v, w, h, d):
    return {
        "top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d),
        "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
        "left": (u + d + w, v + d, d, h), "back": (u + d + w + d, v + d, w, h),
    }

HEAD = box(0, 0, 8, 8, 8)
NOSE = box(24, 0, 2, 4, 2)
BODY = box(16, 16, 8, 12, 4)
ARM_R = box(40, 16, 4, 12, 4)
ARM_L = box(32, 48, 4, 12, 4)
LEG_R = box(0, 16, 4, 12, 4)
LEG_L = box(16, 48, 4, 12, 4)
SIDES = ("right", "front", "left", "back")


def fill(img, part, face, colour, x=0, y=0, w=None, h=None):
    fx, fy, fw, fh = part[face]
    w = fw - x if w is None else w
    h = fh - y if h is None else h
    if w > 0 and h > 0:
        ImageDraw.Draw(img).rectangle([fx + x, fy + y, fx + x + w - 1, fy + y + h - 1], fill=colour)


def band(img, part, y, h, colour):
    for face in SIDES:
        fill(img, part, face, colour, 0, y, None, h)


def solid(img, part, colour):
    for face in part:
        fill(img, part, face, colour)


def chain(img, part, y=0, h=None, caps=True):
    """Kettengeflecht: versetzte helle und dunkle Ringe."""
    faces = SIDES + (("top",) if caps else ())
    for face in faces:
        fx, fy, fw, fh = part[face]
        rows = range(fh) if face == "top" else range(y, fh if h is None else min(fh, y + h))
        for j in rows:
            for i in range(fw):
                c = CHAIN if (i + j) % 2 == 0 else (CHAIN_D if j % 2 == 0 else CHAIN_L)
                img.putpixel((fx + i, fy + j), Image.new("RGB", (1, 1), c).getpixel((0, 0)) + (255,))


def face_features(img, brow, beard=None):
    solid(img, HEAD, SKIN)
    # Dorfbewohner-Nase (eigenes 3D-Teil, liegt im freien Feld der Textur)
    solid(img, NOSE, SKIN_D)
    fill(img, NOSE, "front", "#b88462")
    fill(img, NOSE, "front", "#96684a", 0, 3, 2, 1)
    fill(img, HEAD, "front", brow, 1, 3, 2, 1)
    fill(img, HEAD, "front", brow, 5, 3, 2, 1)
    for x, c in ((1, "#f7f4ea"), (2, "#23303f"), (5, "#23303f"), (6, "#f7f4ea")):
        fill(img, HEAD, "front", c, x, 4, 1, 1)
    fill(img, HEAD, "front", SKIN_D, 3, 5, 2, 1)
    fill(img, HEAD, "front", "#8a5a3c", 3, 6, 2, 1)
    if beard:
        fill(img, HEAD, "front", beard, 1, 6, 6, 2)
        fill(img, HEAD, "front", beard, 2, 5, 1, 1)
        fill(img, HEAD, "front", beard, 5, 5, 1, 1)
        fill(img, HEAD, "front", "#5a3b30", 3, 6, 2, 1)
        for side in ("right", "left"):
            fill(img, HEAD, side, beard, 0 if side == "left" else 5, 6, 3, 2)


def legs(img, trousers, trousers_dark):
    for leg in (LEG_R, LEG_L):
        solid(img, leg, trousers)
        for face in ("right", "left"):
            fill(img, leg, face, trousers_dark, 0, 0, 1, 9)
        band(img, leg, 8, 4, BOOT)
        band(img, leg, 8, 1, LEATHER)
        band(img, leg, 11, 1, BOOT_D)
        fill(img, leg, "bottom", BOOT_D)


def hands(img, glove):
    for arm in (ARM_R, ARM_L):
        band(img, arm, 9, 3, glove)
        band(img, arm, 9, 1, LEATHER_D)
        fill(img, arm, "bottom", glove)


def knight():
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    face_features(img, "#4b3320", beard="#5b3f27")
    # Kettenhaube: Kopf rundum, Gesicht bleibt frei
    for face in ("top", "right", "left", "back"):
        fx, fy, fw, fh = HEAD[face]
        for j in range(fh):
            for i in range(fw):
                c = CHAIN if (i + j) % 2 == 0 else (CHAIN_D if j % 2 == 0 else CHAIN_L)
                ImageDraw.Draw(img).point((fx + i, fy + j), fill=c)
    for x, y, w, h in ((0, 0, 8, 2), (0, 2, 1, 6), (7, 2, 1, 6)):
        for j in range(y, y + h):
            for i in range(x, x + w):
                fill(img, HEAD, "front", CHAIN if (i + j) % 2 == 0 else CHAIN_D, i, j, 1, 1)
    # Kettenhemd über Rumpf und Arme, darunter Hose und Stiefel
    chain(img, BODY)
    chain(img, ARM_R)
    chain(img, ARM_L)
    band(img, BODY, 8, 1, LEATHER)
    fill(img, BODY, "front", "#c4c9d0", 3, 8, 2, 1)
    band(img, BODY, 11, 1, CHAIN_D)
    for face in ("front", "back"):
        fill(img, BODY, face, LEATHER_D, 2, 0, 4, 1)
    hands(img, LEATHER)
    legs(img, PANTS, PANTS_D)
    return img


def archer():
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    face_features(img, "#6b3a22")
    for face in ("top", "right", "left", "back"):
        fill(img, HEAD, face, GREEN_D)
    fill(img, HEAD, "front", GREEN_D, 0, 0, 8, 2)
    fill(img, HEAD, "front", "#26391d", 1, 2, 6, 1)
    fill(img, HEAD, "front", GREEN_D, 0, 2, 1, 6)
    fill(img, HEAD, "front", GREEN_D, 7, 2, 1, 6)
    # Tunika, Lederwams, Gürtel
    for part in (BODY, ARM_R, ARM_L):
        solid(img, part, GREEN)
    for face in ("front", "back"):
        fill(img, BODY, face, "#8a6236", 1, 2, 6, 6)
    for i in range(4):
        fill(img, BODY, "front", LEATHER_D, 2 + i, 3 + i, 1, 1)
    band(img, BODY, 8, 1, LEATHER_D)
    fill(img, BODY, "front", "#c4c9d0", 3, 8, 2, 1)
    band(img, BODY, 11, 1, GREEN_D)
    band(img, BODY, 0, 1, RED)
    fill(img, BODY, "front", RED, 5, 1, 2, 3)
    hands(img, LEATHER_D)
    for arm in (ARM_R, ARM_L):
        band(img, arm, 6, 3, LEATHER)
        band(img, arm, 7, 1, "#a77c47")
    legs(img, LEATHER, LEATHER_D)
    return img


def captain():
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    face_features(img, "#8d887c", beard="#d9d3c4")
    hair = "#a8a294"
    for face in ("top", "back"):
        fill(img, HEAD, face, hair)
    for face in ("right", "left"):
        fill(img, HEAD, face, hair, 0, 0, 8, 3)
    fill(img, HEAD, "right", hair, 0, 3, 3, 3)
    fill(img, HEAD, "left", hair, 5, 3, 3, 3)
    fill(img, HEAD, "front", hair, 0, 0, 8, 2)
    fill(img, HEAD, "front", "#a14a42", 6, 5, 1, 1)
    # Waffenrock in Dorfrot über Kettenärmeln
    solid(img, BODY, RED)
    chain(img, ARM_R)
    chain(img, ARM_L)
    for arm in (ARM_R, ARM_L):
        band(img, arm, 0, 3, RED)
        band(img, arm, 3, 1, GOLD)
        fill(img, arm, "top", RED)
    for face in ("front", "back"):
        fill(img, BODY, face, RED_D, 0, 0, 1, 12)
        fill(img, BODY, face, RED_D, 7, 0, 1, 12)
        fill(img, BODY, face, GOLD, 1, 0, 6, 1)
    # Torbogen-Zeichen wie auf den Bannern
    fill(img, BODY, "front", CREAM, 3, 2, 2, 1)
    fill(img, BODY, "front", CREAM, 2, 3, 1, 4)
    fill(img, BODY, "front", CREAM, 5, 3, 1, 4)
    band(img, BODY, 8, 1, LEATHER_D)
    fill(img, BODY, "front", GOLD, 3, 8, 2, 1)
    band(img, BODY, 11, 1, GOLD)
    hands(img, "#5a3f27")
    legs(img, PANTS_D, "#2a282e")
    return img


# ---------------------------------------------------------------- Dorfarten

# Farben je Dorfart. Ebene = Grundfarben von oben. "fur": Pelzkragen, "wrap": Stirntuch.
STYLES = {
    "plains": {},
    "taiga": {"RED": "#3f6b45", "RED_D": "#2c4c31", "GREEN": "#6b5636", "GREEN_D": "#4d3d26",
              "PANTS": "#3d3a2e", "PANTS_D": "#2c2a21", "fur": "#8a6a48"},
    "desert": {"RED": "#d9822b", "RED_D": "#a85f1c", "GREEN": "#d8c28e", "GREEN_D": "#b9a06a",
               "PANTS": "#9a855c", "PANTS_D": "#7a6846", "LEATHER": "#8a6236", "wrap": "#e6d5a6"},
    "savanna": {"RED": "#c9a227", "RED_D": "#96771a", "GREEN": "#a4522f", "GREEN_D": "#7d3c21",
                "PANTS": "#5a4636", "PANTS_D": "#433326", "wrap": "#a4522f"},
    "snowy": {"RED": "#3b6ea8", "RED_D": "#2a5080", "GREEN": "#6f8fa8", "GREEN_D": "#52708a",
              "PANTS": "#3a4250", "PANTS_D": "#2a303b", "fur": "#e9ecef"},
}


def styled(role, style):
    """Textur eines Wächters in den Farben einer Dorfart."""
    colours = STYLES[style]
    saved = {k: globals()[k] for k in colours if k.isupper()}
    globals().update({k: v for k, v in colours.items() if k.isupper()})
    try:
        img = {"knight": knight, "archer": archer, "captain": captain}[role]()
        if role == "knight":
            # Halstuch und Ärmelbänder in der Dorffarbe: sie bleiben unter der Rüstung sichtbar.
            band(img, BODY, 0, 1, RED)
            fill(img, BODY, "front", RED, 2, 1, 4, 1)
            for arm in (ARM_R, ARM_L):
                band(img, arm, 6, 2, RED)
                band(img, arm, 8, 1, RED_D)
        if role == "captain":
            # Armbinden in Dorffarbe mit Goldrand, damit man ihn auch in voller Rüstung erkennt.
            for arm in (ARM_R, ARM_L):
                band(img, arm, 6, 2, RED)
                band(img, arm, 8, 1, GOLD)
        if "wrap" in colours:
            for face in SIDES:
                fill(img, HEAD, face, colours["wrap"], 0, 0, 8, 3)
            fill(img, HEAD, "top", colours["wrap"])
        if "fur" in colours:
            band(img, BODY, 0, 2, colours["fur"])
            for arm in (ARM_R, ARM_L):
                band(img, arm, 8, 1, colours["fur"])
        return img
    finally:
        globals().update(saved)


# ---------------------------------------------------------------- Vorschau

def view(skin, side="front"):
    """Figur von vorne oder hinten, 16 x 32 Pixel."""
    canvas = Image.new("RGBA", (16, 32), (0, 0, 0, 0))
    r, l = (ARM_R, LEG_R), (ARM_L, LEG_L)
    if side == "back":
        r, l = l, r
    for part, pos in ((HEAD, (4, 0)), (BODY, (4, 8)), (r[0], (0, 8)), (l[0], (12, 8)),
                      (r[1], (4, 20)), (l[1], (8, 20))):
        x, y, w, h = part[side]
        canvas.alpha_composite(skin.crop((x, y, x + w, y + h)), pos)
    return canvas


def nose(skin, canvas):
    """Die Nase vorne auf eine Figur (16 x 32) legen."""
    x, y, w, h = NOSE["front"]
    canvas.alpha_composite(skin.crop((x, y, x + w, y + h)), (7, 5))


def iron_overlay(archer):
    """Eigene, vereinfachte Skizze einer Eisenrüstung (nicht die Textur des Spiels). Etwas größer als der Körper."""
    img = Image.new("RGBA", (18, 34), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    light, mid, dark = "#e6e9ec", "#c3c8cd", "#8f959c"

    def plate(x0, y0, x1, y1, colours=(light, mid, dark)):
        d.rectangle([x0, y0, x1, y1], fill=colours[1])
        d.line([x0, y0, x1, y0], fill=colours[0])
        d.line([x0, y1, x1, y1], fill=colours[2])

    lower = ("#b9855a", "#a06a42", "#7a4e2f") if archer else (light, mid, dark)
    if not archer:
        plate(4, 0, 13, 3)
        plate(4, 3, 5, 7)
        plate(12, 3, 13, 7)
        plate(5, 10, 12, 18)
        plate(0, 8, 4, 12)
        plate(13, 8, 17, 12)
        d.rectangle([7, 9, 10, 10], fill=(0, 0, 0, 0))
    plate(5, 19, 12, 21, lower)
    plate(5, 22, 8, 27, lower)
    plate(9, 22, 12, 27, lower)
    plate(4, 29, 8, 33, lower)
    plate(9, 29, 13, 33, lower)
    return img


def preview(skins, folder):
    """Alle Wächter mit ihrer Ausrüstung: Spalten = Dorfarten, Zeilen = Ritter, Bogenschütze, Hauptmann."""
    scale = 9
    names = {"plains": "Ebene", "taiga": "Taiga", "desert": "Wüste", "savanna": "Savanne", "snowy": "Schnee"}
    roles = ("knight", "archer", "captain")
    cell_w, cell_h = 18 * scale + 40, 34 * scale + 16
    sheet = Image.new("RGBA", (5 * cell_w + 40, 3 * cell_h + 70), "#dfe8ea")
    d = ImageDraw.Draw(sheet)
    for col, style in enumerate(STYLES):
        d.text((40 + col * cell_w, 20), names[style], fill="#23211d", font_size=30)
        for row, role in enumerate(roles):
            skin = skins[role, style]
            figure = view(skin)
            nose(skin, figure)
            f = Image.new("RGBA", (18, 34), (0, 0, 0, 0))
            f.alpha_composite(figure, (1, 1))
            f.alpha_composite(iron_overlay(role == "archer"))
            top = Image.new("RGBA", (16, 32), (0, 0, 0, 0))
            nose(skin, top)
            f.alpha_composite(top, (1, 1))
            sheet.alpha_composite(f.resize((18 * scale, 34 * scale), Image.NEAREST),
                                  (40 + col * cell_w, 70 + row * cell_h))
    path = os.path.join(folder, "waechter-dorfarten.png")
    sheet.convert("RGB").save(path)
    print(path)


def main():
    os.makedirs(OUT, exist_ok=True)
    skins = {(role, style): styled(role, style) for role in ("knight", "archer", "captain") for style in STYLES}
    for (role, style), img in skins.items():
        img.save(os.path.join(OUT, "guard_%s_%s.png" % (role, style)))
    print("Texturen geschrieben nach", os.path.normpath(OUT))
    if len(sys.argv) > 1:
        preview(skins, sys.argv[1])


if __name__ == "__main__":
    main()
