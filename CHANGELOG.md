# Changelog

Newest first. The version lives in `build.gradle` (and flows into `mods.toml`). To release: bump it and add a `## <version> (<date>)` section.

## 14.7.0 (v14g, 2026-12-01)
**Compiled and tested: no.**
- Version bumped from 13.0.0, so the jar is named `cardbound-arcade-1.20.1-14.7.0.jar`. Delete every older `cardbound-arcade-*.jar` from `mods/` before installing: if the old jar is still there, the groove / keep-buying changes do not show.
- Contents: groove in the card, booster and item machines, items lie inside it (`TRAY_Z`), keep buying (right-click the chute to collect). See `docs/CHANGES_v14.md` (v14g).

## Unreleased
**Compiled and tested: no.**

### Fixed: vending machine items showed the purple/black "missing texture"
- The three vending machine **item** models (`models/item/{card,booster,item}_vendor.json`, lower + upper half merged) reached y = 33, but Minecraft only accepts element coordinates from -16 to 32, so it dropped the whole model and drew the missing-texture model in the inventory and hotbar. The three models are now scaled 0.965 about the block centre (top at 31.85). The placed blocks (block models, max y 17 per half) were never affected.

### Added: cash register sound when selling cards
- `sounds/cash_register.ogg` (mono Vorbis, from the supplied mp3), `sounds.json`, subtitle in `en_us.json`, `CardboundArcade.CASH_REGISTER` sound event. Played by the Card Selling Station on a sale (single card and sell-all) instead of the cartography-table + XP-orb sounds. The "card put on top" click and the fail sounds are unchanged.

### Changed: Item Vending Machine packs items in a hanging box (replaces the zip-lock bag)
- Every item on the Item Vending Machine shelves (and the one that falls) is now a **retail hanging box** (`textures/misc/box.png`, hang tab with euro slot) in a **different colour per item** (12-colour palette picked from the item id + NBT, stable, not random per frame). `ziplock.png` and the translucent `BagType` render type are gone.
- The item is no longer rendered in 3D behind the bag: its **flat sprite is pasted on the box front** (particle icon from the item atlas), so nothing is hidden behind a translucent layer. Items with no atlas sprite (custom-renderer models) fall back to the item model drawn in front of the box.
- The tray still shows the bare item. Cards and packs in the Card / Booster machines are unchanged.
- New tool: `tools/make_box_texture.py` (regenerates `box.png`). Tune in `VendorShelfRenderer`: `BOX_W`, `BOX_BODY_H`, `BOX_D`, `SPRITE_PX`, `BOX_COLORS`.
- **Not compiled or run** (no JDK, Forge or Cardbound jar available when this was made). Check in game: box size vs. slot, sprite centred on the label panel, colours, falling box, a card / pack sprite in the Item machine.

### Changed: Cardbound 2.0 (cards and packs carry NBT)
Cardbound 2.0 turns cards into definition-based stacks: `cardbound:card` / `cardbound:location_card` with a `CardId` tag, and the generic pack `cardbound:booster` with `{PackSet:"set"}`. Original per-card items still exist; both kinds mix. What changed here (requires Cardbound **2.0+**):
- **Card Selling Station / `CardValue`**: location cards are recognised through `CardIdentity.isLocation` (a location carrier is not a `LocationCardItem`, so it was not sold before). Unit carriers were already handled by Cardbound's card provider. Price still = rarity x (1 + foil + grade): a carrier's rarity comes from its definition, foil and grade from `CardboundFoil` / `CardboundGrade` NBT, a slab keeps the whole card stack inside. A carrier with a missing or unknown `CardId` is not a card and is not bought.
- **Booster vendor / `CardboundPool`**: stock is built per pack option (`PackOption`): own packs as plain stacks, a data-defined set as `DataBoosterItem.of(set)` (a bare `cardbound:booster` would open "empty"), and the Mystery pack. Set lock: holding a generic booster locks to its `PackSet`, holding a Mystery booster does nothing, a locked machine never stocks the Mystery pack. `mystery_pack_chance` still applies.
- **Card vendor**: cards are built with their `CardId` (`CardItem.create`) instead of from the carrier item alone; data-defined sets (no pack item) are stocked from their definitions; location cards include location carriers (config `packsUseCarriers` decides original item or carrier for an id that has both). Holding a location carrier locks to its set.
- Docs/Cardbound patch: `PATCH_BoosterPackItem.txt` stays unnecessary (reflection). mods.toml now asks for Cardbound `[2.0,)`.
- **Not compiled or run** (no Forge, no Cardbound jar). Check: buy a card and a pack from each machine and open/sell them; set-lock with a Mystery and with a data-pack set; sell a location carrier, a foil card, a slab; world with `packsUseCarriers=true`.

