#!/usr/bin/env python3
"""Card, Booster and Item vending machines from ONE full-block-wide chassis (x 0..16).

  python3 -I tools/make_vendor_family.py <dir with the widened item-machine files (output of make_vendor_sheet.py)> <out dir>

Per machine it writes: block models (lower/upper), item model, blockstate, one 64x64 texture sheet (same 13 tiles) and a labelled map.
Machines differ by palette, sign word and hooks: item = blue steel + teal, ITEMS, thin hooks
card = copper + dark brown, CARDS, wide card clips; booster = green, PACKS, thin hooks.
"""
import json, os, sys, copy, importlib.util
from PIL import Image
here = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location('mvs', os.path.join(here, 'make_vendor_sheet.py')); mvs = importlib.util.module_from_spec(spec); spec.loader.exec_module(mvs)

H = lambda h: tuple(int(h[i:i+2], 16) for i in (0, 2, 4))
THEMES = {
 'card': dict(name='Card Vending Machine', word='CARDS', sheet='vmc_sheet', map={
   '405266':'5a4636','2a3846':'3a2c20','48607a':'6f573f','2f9a9a':'c07a3e','1b6068':'7a4a22','5fd0c8':'e8a45e',
   '8be9ff':'ffd98a','3aa7c0':'d9a040','25313d':'2e241c','0e141a':'150f0a','329a99':'c07a3e','62d2ca':'e8a45e',
   'c9f6ff':'ffe9b8','15181e':'1c1410'}),
 'booster': dict(name='Booster Pack Vending Machine', word='PACKS', sheet='vmb_sheet', map={
   '405266':'3f5a44','2a3846':'27382b','48607a':'4d6d53','2f9a9a':'3aa05a','1b6068':'1f6a38','5fd0c8':'7be08f',
   '8be9ff':'b4ffc4','3aa7c0':'3ad06a','25313d':'22352a','0e141a':'0e1a12','329a99':'3aa05a','62d2ca':'7be08f',
   'c9f6ff':'d8ffe0','15181e':'0f1a12'}),
 'item': dict(name='Item Vending Machine', word='ITEMS', sheet='vmi_sheet', map={}),
}
GLYPH = {  # 4 wide x 6 tall, same size and 5 px pitch as the ITEMS lettering
 'C':['.WWW','W...','W...','W...','W...','.WWW'], 'A':['.WW.','W..W','W..W','WWWW','W..W','W..W'],
 'R':['WWW.','W..W','WWW.','W.W.','W..W','W..W'], 'D':['WWW.','W..W','W..W','W..W','W..W','WWW.'],
 'S':['.WWW','W...','.WW.','...W','...W','WWW.'], 'P':['WWW.','W..W','WWW.','W...','W...','W...'],
 'K':['W..W','W.W.','WW..','WW..','W.W.','W..W'], 'I':['WWWW','.WW.','.WW.','.WW.','.WW.','WWWW'],
 'T':['WWWW','.WW.','.WW.','.WW.','.WW.','.WW.'], 'E':['WWWW','W...','WWW.','W...','W...','WWWW'],
 'M':['W..W','WWWW','WWWW','W..W','W..W','W..W'],
}
def recolour(sheet, cmap):
    m = {H(a): H(b) for a, b in cmap.items()}
    px = sheet.load()
    for y in range(sheet.height):
        for x in range(sheet.width):
            r, g, b, a = px[x, y]
            if a and (r, g, b) in m: px[x, y] = m[(r, g, b)] + (a,)
def sign_word(sheet, word, panel, ink):
    x0, y0 = 0, 48
    for j in range(3, 9):
        for i in range(2, 27): sheet.putpixel((x0 + i, y0 + j), panel + (255,))
    for k, ch in enumerate(word):
        for j, row in enumerate(GLYPH[ch]):
            for i, c in enumerate(row):
                if c == 'W': sheet.putpixel((x0 + 3 + 5 * k + i, y0 + 3 + j), ink + (255,))
def edit_hooks_card(model):
    n = 0
    for e in model['elements']:
        if abs(e['from'][2] - 1.83) < 0.01 and abs(e['to'][2] - 2.17) < 0.01 and (e['to'][0] - e['from'][0]) < 0.5:
            c = (e['from'][0] + e['to'][0]) / 2; e['from'][0] = round(c - 0.9, 3); e['to'][0] = round(c + 0.9, 3); n += 1
    return n
def main(src, out):
    A = 'src/main/resources/assets/cardbound_arcade/'
    base = {k: json.load(open(os.path.join(src, A, f'models/{k}.json'))) for k in ('block/item_vendor_lower', 'block/item_vendor_upper', 'item/item_vendor')}
    item_sheet = Image.open(os.path.join(src, A, 'textures/block/vmi_sheet.png')).convert('RGBA')
    for kind, th in THEMES.items():
        sheet = item_sheet.copy()
        recolour(sheet, th['map'])
        if kind != 'item': sign_word(sheet, th['word'], H(th['map'].get('15181e', '15181e')), H(th['map'].get('c9f6ff', 'c9f6ff')))
        p = os.path.join(out, A, f"textures/block/{th['sheet']}.png"); os.makedirs(os.path.dirname(p), exist_ok=True); sheet.save(p)
        for k, m in base.items():
            m = copy.deepcopy(m); m['textures'] = {'particle': f"cardbound_arcade:block/{th['sheet']}", 'sheet': f"cardbound_arcade:block/{th['sheet']}"}
            if kind == 'card': edit_hooks_card(m)
            rel = k.replace('item_vendor', f'{kind}_vendor'); q = os.path.join(out, A, f'models/{rel}.json'); os.makedirs(os.path.dirname(q), exist_ok=True)
            json.dump(m, open(q, 'w'), indent=2)
        bs = {'variants': {}}
        for f, y in (('north', None), ('east', 90), ('south', 180), ('west', 270)):
            for half in ('lower', 'upper'):
                for act in ('true', 'false'):
                    v = {'model': f'cardbound_arcade:block/{kind}_vendor_{half}'}
                    if y: v['y'] = y
                    bs['variants'][f'facing={f},half={half},active={act}'] = v
        q = os.path.join(out, A, f'blockstates/{kind}_vendor.json'); os.makedirs(os.path.dirname(q), exist_ok=True); json.dump(bs, open(q, 'w'), indent=2)
        os.makedirs(os.path.join(out, 'docs'), exist_ok=True)
        mvs.draw_map(sheet, {}, os.path.join(out, f'docs/vendor_sheet_map_{kind}.png'), True)
        print(kind, 'ok')
if __name__ == '__main__': main(sys.argv[1], sys.argv[2])
