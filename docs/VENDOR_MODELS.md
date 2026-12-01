# The three vending machines (full-block remodel)

All three machines share one chassis, a full block wide (x 0..16, was 2..14 with gaps), 2 blocks tall, same keypad, price screen,
coin slit and tray. Each has its own 64x64 texture sheet (same 13 tiles, see `vendor_sheet_map_<kind>.png`) and its own models.

| Machine | Models / blockstate | Sheet | Look | Sign | Holds items with |
|---|---|---|---|---|---|
| Card | `card_vendor_lower/upper`, `item/card_vendor`, `blockstates/card_vendor.json` | `vmc_sheet.png` | copper + dark brown, amber lights | CARDS | wide flat clips |
| Booster | `booster_vendor_*` | `vmb_sheet.png` | green, mint lights | PACKS | thin hooks |
| Item | `item_vendor_*` | `vmi_sheet.png` | blue steel + teal, cyan lights | ITEMS | thin hooks, clear bags |

- `tools/make_vendor_sheet.py` widens the item machine and builds `vmi_sheet.png` (streamlined, copper removed from the price screen).
- `tools/make_vendor_family.py <dir with that output> <out>` makes the card and booster machines from it (palette swap, sign word,
  card clips) and writes every blockstate and map. Edit `THEMES` at the top to recolour a machine; run both tools again.
- **Renderer:** all three machines use the full-block mapping now (`VendorShelfRenderer.WIDE_X_SCALE`, `ITEM_FIT`, `WIDE_ITEM_FIT`,
  tray scales), and `VendorRenderer` widens the price text by `WIDEN` for every machine. `ModelFit.x` is no longer used there.
- The original card and booster machine models were NOT available when this was made; these replace them. Delete the old
  `card_vendor*` / `booster_vendor*` models, blockstates and `vmc`/`vmb` textures if they have other names. Slot positions come from
  `VendorShelf` (not seen): the shelf hooks and clips were placed from the item machine's hooks.
- **Tested:** all models parse and render in a flat preview, every UV is inside its sheet, x is exactly 0..16. **Not tested:**
  Forge / Minecraft. Check: card position against the clips (cards are drawn 0.35 px up into the clip), price text size and position,
  tray item sizes, and the bag/glass depth.

## Pack odds (booster machine)
Every pack costs `pack_cost_tokens` and every normal pack is equally likely. The Mystery pack is the rare exception: a stocked slot
becomes a mystery pack only with `mystery_pack_chance` (default 0.04 = 4 %), however many other packs exist. `PackRoll.pick(...)`
does the roll (plain Java, tested: 1,000,000 rolls gave 32 / 32 / 32 / 4 % for Overworld / Nether / End / Mystery; with 40 other
packs the mystery pack stayed at 4 %). Hook it into `CardboundPool.randomPack` (not available when this was written):
```java
List<BoosterPackItem> packs = /* the pool's packs after the set lock filter */;
BoosterPackItem p = PackRoll.pick(packs,
        it -> "mystery_booster".equals(ForgeRegistries.ITEMS.getKey(it).getPath()),
        VendorConfig.MYSTERY_PACK_CHANCE.get(), rnd::nextDouble, rnd::nextInt);
```
A machine locked to the mystery pack always gives it. Not compiled against Forge; the helper itself was compiled and run alone.
