package com.example.cardboundarcade;

import net.minecraftforge.common.ForgeConfigSpec;

/** Config for the Card Selling Station -> config/cardbound_arcade-card-seller.toml */
public class CardSellerConfig {
    public static final ForgeConfigSpec SPEC;
    /** Spurs that make one dollar. 1 Arcade Token = $1, so keep this equal to the token machine's price_in_spurs. */
    public static final ForgeConfigSpec.IntValue SPURS_PER_DOLLAR;
    /** Base sell price of ONE card, in dollars, by item rarity (middle of the real-life range). */
    public static final ForgeConfigSpec.DoubleValue PRICE_COMMON, PRICE_UNCOMMON, PRICE_RARE, PRICE_EPIC;
    /** Extra value from foil (index 1..3) and grade (index 1..4), added together then applied as 1 + bonus. */
    public static final ForgeConfigSpec.DoubleValue FOIL_1, FOIL_2, FOIL_3;
    public static final ForgeConfigSpec.DoubleValue GRADE_COPPER, GRADE_GOLD, GRADE_DIAMOND, GRADE_NETHERITE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("card_seller");
        SPURS_PER_DOLLAR = b.comment("Spurs per $1 (Create: Numismatics: spur=1, bevel=8, sprocket=16, cog=64, crown=512, sun=4096).",
                "1 Arcade Token = $1, so a 5 token booster pack = $5. Keep equal to the token machine price_in_spurs (default 1024).")
                .defineInRange("spurs_per_dollar", 1024, 1, 100_000_000);

        b.comment("Base sell price of one plain card, in DOLLARS. Real-life ranges: common 0.2-0.9, uncommon 0.5-1, rare 1-2, epic 1-5").push("base_price_dollars");
        PRICE_COMMON = b.defineInRange("common", 0.55, 0.0, 1_000_000.0);
        PRICE_UNCOMMON = b.defineInRange("uncommon", 0.75, 0.0, 1_000_000.0);
        PRICE_RARE = b.defineInRange("rare", 1.50, 0.0, 1_000_000.0);
        PRICE_EPIC = b.defineInRange("epic", 3.00, 0.0, 1_000_000.0);
        b.pop();

        b.comment("Foil adds this fraction of the base price (0.15 = +15%)").push("foil_bonus");
        FOIL_1 = b.defineInRange("foil_1", 0.15, 0.0, 1000.0);
        FOIL_2 = b.defineInRange("foil_2", 0.25, 0.0, 1000.0);
        FOIL_3 = b.defineInRange("foil_3", 0.50, 0.0, 1000.0);
        b.pop();

        b.comment("Grade adds this fraction of the base price on top of foil (1.0 = +100%)").push("grade_bonus");
        GRADE_COPPER = b.defineInRange("copper", 0.5, 0.0, 1000.0);
        GRADE_GOLD = b.defineInRange("gold", 1.0, 0.0, 1000.0);
        GRADE_DIAMOND = b.defineInRange("diamond", 2.0, 0.0, 1000.0);
        GRADE_NETHERITE = b.defineInRange("netherite", 4.0, 0.0, 1000.0);
        b.pop();

        b.pop();
        SPEC = b.build();
    }
}
