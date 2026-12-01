#!/usr/bin/env python3
"""Item Vending Machine: widen the model to a full block (x 0..16) and merge its 13 textures into ONE sheet.

  python3 -I tools/make_vendor_sheet.py <assets/cardbound_arcade dir (input)> <output dir>

Reads  models/block/item_vendor_lower|upper.json, models/item/item_vendor.json, textures/block/vmi/*.png
Writes the same three models (x widened by 16/12 about the block centre, every face re-pointed at #sheet),
       textures/block/vmi_sheet.png (64x64), docs/vendor_sheet_map.png, docs/vendor_sheet_template.png
Re-run it after changing TILES or the widening factor; it is the only thing that writes those files.
"""
import json, os, sys, collections
from PIL import Image, ImageDraw, ImageFont

WIDEN = 16.0 / 12.0                      # old body was x 2..14; 2..14 -> 0..16
SHEET = 64
STREAMLINE = True                        # flat, calm tiles; set False to keep the old busy art
# name: (x, y, w, h) in sheet pixels
TILES = {
 'body':(0,0,16,16),  'side':(16,0,16,16),  'trim':(32,0,16,16),  'steel':(48,0,16,16),
 'dark':(0,16,16,16), 'back':(16,16,16,16), 'glow':(32,16,16,16), 'slot':(48,16,16,16),
 'glass':(0,32,16,16),'shelf':(16,32,16,16),'keypad':(32,32,16,16),'screen':(48,32,16,16),
 'sign_items':(0,48,32,16),
}
ALIAS = {'sign': 'sign_items'}           # the models call the sign texture "sign"
NOTES = {
 'body':'Front plate around window and keypad, top and bottom faces',
 'side':'Cabinet side panels (east / west), small plate by the tray',
 'trim':'Frame strips, keypad / slot / tray rims',
 'steel':'Bag hooks, tray basin, metal edges',
 'dark':'Base plinth, tray floor',
 'back':'Pegboard back wall',
 'glow':'Light strips under rails, slot glow',
 'slot':'Coin slot, bill slot, tray slot',
 'glass':'Window glass (translucent)',
 'shelf':'Rails the bags hang from',
 'keypad':'Keypad buttons',
 'screen':'Price screen (text drawn on top)',
 'sign_items':'ITEMS sign (32x16, two tiles wide)',
}

def widen_uv(uv, f):
    u0, v0, u1, v1 = uv
    cu, hw = (u0 + u1) / 2.0, (u1 - u0) / 2.0
    lim = min(cu, 16.0 - cu)
    nh = abs(hw) * f
    if nh > lim: nh = max(abs(hw), lim)   # never narrower than before, never outside the tile
    nh = nh if hw >= 0 else -nh
    return [cu - nh, v0, cu + nh, v1]

def convert(model, tiles_used):
    for e in model['elements']:
        e['from'][0] = round(8 + (e['from'][0] - 8) * WIDEN, 4)
        e['to'][0]   = round(8 + (e['to'][0]   - 8) * WIDEN, 4)
        for side, f in e['faces'].items():
            name = f['texture'].lstrip('#'); name = ALIAS.get(name, name)
            tiles_used[name][side] += 1
            uv = f['uv']
            if side in ('north', 'south', 'up', 'down'):
                uv = widen_uv(uv, WIDEN)
            ox, oy, tw, th = TILES[name]
            f['uv'] = [round((ox + uv[0] * tw / 16.0) / (SHEET / 16.0), 4), round((oy + uv[1] * th / 16.0) / (SHEET / 16.0), 4),
                       round((ox + uv[2] * tw / 16.0) / (SHEET / 16.0), 4), round((oy + uv[3] * th / 16.0) / (SHEET / 16.0), 4)]
            f['texture'] = '#sheet'
    model['textures'] = {'particle': 'cardbound_arcade:block/vmi/body', 'sheet': 'cardbound_arcade:block/vmi_sheet'}
    return model


def hexc(h, a=255):
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)

def nearest(px, pal):
    return min(pal, key=lambda c: sum((px[i] - c[i]) ** 2 for i in range(3)))

