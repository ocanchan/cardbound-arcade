"""Draws textures/misc/box.png (64 x 64): the retail hanging box the Item Vending Machine puts every item in.
The body is light grey so the renderer can tint it (one colour per item); the hang tab is dark grey and has a euro-slot hole.
Regions (px):  body 0,16..32,59 | tab 36,0..54,8 | plain side/top fill 40,20..56,36
Run: python3 tools/make_box_texture.py   (needs Pillow)"""
import math, random
from PIL import Image, ImageDraw

OUT = "src/main/resources/assets/cardbound_arcade/textures/misc/box.png"
im = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
d = ImageDraw.Draw(im)
random.seed(7)

# --- body (32 x 43) -----------------------------------------------------------------------
BX, BY, BW, BH = 0, 16, 32, 43
BASE, LINE, EDGE = (226, 226, 226, 255), (255, 255, 255, 255), (186, 186, 186, 255)
d.rectangle([BX, BY, BX + BW - 1, BY + BH - 1], fill=BASE)
# topographic squiggles, bottom-right (white contour lines, like the mockup)
for k, r0 in enumerate((3, 5, 7, 9, 11)):
    pts = []
    for a in range(0, 360, 12):
        t = math.radians(a)
        r = r0 + 1.2 * math.sin(3 * t + k) + 0.8 * math.sin(5 * t + 2 * k)
        pts.append((BX + 25 + r * math.cos(t) * 0.9, BY + 33 + r * math.sin(t)))
    d.line(pts + [pts[0]], fill=LINE, width=1)
# logo dot + wordmark bars, top-left
d.ellipse([BX + 3, BY + 3, BX + 5, BY + 5], fill=LINE)
d.rectangle([BX + 7, BY + 4, BX + 14, BY + 4], fill=LINE)
# sprite panel (20 x 20) in the middle: the item's sprite is pasted over it by the renderer
PX0, PY0 = BX + 6, BY + 8
d.rectangle([PX0 - 1, PY0 - 1, PX0 + 20, PY0 + 20], fill=EDGE)
d.rectangle([PX0, PY0, PX0 + 19, PY0 + 19], fill=LINE)
# title lines under the panel
for i, w in enumerate((18, 14, 10)):
    d.rectangle([BX + 6, BY + 31 + i * 2, BX + 6 + w, BY + 31 + i * 2], fill=LINE)
# round badge, bottom-left
d.ellipse([BX + 3, BY + 36, BX + 8, BY + 41], outline=LINE)
d.point((BX + 5, BY + 38), fill=LINE)
# border: darker 1 px edge, light top highlight
d.rectangle([BX, BY, BX + BW - 1, BY + BH - 1], outline=EDGE)
d.line([BX + 1, BY + 1, BX + BW - 2, BY + 1], fill=LINE)

# --- hang tab (18 x 8), dark grey, with a euro-slot hole ------------------------------------
TX, TY, TW, TH = 36, 0, 18, 8
d.rectangle([TX, TY, TX + TW - 1, TY + TH - 1], fill=(64, 66, 70, 255), outline=(48, 50, 54, 255))
d.rounded_rectangle([TX + 5, TY + 2, TX + 12, TY + 5], radius=1, fill=(0, 0, 0, 0))
d.rectangle([TX + 8, TY + 1, TX + 9, TY + 2], fill=(0, 0, 0, 0))

# --- plain fill for sides / top / back (slightly darker than the body so the box reads as 3D) ----
d.rectangle([40, 20, 55, 35], fill=(200, 200, 200, 255))

im.save(OUT)
print("wrote", OUT)
