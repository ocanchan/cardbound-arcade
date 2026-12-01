package com.example.cardboundarcade;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** General config -> config/cardbound_arcade-common.toml. Money items (Create: Numismatics coins) and the token price. */
public class ArcadeConfig {
    public static final ForgeConfigSpec SPEC;
    /** Spurs one Arcade Token costs at the token machine (also the value of $1, see CardSellerConfig.SPURS_PER_DOLLAR). */
    public static final ForgeConfigSpec.IntValue TOKEN_PRICE;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> COIN_VALUES;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("economy");
        TOKEN_PRICE = b.comment("Spurs one Arcade Token costs at the Token Machine (1 token = $1)")
                .defineInRange("price_in_spurs", 1024, 1, 100_000_000);
        COIN_VALUES = b.comment("Money items and what each is worth in spurs, as \"item_id=spurs\". Defaults: Create: Numismatics coins.")
                .defineList("coin_values", List.of(
                        "numismatics:spur=1", "numismatics:bevel=8", "numismatics:sprocket=16",
                        "numismatics:cog=64", "numismatics:crown=512", "numismatics:sun=4096"),
                        o -> o instanceof String s && s.contains("="));
        b.pop();
        SPEC = b.build();
    }

    /** The configured money items that exist in this game (missing mods are skipped), item -> spurs. */
    public static Map<Item, Integer> coinValues() {
        Map<Item, Integer> out = new LinkedHashMap<>();
        for (String line : COIN_VALUES.get()) {
            int eq = line.lastIndexOf('=');
            if (eq < 1) continue;
            try {
                ResourceLocation id = new ResourceLocation(line.substring(0, eq).trim());
                int value = Integer.parseInt(line.substring(eq + 1).trim());
                Item item = ForgeRegistries.ITEMS.getValue(id);
                if (item != null && item != Items.AIR && value > 0) out.put(item, value);
            } catch (RuntimeException ignored) { }
        }
        return out;
    }
}