def streamline(sheet):
    """Flatten the 13 tiles: one flat fill, a 1 px edge where an edge helps, no speckle, no dither, no icons."""
    def tile(n):
        x, y, w, h = TILES[n]; return x, y, w, h
    def fill(n, col, ring=None, hi=None, lo=None):
        x, y, w, h = tile(n)
        for j in range(h):
            for i in range(w):
                c = col
                if ring and (i in (0, w - 1) or j in (0, h - 1)): c = ring
                sheet.putpixel((x + i, y + j), c)
        if hi:                                  # 1 px light line on the top row and left column, inside the ring
            for i in range(1, w - 1): sheet.putpixel((x + i, y + 1), hi)
        if lo:                                  # 1 px shade on the bottom row, inside the ring
            for i in range(1, w - 1): sheet.putpixel((x + i, y + h - 2), lo)
    fill('body',   hexc('405266'), ring=hexc('2a3846'), hi=hexc('48607a'))
    fill('side',   hexc('405266'), ring=hexc('2a3846'))
    fill('trim',   hexc('2f9a9a'), ring=hexc('1b6068'), hi=hexc('5fd0c8'))
    fill('steel',  hexc('b3b7bc'), ring=hexc('6c7076'), hi=hexc('d9dcdf'))
    fill('dark',   hexc('17171c'), ring=hexc('0d0d11'))
    fill('slot',   hexc('17171c'), ring=hexc('26262b'))
    fill('shelf',  hexc('8d9197'), ring=hexc('6c7076'))
    fill('glow',   hexc('8be9ff'), ring=hexc('3aa7c0'))
    fill('screen', hexc('113927'), ring=hexc('0a2418'))           # no scanlines, no copper icon
    # pegboard: flat wall, one dark hole every 4 px (period divides 16, so the tile repeats cleanly)
    x, y, w, h = tile('back')
    for j in range(h):
        for i in range(w):
            sheet.putpixel((x + i, y + j), hexc('0e141a') if (i % 4 == 2 and j % 4 == 2) else hexc('25313d'))
    # glass: fully clear (the old tile only had 4 sparkle pixels, which read as white blotches on the window)
    x, y, w, h = tile('glass')
    for j in range(h):
        for i in range(w): sheet.putpixel((x + i, y + j), (0, 0, 0, 0))
    # keypad: flat pad, flat buttons (keep the copper button), no highlights
    x, y, w, h = tile('keypad')
    src = sheet.crop((x, y, x + w, y + h)).copy()
    for j in range(h):
        for i in range(w):
            r, g, b, a = src.getpixel((i, j))
            if r > 120 and r - b > 40:   c = hexc('c26a46')        # copper button
            elif r > 90:                 c = hexc('8e9298')        # steel button
            elif i in (0, w - 1) or j in (0, h - 1): c = hexc('17171c')
            else:                        c = hexc('242429')
            sheet.putpixel((x + i, y + j), c)
    # sign: snap to its five flat colours (kills the gradient / antialiasing noise)
    x, y, w, h = tile('sign_items')
    pal = [hexc(c) for c in ('1b6068', '15181e', 'c9f6ff', '329a99', '62d2ca')]
    for j in range(h):
        for i in range(w):
            px = sheet.getpixel((x + i, y + j))
            if px[3]: sheet.putpixel((x + i, y + j), nearest(px, pal))

def main(src, out):
    used = collections.defaultdict(collections.Counter)
    for rel in ('models/block/item_vendor_lower.json', 'models/block/item_vendor_upper.json', 'models/item/item_vendor.json'):
        m = json.load(open(os.path.join(src, rel)))
        m = convert(m, used)
        p = os.path.join(out, 'src/main/resources/assets/cardbound_arcade', rel); os.makedirs(os.path.dirname(p), exist_ok=True)
        json.dump(m, open(p, 'w'), indent=2)
    sheet = Image.new('RGBA', (SHEET, SHEET), (0, 0, 0, 0))
    for n, (x, y, w, h) in TILES.items():
        im = Image.open(os.path.join(src, f'textures/block/vmi/{n}.png')).convert('RGBA')
        assert im.size == (w, h), (n, im.size)
        sheet.paste(im, (x, y))
    if STREAMLINE: streamline(sheet)
    tp = os.path.join(out, 'src/main/resources/assets/cardbound_arcade/textures/block/vmi_sheet.png'); os.makedirs(os.path.dirname(tp), exist_ok=True)
    sheet.save(tp)
    os.makedirs(os.path.join(out, 'docs'), exist_ok=True)
    draw_map(sheet, used, os.path.join(out, 'docs/vendor_sheet_map.png'), labelled=True)
    draw_template(os.path.join(out, 'docs/vendor_sheet_template.png'))
    return used

