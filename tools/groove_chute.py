#!/usr/bin/env python3
"""All three vending machines: cut the output chute 3 px INTO the machine so the bought item sits inside it.

  python3 tools/groove_chute.py            (edits models/block/{booster,card,item}_vendor_lower.json in place; safe to run twice)

Before: the chute was only 1.4 px deep (z -0.9 .. 0.5) in front of a solid body block, so a pack drawn at a readable size poked through
the tray walls. Now the body is hollowed behind the flap (x 5.44..13.333, y 3..7, z 1..4), the black flap moves to the back of the
pocket and the grey bezel becomes a frame around the opening. Where the items lie: TRAY_Z in VendorShelfRenderer.
"""
import json, os, copy
D = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/assets/cardbound_arcade/models/block')
PX0, PX1, PY0, PY1, PZ0, PZ1 = 5.44, 13.3333, 3.0, 7.0, 1.0, 4.0     # the pocket
DARK = [0.275, 6.275, 3.075, 7.275]            # black tile (the old flap's texture)
FLOOR = [9.5, 3.5, 11.0, 3.75]                 # plain light tray-floor texels (no dark edge row), used for the tray floor AND the groove floor
WALL = [8.05, 3.8, 8.2, 3.95]                  # one dark-green texel for the groove walls / ceiling
SH = '#sheet'

def near(a, b): return all(abs(x - y) < 0.002 for x, y in zip(a, b))

def sub(face, uv, ofrm, oto, nfrm, nto):
    """uv of a sub-box's face, proportional to the original box's face uv (vanilla uv orientation)."""
    u0, v0, u1, v1 = uv
    def seg(i, a, b, at_hi):
        """(first, second) uv value of the sub-box along axis i; `a` sits at the box's high end if at_hi else at its low end."""
        d = oto[i] - ofrm[i]
        val = (lambda x: a + (oto[i] - x) / d * (b - a)) if at_hi else (lambda x: a + (x - ofrm[i]) / d * (b - a))
        lo, hi = val(nfrm[i]), val(nto[i])
        return (hi, lo) if at_hi else (lo, hi)
    if face == 'north':   us = seg(0, u0, u1, True);  vs = seg(1, v0, v1, True)      # u0 at x=to, v0 at y=to
    elif face == 'south': us = seg(0, u0, u1, False); vs = seg(1, v0, v1, True)
    elif face == 'east':  us = seg(2, u0, u1, True);  vs = seg(1, v0, v1, True)
    elif face == 'west':  us = seg(2, u0, u1, False); vs = seg(1, v0, v1, True)
    elif face == 'up':    us = seg(0, u0, u1, False); vs = seg(2, v0, v1, False)
    else:                 us = seg(0, u0, u1, False); vs = seg(2, v0, v1, True)
    return [round(us[0], 4), round(vs[0], 4), round(us[1], 4), round(vs[1], 4)]

def piece(orig, nfrm, nto, keep, override=None):
    """A sub-box of `orig`: only the faces in `keep` (proportional uv), plus `override` {face: uv} (any uv)."""
    f = {}
    for k in keep: f[k] = {'texture': SH, 'uv': sub(k, orig['faces'][k]['uv'], orig['from'], orig['to'], nfrm, nto)}
    for k, uv in (override or {}).items(): f[k] = {'texture': SH, 'uv': uv}
    return {'name': 'chute_groove', 'from': [round(v, 4) for v in nfrm], 'to': [round(v, 4) for v in nto], 'faces': f}

def main():
    for k in ('booster', 'card', 'item'): do(os.path.join(D, f'{k}_vendor_lower.json'))

def do(P):
    m = json.load(open(P)); els = m['elements']
    if any(e.get('name') == 'chute_groove' for e in els): print(os.path.basename(P), 'already grooved'); return
    body = next(e for e in els if near(e['from'], [0.5333, 1.5, 1]) and near(e['to'], [15.4667, 10.8, 4]))
    bezel = next(e for e in els if near(e['from'], [4.3733, 2.4, 0.6]) and near(e['to'], [14.4, 7.4, 1]))
    flap = next(e for e in els if near(e['from'], [4.9067, 2.9, 0.5]) and near(e['to'], [13.8667, 6.9, 0.6]))
    walls = [e for e in els if (near(e['from'], [13.3333, 3.0, -1.4]) or near(e['from'], [4.9067, 3.0, -1.4])) and near(e['to'][1:2], [3.9])]
    bf, bt = body['from'], body['to']
    new = [
        # body around the pocket (bottom / top / left / right); the pocket floor shows the tray floor texture, its walls the black tile
        piece(body, bf, [bt[0], PY0, bt[2]], ['north', 'south', 'east', 'west', 'down'], {'up': FLOOR}),
        piece(body, [bf[0], PY1, bf[2]], bt, ['north', 'south', 'east', 'west', 'up'], {'down': WALL}),
        piece(body, [bf[0], PY0, bf[2]], [PX0, PY1, bt[2]], ['north', 'south', 'west'], {'east': WALL}),
        piece(body, [PX1, PY0, bf[2]], [bt[0], PY1, bt[2]], ['north', 'south', 'east'], {'west': WALL}),
        # grey bezel becomes a frame around the opening
        piece(bezel, bezel['from'], [bezel['to'][0], PY0, bezel['to'][2]], list(bezel['faces']), {'up': FLOOR}),
        piece(bezel, [bezel['from'][0], PY1, bezel['from'][2]], bezel['to'], list(bezel['faces']), {'down': WALL}),
        piece(bezel, [bezel['from'][0], PY0, bezel['from'][2]], [PX0, PY1, bezel['to'][2]], list(bezel['faces']), {'east': WALL}),
        piece(bezel, [PX1, PY0, bezel['from'][2]], [bezel['to'][0], PY1, bezel['to'][2]], list(bezel['faces']), {'west': WALL}),
        # black back wall of the pocket (the old flap, moved 3.4 px back)
        {'name': 'chute_groove', 'from': [PX0, PY0, PZ1 - 0.1], 'to': [PX1, PY1, PZ1],
         'faces': {'north': {'texture': SH, 'uv': DARK}}},
    ]
    for e in walls: e['to'][2] = 0.6                         # tray side walls run up to the frame
    tray = next(e for e in els if near(e['from'], [4.9067, 2.4, -1.4]) and near(e['to'], [13.8667, 3.0, 0.6]))
    tray['faces']['up']['uv'] = FLOOR                        # one plain floor from the front lip to the back of the groove
    drop = {id(body), id(bezel), id(flap)}
    i = els.index(body)
    out = [e for e in els if id(e) not in drop]
    out[i:i] = new
    m['elements'] = out
    json.dump(m, open(P, 'w'), indent=2)
    print(os.path.basename(P), 'grooved:', len(els), '->', len(out), 'elements')

if __name__ == '__main__': main()