### Merged: vendor remodel patch (vendor_machines)
- **All three vending machines are a full block wide** (x 0..16) with their own sheets `vmc_sheet`/`vmb_sheet`/`vmi_sheet` and new models. Renderer, price text, tray and click-slot lookup (`VendorShelf.slotAt`) use `VendorShelfRenderer.WIDEN` / `WIDE_X_SCALE`. Tools: `tools/make_vendor_sheet.py`, `tools/make_vendor_family.py`; docs `VENDOR_MODELS.md`.
- **Mystery pack odds**: `PackRoll` + config `mystery_pack_chance` (0.04) used by `CardboundPool.randomPack`.
- The patch's own `VendorConfig`/`VendorRenderer`/`VendorShelfRenderer` were older than v14 (flat item pool, no per-slot price, old bag) and were NOT copied; only their widening and pack odds were ported. Its old `ITEM_VENDOR.md` is kept as `docs/ITEM_VENDOR_v13.md`.
- Not compiled or run. Check in game: tray item sizes (tray is shallower now), item size in bags, price text position, card position in the clips.

### Added
- **Token Machine, Card Vending Machine and Booster Pack Vending Machine** as real code (they were only models and textures, the classes were in the v12 jar): `Arcade`, `TokenMachineBlock`/`BlockEntity`/`Renderer`, `VendorBlock`/`BlockEntity`/`Renderer`, `Money`. Vendor stock odds are in `cardbound_arcade-vendors.toml` (`card_rarity_weights`, `location_chance`, `foil_chance`, `grade_chance`).
- `CardboundArcade` (main class and creative tab) and `ArcadeConfig` (`cardbound_arcade-common.toml`: `price_in_spurs`, `coin_values`), which the station needed to compile.

### Changed (build)
- `CardboundPool` reads `BoosterPackItem`'s pool by reflection: Cardbound no longer needs the `entries()` patch to compile or run.

### Changed (station)
- **Cards slide into the Card Selling Station's slot.** On a sale up to 4 of the sold cards float in front of the slot, settle on it lying flat and are pushed in one after another. The screen shows 0 until the last card is in, then the amount.
- **The station takes graded cards**: Cardbound slabs are sold (right-click holding one, or sneak to sell every card and slab) at the card's price with the slab's grade bonus.

### Fixed
- **Glitched texture on the Card Selling Station**: the dark back box and the trim cap above it had their top faces at the same height, so they flickered (a jagged black strip). Also removed the same kind of overlap in the token machine and vending machine models (coplanar faces nudged 0.002).

### Removed
- Gacha prize loot tables (`data/.../loot_tables/lootbox`).
- **The four gacha machines** (standard, deluxe, premium, apotheosis) with their models, blockstates, recipes, loot tables, the capsule model and textures. The token machine and the vending machines stay. The token item is now "Arcade Token".

### Changed
- **Sell prices are in dollars** and follow real card values: common $0.55, uncommon $0.75, rare $1.50, epic $3.00 (middle of 0.2-0.9, 0.5-1, 1-2, 1-5). 1 Arcade Token = $1 = 1024 spurs (`spurs_per_dollar`).
- **Foil adds value**: foil 1 +15%, foil 2 +25%, foil 3 +50%. **Grade adds more**: copper +50%, gold +100%, diamond +200%, netherite +400% (added to the foil bonus). See `docs/PRICES.md`.
- **Vendor prices now have their own config** (`cardbound_arcade-vendors.toml`, `VendorConfig`): booster pack 5 tokens ($5), single card 1 token ($1). The vendors must read it, see `docs/PRICES.md`.

## 13.0.0 (2026-11-16)
**Compiled and tested: no.** Written without a Forge toolchain. Full notes and the edits to existing classes: `docs/CHANGES_v13.md`.

### Renamed
- **The mod is now Cardbound Arcade** (was Lootbox). Mod id `cardbound_arcade` (was `lootbox`), package `com.example.cardboundarcade`, config `cardbound_arcade-card-seller.toml`. Blocks and items from saves made with the old id will not load.

### Added
- **Card Selling Station** (`card_seller`): sells unit and location cards for Numismatics coins; config `cardbound_arcade-card-seller.toml`.
- **Live stock in the vending machines**: 9 real items on 3 x 3 shelves, a purchase drops that item, the slot refills from the Cardbound pool.
- **Prices on screens** for the token machine and the vendors.

### Changed
- Cardbound-style textures and models for all gacha machines, the token machine and both vendors (2-block vending machines).
- Texture coordinates clamped in the gacha, token and seller models (462 faces).
- **Cardbound is now mandatory; the Buddycards dependency is removed.**
- Pickaxe tag now includes the premium and deluxe gacha machines and the card seller.

## v14
Item Vending Machine (items in zip-lock bags, click the item you want), two-step card selling (put the card on top, click again to sell), bigger tray + tray items. See docs/CHANGES_v14.md.
