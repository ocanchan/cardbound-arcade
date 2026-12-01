package com.example.cardboundarcade;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/**
 * Prices of the two vending machines, in Arcade Tokens (1 token = $1) -> config/cardbound_arcade-vendors.toml
 * The vendor block entities and renderers read {@link #CARD_COST} and {@link #PACK_COST} (see docs/PRICES.md),
 * and the price screens draw "x" + cost.
 */
public class VendorConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue CARD_COST, PACK_COST;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> ITEM_POOL;
    public static final ForgeConfigSpec.ConfigValue<List<? extends Integer>> CARD_WEIGHTS;
    public static final ForgeConfigSpec.DoubleValue LOCATION_CHANCE, FOIL_CHANCE, GRADE_CHANCE, MYSTERY_PACK_CHANCE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("vendors");
        b.comment("Tokens one card from the Card Vending Machine costs (1 token = $1)");
        CARD_COST = b.defineInRange("card_cost_tokens", 1, 1, 64);
        b.comment("Tokens one booster pack from the Booster Pack Vending Machine costs (5 = $5 per pack)");
        PACK_COST = b.defineInRange("pack_cost_tokens", 5, 1, 64);
        CARD_WEIGHTS = b.comment("What the Card Vending Machine stocks: weights for common, uncommon, rare, epic")
                .defineList("card_rarity_weights", List.of(60, 25, 10, 5), o -> o instanceof Integer i && i >= 0);
        LOCATION_CHANCE = b.comment("Chance that a stocked card is a location card (a pack holds one 1 time in 3)")
                .defineInRange("location_chance", 0.08, 0.0, 1.0);
        FOIL_CHANCE = b.comment("Chance that a stocked card is foil")
                .defineInRange("foil_chance", 0.05, 0.0, 1.0);
        GRADE_CHANCE = b.comment("Chance that a stocked card is graded (copper to netherite)")
                .defineInRange("grade_chance", 0.02, 0.0, 1.0);
        MYSTERY_PACK_CHANCE = b.comment("Booster machine: every pack is equally likely and costs the same, except the Mystery pack, which fills a stocked slot only with this chance (0.04 = 4 %)")
                .defineInRange("mystery_pack_chance", 0.04, 0.0, 1.0);
        ITEM_POOL = b.comment("What the Item Vending Machine stocks, one entry per line: \"namespace:item,count,price\" where count is how many items one",
                        "purchase gives and price is in Arcade Tokens (1-64). Unknown items (mod not installed) are skipped.")
                .defineList("item_pool", List.of(
                        "minecraft:iron_ingot,4,2", "minecraft:gold_ingot,3,3", "minecraft:diamond,1,6", "minecraft:emerald,2,3",
                        "minecraft:redstone,16,2", "minecraft:lapis_lazuli,16,2", "minecraft:glowstone_dust,8,2",
                        "minecraft:ender_pearl,1,4", "minecraft:experience_bottle,3,4", "minecraft:golden_apple,1,5",
                        "minecraft:name_tag,1,3", "minecraft:saddle,1,6", "minecraft:bread,8,1", "minecraft:cooked_beef,8,2",
                        "minecraft:arrow,16,1", "minecraft:torch,16,1", "cardbound:deck_box,1,4"),
                        o -> o instanceof String s && !s.isBlank());
        b.pop();
        SPEC = b.build();
    }
}
