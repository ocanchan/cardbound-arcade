package com.example.cardboundarcade;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Coins in a player's inventory: counting, paying (small coins first) and handing out change. Server side. */
public final class Money {
    private Money() { }

    /** Total value in spurs of every money item in the main inventory. */
    public static long total(Inventory inv, Map<Item, Integer> coins) {
        long sum = 0;
        for (ItemStack s : inv.items) {
            Integer v = coins.get(s.getItem());
            if (v != null) sum += (long) v * s.getCount();
        }
        return sum;
    }

    /** Takes {@code spurs} out of the inventory (smallest coins first) and gives change back. Returns false if the player has too little. */
    public static boolean spend(ServerPlayer sp, long spurs, Map<Item, Integer> coins) {
        Inventory inv = sp.getInventory();
        if (total(inv, coins) < spurs) return false;
        List<Map.Entry<Item, Integer>> denoms = new ArrayList<>(coins.entrySet());
        denoms.sort((a, b) -> Integer.compare(a.getValue(), b.getValue()));      // small coins first
        long remaining = spurs;
        for (Map.Entry<Item, Integer> d : denoms) {
            if (remaining <= 0) break;
            for (ItemStack s : inv.items) {
                if (remaining <= 0) break;
                if (s.isEmpty() || s.getItem() != d.getKey()) continue;
                long need = (remaining + d.getValue() - 1) / d.getValue();
                int take = (int) Math.min(s.getCount(), need);
                s.shrink(take);
                remaining -= (long) take * d.getValue();
            }
        }
        inv.setChanged();
        if (remaining < 0) payOut(sp, -remaining, coins);                          // change
        return true;
    }

    /** Hands out {@code spurs} as coins, biggest denominations first. */
    public static void payOut(ServerPlayer sp, long spurs, Map<Item, Integer> coins) {
        List<Map.Entry<Item, Integer>> denoms = new ArrayList<>(coins.entrySet());
        denoms.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        long rest = spurs;
        for (Map.Entry<Item, Integer> e : denoms) {
            long count = rest / e.getValue();
            rest -= count * e.getValue();
            int max = new ItemStack(e.getKey()).getMaxStackSize();
            while (count > 0) {
                int k = (int) Math.min(count, max);
                give(sp, new ItemStack(e.getKey(), k));
                count -= k;
            }
        }
    }

    public static void give(ServerPlayer sp, ItemStack stack) {
        if (!sp.getInventory().add(stack)) sp.drop(stack, false);
    }
}
