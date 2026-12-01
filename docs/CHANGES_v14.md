# v14: Item Vending Machine, two-step card selling, bigger tray items

## Item Vending Machine (`cardbound_arcade:item_vendor`)
- 2 blocks tall, blue, sign says ITEMS. Same block entity / renderer code as the card and booster machines (`VendorBlock.Kind.ITEM`).
- Stock: 3 x 3 items, each drawn inside a translucent zip-lock bag (`textures/misc/ziplock.png`, drawn as a quad by `VendorShelfRenderer.bag`).
- **Click the item you want** (the slot is found from where you click: `VendorShelf.slotAt`). It costs its price in Arcade Tokens, the bag + item tips off the
  shelf and falls, the slot is refilled with a new item, and the BARE item (no bag) appears in the output tray. Right-click again to collect it.
- The price screen shows the price of the item under your crosshair ("--" when you look at nothing). Prices are saved/synced with each slot.
- What it sells: `item_pool` in `config/cardbound_arcade-vendors.toml`, one line per item: `"namespace:item,count,price"` (count = items per purchase,
  price = tokens). Unknown items are skipped. Default list includes `cardbound:deck_box,1,4`.
- Recipe: same as the card machine but with blue dye instead of yellow dye. Textures: `textures/block/vmi/` (a recolour of `vm/`).

## Card Selling Station
- Right-click with a card / card slab (any stack size): it moves onto the pad on top of the station and the display shows what it is worth. It stays there.
- Right-click again (any hand): sells it (coins paid out, the card slides into the slot like before).
- Sneak + right-click while a card lies on top: takes it back. Sneak + right-click with nothing on top: sells every card in your inventory (as before).
- Breaking the station gives back a card that lies on top. Card on the pad: `PAD_*` / `STAGED_SCALE` in `CardSellerRenderer`.

## Output tray
- Tray is 2 px deeper in all three vending machine models (z -1.4 -> -3.4) and the tray items are bigger:
  `TRAY_CARD_SCALE` / `TRAY_PACK_SCALE` 0.15 -> 0.27 (card ~2.0 x 3.0 px), `TRAY_ITEM_SCALE` 0.41, `TRAY_BLOCK_SCALE` 0.37 (block items stand up).

Not compiled / run in my sandbox. If something looks off, the numbers to tune are the scales above and `BAG_W / BAG_H / ITEM_Z_SHIFT` in `VendorShelfRenderer`.

## v14b (screenshot fixes)
- **Booster packs showed their back.** `VendorShelfRenderer.PACK_FLIP = 180` spins packs around their own vertical axis (shelf, falling pack and tray). Set it to 0 to undo; if the tray pack ends up face-down, only the tray call needs the flip removed.
- **Item Vending Machine:** items drawn 22 % smaller (`ITEM_SCALE` x 0.78) and moved closer to the bag (`ITEM_Z_SHIFT` / `BAG_FRONT_PX` 0.9 -> 0.6; the bag stays where it was), so the item sits inside the bag instead of far behind it.
- Not compiled here.

## v14c: items hidden by their bags
Cause: flat items are drawn in a translucent layer, and the bag (entityTranslucent) wrote depth, so a bag drawn first blocked the item behind it. The bag now uses its own render type (`VendorShelfRenderer.BagType`, entityTranslucent without depth writes). Not compiled here: if `BagType` does not compile, the fallback is `RenderType.eyes(BAG_TEX)` in `bag()` (also no depth write, but additive and full-bright).

## v14f: deeper chute on the Booster Pack Vending Machine
- Packs were tiny in the tray: the chute was only 1.4 px deep, so a bigger pack clipped through the walls. The booster model's chute is now
  cut 3 px INTO the machine (`tools/groove_chute.py`, already applied to `booster_vendor_lower.json`): the body behind the flap is hollowed
  (x 5.44..13.33, y 3..7, z 1..4), the grey bezel is a frame around the opening, and the black flap moved to the back of the pocket.
- Tray pack scale 0.206 -> 0.30 (about 2.0 x 3.1 px), pack centre z -0.4 -> 0.3 (`BOOSTER_TRAY_Z`). Card and item machines are unchanged.
- If you regenerate the models with `make_vendor_family.py`, run `groove_booster_chute.py` again afterwards. The inventory item model
  (`models/item/booster_vendor.json`) was not changed, the groove is only on the placed block.
- Not compiled / run. Tune: `TRAY_PACK_SCALE`, `BOOSTER_TRAY_Z`.

## v14g: groove on all three machines, items inside it, keep buying
- `tools/groove_chute.py` (replaces `groove_booster_chute.py`) cuts the chute 3 px into the **card, booster and item** machines. The tray floor now uses one plain
  texture from the front lip to the back wall (no grey strip or dark edge row in between), the groove walls and ceiling are dark green, the back wall is black.
  Re-run it after `make_vendor_family.py`.
- Bought items now lie INSIDE the groove (`TRAY_Z` 2.5, was -0.4 / 0.3). `BOOSTER_TRAY_Z` is gone; one `TRAY_Z` for all machines. Bigger z = deeper.
- **Keep buying:** a right-click no longer collects first. Right-click the **chute** (the opening at the bottom, `VendorShelf.chuteAt`) to take everything in it;
  a right-click anywhere else buys, so items pile up in the chute (`VendorBlockEntity.TRAY_MAX` 4 -> 10, then "chute is full"). Lang string `vendor.tray_full` updated.
- Not compiled / run. Tune: `TRAY_Z`, `TRAY_*_SCALE`, `TRAY_MAX`, and the chute hit box in `VendorShelf.chuteAt`.
