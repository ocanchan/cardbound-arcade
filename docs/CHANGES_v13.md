# Cardbound Arcade v13 (on top of v12)

I only had the v12 **jar**, not its source. So this is a drop-in tree: everything new or changed is here, and the few edits
to existing classes are listed under "Edits to your existing classes". No jar built (no Minecraft toolchain here), nothing compiled.

## How to use
Copy `src/` over your project (it overwrites the changed resources, adds the new Java files), then do the edits below.
`src/main/resources/META-INF/mods.toml` is v13: version 13.0.0, **Cardbound mandatory, Buddycards dependency removed**.

## What changed
**Look (Cardbound style):** all gacha machine textures (4 tiers, geometry untouched), token machine (new TOKEN sign, price screen,
fixed glitched UVs on the roof/tray), card vendor and booster vendor rebuilt as 2-block vending machines (recessed window,
3 x 3 shelves, keypad, price screen, card slit, tray). Item models rebuilt. Every out-of-range texture coordinate in the gacha /
token / seller models is now clamped (462 faces), so nothing bleeds neighbouring pixels. The only exception is `capsule.json`,
whose seam ring overscans on purpose.

**New: Card Selling Station** (`card_seller`): right-click with a card = sell the stack, sneak = sell every card in the inventory.
Pays Numismatics coins (largest first). Display shows 0, then the exact amount paid for 5 s. Sells unit cards AND location cards.
Prices: `config/cardbound_arcade-card-seller.toml` (placeholders), all scaling in `CardValue.unitPrice()`.

**New: live stock in the vending machines.** 9 real items behind the glass. Buying takes one of THEM at random (that exact item,
foil / grade included), it tips off its shelf and drops, and the slot is refilled from the pool.
Card machine pool: cards from every `BoosterPackItem` (Cardbound + add-ons) by rarity weights, plus location cards (about 8 % of
slots, the same rate a pack gives them: 1 pack in 3 holds an extra one), foil / grade chance. Booster machine pool: the pack items.

**Prices on screens:** token machine shows `price_in_spurs` (default 1024), vendors show `x1` / `x2` (default token cost).

## Edits to your existing classes (names in <> are yours)
1. `CardboundArcade.java` constructor, after the other registers: `CardSeller.init(bus);`
2. `build.gradle`: replace the Buddycards compile dependency with Cardbound (compileOnly / deobf). Delete `CardPicker` and every
   `BuddycardItem` / Buddycards collection-tracking call; `CardboundPool` replaces them.
3. **Cardbound**, `BoosterPackItem`: add `public List<Entry> entries() { return pool.get(); }` (see `PATCH_BoosterPackItem.txt`).
4. `CardVendorBlockEntity`: `public final VendorShelf shelf = new VendorShelf();` + save/load/sync, fill on load, `shelf.take(...)`
   when buying, `shelf.restock(...)` when the set lock changes, start your slide-out `VendorShelf.fallTicks(shelf.fallSlot())`
   ticks later, override `getRenderBoundingBox()` to 2 blocks tall. Pool:
   `CardboundPool.randomCard(rnd, lockedSet, excludedSets, weights, 0.08, foilChance, gradeChance)` for the card machine,
   `CardboundPool.randomPack(rnd, lockedSet, excludedPacks)` for the booster machine. Locking = `CardProviders.setKey(card)`
   (unit cards) or the location's `def().set()`.
5. `CardVendorRenderer.render(...)`: `VendorShelfRenderer.draw(be.shelf, facing, level, partialTick, CARD_SCALE or PACK_SCALE, ...)`
   and draw the cost on the price screen with `DisplayText.draw(..., "x" + cost, 0xA6FFD2, 3.3f, 0.0f, 23.2f, 2.8f, 1.8f)`
   (screen face x 1.6..5, y 21.6..24.8, z 0.5; adjust to taste).
6. `TokenMachineRenderer.render(...)`, at the end:
   `DisplayText.draw(ps, buf, facing, String.valueOf(ArcadeConfig.TOKEN_PRICE.get()), 0xA6FFD2, 0.8f, 1.3f, 12.45f, 4.6f, 2.2f);`
7. If your renderer places the sliding-out card with constants: the slit moved to centre x 9.3, y 8.45, z 0.4; tray top y 3.0, front z -1.4.
8. Language strings now say Cardbound instead of Buddycards (already in `en_us.json`). Pickaxe tag now includes the premium and
   deluxe gacha machines (v12 missed them) and the card seller.

## Not verified
Nothing here was compiled or run in Minecraft. Renders were made with my own renderer from the model JSON, so lighting and glass
will differ slightly in-game. Item sprite sizes were checked against Cardbound's art (card 16x24 in a 32x32 sprite, location card
32x48 in 64x64, pack 8x14 in 16x16).
