package com.example.cardboundarcade;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;

/**
 * Which pack the Booster Pack Vending Machine stocks next. Plain Java (no Minecraft imports) so it can be tested alone.
 *
 * Every normal pack is equally likely. The mystery pack is the one exception: it comes up only with probability
 * {@code mysteryChance} per stocked slot (config {@code mystery_pack_chance}), however many packs exist. The price stays flat
 * ({@code pack_cost_tokens}) for every pack, mystery included.
 */
public final class PackRoll {
    private PackRoll() { }

    /**
     * @param packs         every pack the machine may stock (already filtered by a set lock, if any)
     * @param isMystery     true for the mystery pack(s)
     * @param mysteryChance 0..1, chance that a slot gets a mystery pack when both kinds are available
     * @param nextDouble    uniform [0,1), e.g. {@code rnd::nextDouble}
     * @param nextInt       uniform [0,n), e.g. {@code rnd::nextInt}
     * @return the chosen pack, or null when {@code packs} is empty
     */
    public static <T> T pick(List<T> packs, Predicate<T> isMystery, double mysteryChance, DoubleSupplier nextDouble, IntUnaryOperator nextInt) {
        if (packs.isEmpty()) return null;
        List<T> normal = new ArrayList<>(), mystery = new ArrayList<>();
        for (T p : packs) (isMystery.test(p) ? mystery : normal).add(p);
        if (normal.isEmpty()) return mystery.get(nextInt.applyAsInt(mystery.size()));   // machine locked to the mystery pack
        if (mystery.isEmpty()) return normal.get(nextInt.applyAsInt(normal.size()));
        boolean m = nextDouble.getAsDouble() < mysteryChance;
        List<T> from = m ? mystery : normal;
        return from.get(nextInt.applyAsInt(from.size()));
    }
}
