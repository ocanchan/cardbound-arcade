package com.example.cardboundarcade;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/**
 * What the Item Vending Machine sells: the {@code item_pool} list in config/cardbound_arcade-vendors.toml,
 * entries "namespace:item,count,price" (price in Arcade Tokens). Entries whose item does not exist are skipped.
 */
public final class ItemPool {
    private ItemPool() { }

    public record Entry(Item item, int count, int price) { }

    /** Price used for an item that is on a shelf but no longer in the config. */
    private static final int FALLBACK_PRICE = 4;

    public static List<Entry> entries() {
        List<Entry> out = new ArrayList<>();
        for (String line : VendorConfig.ITEM_POOL.get()) {
            String[] p = line.split(",");
            ResourceLocation id = ResourceLocation.tryParse(p[0].trim());
            if (id == null || !ForgeRegistries.ITEMS.containsKey(id)) continue;
            Item item = ForgeRegistries.ITEMS.getValue(id);
            if (item == null || item == net.minecraft.world.item.Items.AIR) continue;
            try {
                int count = p.length > 1 ? Integer.parseInt(p[1].trim()) : 1;
                int price = p.length > 2 ? Integer.parseInt(p[2].trim()) : 1;
                out.add(new Entry(item, Math.max(1, Math.min(count, new ItemStack(item).getMaxStackSize())), Math.max(1, Math.min(price, 64))));
            } catch (NumberFormatException ignored) { }
        }
        return out;
    }

    /** A random item from the pool, avoiding the ones already on the shelves when it can. EMPTY if the pool is empty. */
    public static ItemStack random(RandomSource rnd, List<ItemStack> onShelf) {
        List<Entry> all = entries();
        if (all.isEmpty()) return ItemStack.EMPTY;
        Entry pick = all.get(rnd.nextInt(all.size()));
        for (int tries = 0; tries < 12; tries++) {
            Entry e = all.get(rnd.nextInt(all.size()));
            boolean dup = false;
            for (ItemStack s : onShelf) if (!s.isEmpty() && s.getItem() == e.item()) { dup = true; break; }
            if (!dup) { pick = e; break; }
        }
        return new ItemStack(pick.item(), pick.count());
    }

    /** Tokens one purchase of this stack costs. */
    public static int priceOf(ItemStack s) {
        for (Entry e : entries()) if (e.item() == s.getItem()) return e.price();
        return FALLBACK_PRICE;
    }
}
