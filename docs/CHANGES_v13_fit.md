# v13 fit fix: machine spacing + card size

**Spacing.** All 6 machine models (card/booster vendor upper+lower, token machine, card seller) are now 0.8x as wide
(x only, centred), so side-by-side machines have a visible gap (about 4 px) instead of touching. UVs were frozen
before scaling, so textures squash instead of sampling a different region.
Renderer positions follow via `ModelFit.x()` (shelf items) and `DisplayText` (screen text is squashed the same way).
To change the gap: set `X_SCALE` in `ModelFit.java` and rerun the same x scale on the models
(1.0 = touching, 0.8 = about 4 px gap, 0.7 = about 5 px).

**Card Selling Station.** `CARD_SCALE` 0.85 -> 0.5 (card was ~10 px wide, slot is ~7 px). `SLOT_BACK_Z` 1.6 -> 5.5 so the
card slides all the way into the machine instead of stopping half out.

**Vending tray.** A bought item no longer spawns as a dropped entity: after the fall animation it lands in the dispenser tray
(stored in `VendorBlockEntity.tray`, saved, synced, max 4) and is drawn lying in the tray. Right-click the machine (either half,
any item in hand) to collect everything in it; a full tray blocks buying until emptied. Breaking the machine drops the tray.
Tray item size / position: `TRAY_CARD_SCALE`, `TRAY_PACK_SCALE`, `TRAY_X/Y/Z` in `VendorShelfRenderer`.

**Item fit (v13b).** Items on the shelves / tray / seller slot are now drawn at `ITEM_FIT` (= X_SCALE x 0.92) times their old scale. The v13 spacing change squeezed slot positions but not the items, so neighbours overlapped and z-fought (striped, glitchy look). Tune `ITEM_FIT` in `VendorShelfRenderer`.

**Item size (v13c).** Shelf items were still too big and the tray items overflowed the tray. Shelf: `CARD_SCALE` 0.58 -> 0.50, `PACK_SCALE` 0.52 -> 0.45
(card now 1.5 x 2.2 px in a 2.0 px slot). Tray: items were 1.5-1.6 px deep in a 1.4 px tray and poked through its front wall, and their spacing was
squeezed by `X_SCALE` so they overlapped. `TRAY_*_SCALE` 0.5 / 0.55 -> 0.37 (items about 1.1 px deep), tray z centred at -0.2, spacing now computed
in real pixels and shrunk when 4 items share the tray. The Card Selling Station is unchanged (it keeps its own `CARD_SCALE`).

**Item size, calibrated (v13d).** v13c was still about 2x too big. The in-game screenshot showed cards ~3.7 px wide in a 2.0 px slot (overlap = z-fighting
stripes). Cause: the size maths assumed a card is 4 px wide at scale 1.0; in the game it is ~10 x 15 px (same figure the seller note measured). Now:
shelf `CARD_SCALE` 0.24 / `PACK_SCALE` 0.23 (card 1.75 x 2.6 px, pack 1.6 x 2.4 px), tray scales 0.15 (items ~1.1 px deep). Seller untouched.
