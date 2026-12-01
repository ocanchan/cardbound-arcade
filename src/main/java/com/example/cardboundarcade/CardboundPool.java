package com.example.cardboundarcade;

import com.cardbound.card.CardMeta;
import com.cardbound.carddef.CardDefinition;
import com.cardbound.carddef.CardDefinitions;
import com.cardbound.carddef.CardItem;
import com.cardbound.carddef.CardKind;
import com.cardbound.carddef.CarrierConfig;
import com.cardbound.pack.Packs;
import com.cardbound.sets.BoosterPackItem;
import com.cardbound.sets.DataBoosterItem;
import com.cardbound.sets.LocationCardItem;
import com.cardbound.sets.MysteryBoosterItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * The pools the vending machines stock from, built on Cardbound's booster packs (Cardbound 2.0, where cards and packs carry NBT).
 *
 * A "pack" is one of:
 *  - an own pack item (Overworld / Nether / End and add-ons' {@link BoosterPackItem}s): a plain stack of that item,
 *  - the generic booster {@code cardbound:booster} for a set that only has card definitions: a stack tagged {@code {PackSet:"set"}}
 *    ({@link DataBoosterItem#of}); without that tag it would open as an empty pack,
 *  - the Mystery booster ({@code cardbound:mystery_booster}): cards from every set. It is not tied to a set.
 * A "card" is either an original per-card item, or a {@code cardbound:card} / {@code cardbound:location_card} stack whose {@code CardId}
 * names a definition ({@link CardItem#create}); a carrier without its CardId is an "Unknown Card", so cards are never built from the item alone.
 * The booster vendor sells the packs, the card vendor sells cards out of the same sets' pools.
 * Reads the own packs' contents by reflection, so Cardbound needs no patch.
 */
public final class CardboundPool {
    private CardboundPool() { }

    /** One pack the booster vendor can stock: the stack to sell, the set it is locked to ("" for none) and whether it is the Mystery pack. */
    public record PackOption(ItemStack stack, String set, boolean mystery) { }

    /** Every pack of Cardbound or an add-on, plus a generic booster for every definition-only set, plus the Mystery pack. */
    public static List<PackOption> packs() {
        List<PackOption> out = new ArrayList<>();
        java.util.Set<String> own = new java.util.HashSet<>();
        for (Item i : ForgeRegistries.ITEMS.getValues()) {
            if (i instanceof MysteryBoosterItem) out.add(new PackOption(new ItemStack(i), "", true));
            else if (i instanceof DataBoosterItem) continue;                           // one item for all sets: made per set below
            else if (i instanceof BoosterPackItem p) { out.add(new PackOption(new ItemStack(p), p.set(), false)); own.add(p.set()); }
        }
        for (String set : CardDefinitions.sets()) {                                    // data-defined sets (no pack item of their own)
            if (own.contains(set) || CardDefinitions.ofSet(set, CardKind.UNIT).isEmpty()) continue;
            out.add(new PackOption(DataBoosterItem.of(set), set, false));
        }
        return out;
    }

    /**
     * A random pack for the booster vendor, as a fresh ItemStack (a data-defined set's pack carries its {@code PackSet} tag).
     * @param lockedSet    "" = any set, otherwise only that set's pack (the Mystery pack is not any set's, so a lock excludes it)
     * @param excludedSets set keys never sold while not locked
     */
    public static ItemStack randomPack(RandomSource rnd, String lockedSet, Set<String> excludedSets) {
        List<PackOption> c = new ArrayList<>();
        for (PackOption p : packs()) {
            if (!lockedSet.isEmpty()) { if (!p.set().equals(lockedSet)) continue; }
            else if (!p.mystery() && excludedSets.contains(p.set())) continue;
            c.add(p);
        }
        PackOption pick = PackRoll.pick(c, PackOption::mystery,
                VendorConfig.MYSTERY_PACK_CHANCE.get(), rnd::nextDouble, rnd::nextInt);
        return pick == null ? ItemStack.EMPTY : pick.stack().copy();
    }

    /**
     * A random location card (Cardbound's, add-ons' and data-defined ones), restricted like the cards: locked set, or not an excluded set.
     * A location that exists as an original item AND as a definition (same id) is one entry; the definition (a NBT carrier) wins when
     * Cardbound's config {@code packsUseCarriers} is on, like in its packs.
     */
    public static ItemStack randomLocation(RandomSource rnd, String lockedSet, Set<String> excludedSets) {
        Map<ResourceLocation, ItemStack> locs = new LinkedHashMap<>();
        boolean carriers = CarrierConfig.PACKS_USE_CARRIERS.get();
        for (Item i : ForgeRegistries.ITEMS) {
            if (!(i instanceof LocationCardItem l) || !setAllowed(l.def().set(), lockedSet, excludedSets)) continue;
            locs.put(ForgeRegistries.ITEMS.getKey(i), new ItemStack(i));
        }
        for (CardDefinition d : CardDefinitions.all()) {
            if (d.kind() != CardKind.LOCATION || !setAllowed(d.set(), lockedSet, excludedSets)) continue;
            if (carriers || !locs.containsKey(d.id())) locs.put(d.id(), CardItem.create(d));
        }
        if (locs.isEmpty()) return ItemStack.EMPTY;
        List<ItemStack> l = new ArrayList<>(locs.values());
        return l.get(rnd.nextInt(l.size())).copy();
    }

    private static boolean setAllowed(String set, String lockedSet, Set<String> excludedSets) {
        return lockedSet.isEmpty() ? !excludedSets.contains(set) : set.equals(lockedSet);
    }

    /** One card of a pool entry: for a definition-based entry the carrier WITH its CardId, else the entry's own item. */
    private static ItemStack stackOf(BoosterPackItem.Entry e) {
        return e.cardId() != null ? CardItem.create(e.cardId(), CardKind.UNIT) : new ItemStack(e.item().get());
    }

    /**
     * A random card for the card vendor.
     * @param lockedSet    "" = any set, otherwise only cards of that set
     * @param excludedSets set keys never sold while not locked
     * @param weights      relative weight per rarity: [common, uncommon, rare, epic]
     * @param locationChance 0..1, chance the card is a location card of an allowed set (a pack holds one location
     *                     per 3 packs on top of its 4 cards, which is about 0.08 per card)
     * @param foilChance   0..1, a foil card gets Cardbound foil look 1..3 (70/22/8); locations can be foil too
     * @param gradeChance  0..1, a pre-graded unit card gets grade 1..4 (copper..netherite); locations are never graded
     */
    public static ItemStack randomCard(RandomSource rnd, String lockedSet, Set<String> excludedSets,
                                       int[] weights, double locationChance, double foilChance, double gradeChance) {
        if (rnd.nextDouble() < locationChance) {
            ItemStack loc = randomLocation(rnd, lockedSet, excludedSets);
            if (!loc.isEmpty()) {
                if (rnd.nextDouble() < foilChance) CardMeta.setFoil(loc, Packs.rollFoil(new Random(rnd.nextLong())));
                return loc;
            }
        }
        List<List<BoosterPackItem.Entry>> byRarity = new ArrayList<>();
        for (int i = 0; i < 4; i++) byRarity.add(new ArrayList<>());
        int count = 0;
        for (Map.Entry<String, List<BoosterPackItem.Entry>> set : cardPools().entrySet()) {
            if (!setAllowed(set.getKey(), lockedSet, excludedSets)) continue;
            for (BoosterPackItem.Entry e : set.getValue()) {
                int r = Math.min(3, e.rarity().ordinal());
                byRarity.get(r).add(e);
                count++;
            }
        }
        if (count == 0) return ItemStack.EMPTY;

        int total = 0;                                           // only rarities that actually have cards take part
        for (int r = 0; r < 4; r++) if (!byRarity.get(r).isEmpty()) total += Math.max(0, weights[r]);
        List<BoosterPackItem.Entry> pick = null;
        if (total > 0) {
            int roll = rnd.nextInt(total);
            for (int r = 0; r < 4 && pick == null; r++) {
                if (byRarity.get(r).isEmpty()) continue;
                roll -= Math.max(0, weights[r]);
                if (roll < 0) pick = byRarity.get(r);
            }
        }
        if (pick == null) {                                      // all weights 0: uniform over everything
            pick = new ArrayList<>();
            for (List<BoosterPackItem.Entry> l : byRarity) pick.addAll(l);
        }
        ItemStack card = stackOf(pick.get(rnd.nextInt(pick.size())));

        Random jr = new Random(rnd.nextLong());
        if (rnd.nextDouble() < foilChance) CardMeta.setFoil(card, Packs.rollFoil(jr));
        if (rnd.nextDouble() < gradeChance) CardMeta.setGrade(card, 1 + rnd.nextInt(4));
        return card;
    }

    /**
     * The unit cards of every set, by set key. A set with an own pack item uses that pack's pool (what the pack really holds, original items
     * or carriers per Cardbound's config); every other set with card definitions uses its definitions, as the generic booster does.
     * A card id appears once.
     */
    private static Map<String, List<BoosterPackItem.Entry>> cardPools() {
        Map<String, List<BoosterPackItem.Entry>> out = new LinkedHashMap<>();
        java.util.Set<ResourceLocation> seen = new java.util.HashSet<>();
        for (Item i : ForgeRegistries.ITEMS.getValues()) {
            if (!(i instanceof BoosterPackItem p) || i instanceof MysteryBoosterItem || i instanceof DataBoosterItem) continue;
            List<BoosterPackItem.Entry> l = new ArrayList<>();
            for (BoosterPackItem.Entry e : entriesOf(p)) {
                ResourceLocation id = e.cardId() != null ? e.cardId() : ForgeRegistries.ITEMS.getKey(e.item().get());
                if (seen.add(id)) l.add(e);
            }
            out.computeIfAbsent(p.set(), k -> new ArrayList<>()).addAll(l);
        }
        for (String set : CardDefinitions.sets()) {
            if (out.containsKey(set)) continue;
            List<BoosterPackItem.Entry> l = new ArrayList<>();
            for (BoosterPackItem.Entry e : BoosterPackItem.definitionPool(set)) if (seen.add(e.cardId())) l.add(e);
            if (!l.isEmpty()) out.put(set, l);
        }
        return out;
    }

    private static java.lang.reflect.Field poolField;

    /**
     * The unit cards an OWN pack item can hold. Reads BoosterPackItem's private {@code pool} supplier by reflection, so Cardbound needs
     * NO patch (the field is Cardbound's own, never remapped). Not for the generic or the Mystery booster: their pool is empty here
     * (they work through {@code packPool}); data-defined sets are read from their definitions in {@link #cardPools()}.
     */
    @SuppressWarnings("unchecked")
    private static List<BoosterPackItem.Entry> entriesOf(BoosterPackItem p) {
        try {
            if (poolField == null) {
                poolField = BoosterPackItem.class.getDeclaredField("pool");
                poolField.setAccessible(true);
            }
            Object v = ((java.util.function.Supplier<?>) poolField.get(p)).get();
            return v == null ? List.of() : (List<BoosterPackItem.Entry>) v;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return List.of();
        }
    }
}
