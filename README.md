# Cardbound Arcade

Forge 1.20.1 mod built on Cardbound. **Version 13.0.0.**

- **Token machine**: buy Arcade Tokens (1 token = $1) with Create: Numismatics coins / bank (optional, by reflection).
- **Card vendor and booster vendor** (a booster pack costs 5 tokens, a card 1 token; `cardbound_arcade-vendors.toml`): 2-block vending machines with live stock on 3 x 3 shelves. A purchase drops that exact item and the slot refills from the pool.
- **Card Selling Station** (`card_seller`): sell a card stack, or sneak to sell every card. Prices in dollars (real-life card values, foil and grade bonuses), see `docs/PRICES.md`; config in `config/cardbound_arcade-card-seller.toml`.

Needs **Cardbound 2.0+** (mandatory; cards and packs carry NBT, see CHANGELOG). Create: Numismatics is optional. Buddycards is no longer used.

## Layout
- `src/main/java/com/example/cardboundarcade/`: code (seller, vendor shelf, pools, display text).
- `src/main/resources/`: mods.toml, pack.mcmeta, assets (models, textures, lang), data (recipes, loot tables, tags).
- `docs/`: change notes, vendor wiring detail, the Cardbound patch.
- `libs/`: put the Cardbound jar here to compile.

## Build
Java 17. Put the Cardbound jar in `libs/` (see `libs/PUT_CARDBOUND_JAR_HERE.txt`). Copy `gradlew`, `gradlew.bat` and `gradle/` from the Forge 1.20.1 (47.3.0) MDK.
**Gradle 8.x** (ForgeGradle 6 does not work with Gradle 9): `gradlew build`; the jar is in `build/libs/`. Install it on the server and every client together with Cardbound.

## What is in the code
- `CardboundArcade` (main class, creative tab), `Arcade` (token item, Token Machine, both vending machines), `CardSeller` (selling station).
- `TokenMachineBlock`: right-click buys 1 Arcade Token, sneak buys 8. Paid with Numismatics coins from the inventory (smallest first, change back). The Numismatics bank is not used.
- `VendorBlock` + `VendorBlockEntity` + `VendorRenderer`: card and booster vending machines (2 blocks tall). Pay tokens, a random shelf item drops into the tray, the slot refills. Hold a card or pack to lock the machine to its set, sneak with an empty hand to unlock.
- `ArcadeConfig`, `CardSellerConfig`, `VendorConfig`: the three config files.

Put the Cardbound jar in `libs/` first (see `libs/PUT_CARDBOUND_JAR_HERE.txt`). Nothing here has been run on a server; only the Card Selling Station has been seen in game.
# cardbound-arcade