def font(sz):
    for p in ('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', '/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf'):
        if os.path.exists(p): return ImageFont.truetype(p, sz)
    return ImageFont.load_default()

def draw_map(sheet, used, path, labelled):
    S = 10; PAD = 20; side = 560
    W = SHEET * S + PAD * 2 + side; H = SHEET * S + PAD * 2 + 40
    img = Image.new('RGBA', (W, H), (40, 44, 54, 255)); d = ImageDraw.Draw(img)
    bg = Image.new('RGBA', (SHEET * S, SHEET * S)); bd = ImageDraw.Draw(bg)
    for y in range(0, SHEET * S, 20):
        for x in range(0, SHEET * S, 20): bd.rectangle([x, y, x + 19, y + 19], fill=(120, 120, 120, 255) if (x // 20 + y // 20) % 2 else (150, 150, 150, 255))
    bg.alpha_composite(sheet.resize((SHEET * S, SHEET * S), Image.NEAREST)); img.alpha_composite(bg, (PAD, PAD + 30))
    d.text((PAD, 8), f'Item vending machine texture sheet  {SHEET}x{SHEET}  (vmi_sheet.png)', fill='white', font=font(16))
    cols = [(255, 90, 90), (255, 170, 60), (240, 230, 70), (110, 220, 90), (60, 210, 200), (80, 150, 255), (170, 110, 255), (255, 110, 200)]
    f12 = font(12); f14 = font(14)
    y = PAD + 30
    for i, (n, (x, yy, w, h)) in enumerate(TILES.items()):
        c = cols[i % len(cols)]
        X0, Y0 = PAD + x * S, PAD + 30 + yy * S
        d.rectangle([X0, Y0, X0 + w * S - 1, Y0 + h * S - 1], outline=c + (255,), width=3)
        tag = f'{i + 1}'
        d.rectangle([X0, Y0, X0 + 24, Y0 + 22], fill=c + (255,)); d.text((X0 + 6, Y0 + 3), tag, fill='black', font=f14)
        d.text((X0 + 30, Y0 + 5), n, fill='white', font=f12, stroke_width=2, stroke_fill='black')
    sx = PAD * 2 + SHEET * S; yy = PAD + 30
    d.text((sx, yy), 'Tile   position (x,y)  size   used on', fill='white', font=f14); yy += 26
    for i, (n, (x, y0, w, h)) in enumerate(TILES.items()):
        c = cols[i % len(cols)]
        d.rectangle([sx, yy, sx + 22, yy + 18], fill=c + (255,)); d.text((sx + 6, yy + 2), str(i + 1), fill='black', font=f12)
        d.text((sx + 30, yy), f'{n}   ({x},{y0})  {w}x{h}', fill='white', font=f12)
        d.text((sx + 30, yy + 15), NOTES[n], fill=(190, 200, 215), font=f12)
        yy += 40
    d.text((sx, yy + 6), 'Every tile is painted flat (front, sides, top use the same tile).', fill=(190, 200, 215), font=f12)
    d.text((sx, yy + 24), 'Keep tiles in place; the model UVs point at these pixels.', fill=(190, 200, 215), font=f12)
    img.convert('RGB').save(path)

def draw_template(path):
    S = 10
    img = Image.new('RGBA', (SHEET * S, SHEET * S), (0, 0, 0, 0)); d = ImageDraw.Draw(img)
    for n, (x, y, w, h) in TILES.items():
        for yy in range(h):
            for xx in range(w):
                c = (210, 210, 215, 255) if (xx + yy) % 2 == 0 else (190, 190, 198, 255)
                d.rectangle([(x + xx) * S, (y + yy) * S, (x + xx + 1) * S - 1, (y + yy + 1) * S - 1], fill=c)
        d.rectangle([x * S, y * S, (x + w) * S - 1, (y + h) * S - 1], outline=(230, 60, 60, 255), width=2)
        d.text((x * S + 6, y * S + 4), n, fill=(60, 60, 70, 255), font=font(13))
    img.save(path)

if __name__ == '__main__':
    u = main(sys.argv[1], sys.argv[2])
    for n, c in u.items(): print(f'{n:11s}', dict(c))
