# Prices

**1 Arcade Token = $1 = 1024 spurs** (`spurs_per_dollar` in `config/cardbound_arcade-card-seller.toml`).
The station pays in Numismatics coins.

## Vending machine prices
`config/cardbound_arcade-vendors.toml` (class `VendorConfig`):

| Machine | Key | Default |
|---|---|---|
| Booster Pack Vending Machine | `pack_cost_tokens` | 5 tokens ($5 per pack) |
| Card Vending Machine | `card_cost_tokens` | 1 token ($1 per card) |

`VendorBlock` and `VendorRenderer` read these for the purchase and for the "x<cost>" price screen.

## Formula
`price = base(rarity) x (1 + foil bonus + grade bonus)`, then x `spurs_per_dollar`.

Base (middle of the real-life range): common $0.55 (0.2-0.9), uncommon $0.75 (0.5-1), rare $1.50 (1-2), epic $3.00 (1-5).
Foil bonus: foil 1 +0.15, foil 2 +0.25, foil 3 +0.5.
Grade bonus (added on top of foil): copper +0.5, gold +1.0, diamond +2.0, netherite +4.0.

## Foil, no grade
| Rarity | Plain | Foil 1 | Foil 2 | Foil 3 |
|---|---|---|---|---|
| Common | $0.55 | $0.63 | $0.69 | $0.83 |
| Uncommon | $0.75 | $0.86 | $0.94 | $1.12 |
| Rare | $1.50 | $1.72 | $1.88 | $2.25 |
| Epic | $3.00 | $3.45 | $3.75 | $4.50 |

## Graded, no foil
| Rarity | Copper | Gold | Diamond | Netherite |
|---|---|---|---|---|
| Common | $0.83 | $1.10 | $1.65 | $2.75 |
| Uncommon | $1.12 | $1.50 | $2.25 | $3.75 |
| Rare | $2.25 | $3.00 | $4.50 | $7.50 |
| Epic | $4.50 | $6.00 | $9.00 | $15.00 |

Example: epic, foil 3, netherite = 3.00 x (1 + 0.5 + 4.0) = $16.50 = 16,896 spurs.
All numbers are in the config.

## Graded cards in slabs
The station also takes Cardbound slabs (graded cards). A slab is priced as its card with the slab's grade: base x (1 + foil bonus + grade bonus). The card slides into the slot, the slab case is taken with it.
