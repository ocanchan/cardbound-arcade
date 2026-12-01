# Item Vending Machine (cardbound_arcade)

Third vending machine next to the card and booster machines. It sells plain items, and every item hangs in a clear
**ziplock bag** (red zip strip, hang hole) on a hook. Same behaviour as the other two: 9 real items behind the glass,
buying takes one of THEM at random, the bag tips off its hook and drops, lands in the tray (still in its bag, the player
receives the plain item), and a fresh bag from the pool hangs up in the empty slot.

## Look
Blue-steel body with teal trim and an ITEMS sign (card = copper, booster = green). Pegboard back wall, a rail per row with
a hook per bag, light strip under each rail. Same keypad, price screen, slit and tray layout as the other machines, same
X_SCALE 0.8 fit, 2 blocks tall.

## How the bag is drawn (no new rendering code path)
- `ziplock_bag` is a render-only item: one thin translucent quad (`models/item/ziplock_bag.json`, `render_type: translucent`),
  16x16 texture where the bag is 10 x 16 px. Not in the creative tab.
- `VendorShelfRenderer.item(..., bagged=true)` draws the real item smaller (55 % of the bag, 2/16 of the sprite below the
  centre so it sits under the zip strip), then the bag item 0.012 blocks in front of it. The same pose is used for the shelf,
  the falling item and the tray, so the bag follows the item everywhere.

## Config (`cardbound_arcade-vendors.toml`)
- `item_cost_tokens` = 3 (tokens per item, 1 token = $1)
- `item_pool` = ["cardbound:deck_box", "cardbound:binder", "cardbound:blank_binder", "cardbound:slab_case"]
  Any item id; list one twice for twice the odds; ids of mods that are not installed are skipped.
  Prices are flat per machine, like cards and packs.

## What changed (see java.diff)
`Arcade` (block, item, bag item, block entity type, creative tab), `VendorBlock` (Kind CARD/BOOSTER/ITEM, `cost()`, no set lock
for items), `VendorBlockEntity` (`kind()`, `isItem()`, item pool), `VendorConfig`, `VendorRenderer`, `VendorShelfRenderer`
(bagged drawing, tray scale), new `ItemPool`. Resources: blockstate, lower/upper/item models, textures (`vmi/`, `ziplock_bag`),
recipe (the other vendors' pattern with light blue dye), loot table, pickaxe tag, lang.

## Tuning
`VendorShelfRenderer`: `BAG_SCALE` (0.54), `IN_BAG` (0.55), `TRAY_BAG_SCALE` (0.5), `BAG_FRONT`, `BAG_ITEM_DY`.
Texture: `textures/item/ziplock_bag.png` (make it more or less see-through by changing the alpha of the body pixels).

## Checked / not checked
Checked: every changed Java file parses with the JDK compiler and every name from this mod resolves (no signature or type
mismatches between your classes); model JSON, texture references and all UVs are valid. Renders are from my own renderer.
NOT checked: compilation against Minecraft / Forge (no toolchain here) and in-game behaviour. Things to eyeball in game:
bag translucency ordering against the glass, the bag's depth offset (`BAG_FRONT`), and how binders (3D models) look at
the small shelf scale.

## Width and texture sheet (update)
- **Full-block width.** The item machine model now spans x 0..16 (it was 2..14). Every x coordinate was widened by 16/12 about the
  block centre; heights and depths are unchanged. The card and booster machines are not touched and keep their slimmer models.
- **Renderer.** `VendorShelfRenderer.WIDEN` (16/12), `WIDE_X_SCALE` (`ModelFit.X_SCALE x WIDEN`, about 1.07) and `WIDE_ITEM_FIT` (0.80)
  are used when `bagged` (the item machine); `VendorRenderer` moves and widens the price text by `WIDEN`. Item size is limited by the
  4.7 px row spacing, not by the width, so bags grew only 8 %.
- **One texture sheet.** The 13 textures in `textures/block/vmi/` are merged into `textures/block/vmi_sheet.png` (64x64). Map:
  `docs/vendor_sheet_map.png` (labelled tiles, positions, where each is used); paintable template: `docs/vendor_sheet_template.png`.
  Do not move tiles: the model UVs point at them. `vmi/body.png` stays only as the block's break-particle texture; the other
  `vmi/*.png` files are no longer referenced and can be deleted.
- **Tool.** `tools/make_vendor_sheet.py <old assets dir> <out dir>` rebuilds the three models, the sheet, the map and the template
  from the old per-tile files (change `TILES` or `WIDEN` at the top, run again).
- **Tested:** the models parse, every face uses `#sheet`, every UV is inside the sheet, x range is exactly 0..16, and a flat front
  render from the new models and sheet matches the old look. **Not tested:** Minecraft/Forge, in game. Check: the price text size
  and position (`DisplayText` was not available, so I assumed it applies the squeeze to the x offset and width), mip-map colour
  bleed between neighbouring tiles at a distance, and the bag/glass depth.
- **Streamlined textures.** `STREAMLINE = True` in the tool flattens every tile: one fill and a 1 px edge instead of speckle and
  dither; no inset square on the body, no slats on the side panels, a sparse pegboard (one hole every 4 px), no dashes on the light
  strips, flat keypad buttons, a scanline-free price screen **with the copper icon removed**, a fully clear window, and the sign
  snapped to its five colours. Set it to `False` to rebuild the old busy look from the original `vmi/*.png`.
