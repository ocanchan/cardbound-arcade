package com.example.cardboundarcade;

import com.cardbound.card.CardIdentity;
import com.cardbound.card.CardMeta;
import com.cardbound.card.CardProviders;
import com.cardbound.slab.Slabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.fml.ModList;

/**
 * What a card is worth. THIS is the one place to change when the price scaling gets designed:
 * everything the station pays goes through {@link #unitPrice(ItemStack)}.
 *
 * Cards are Cardbound cards: anything a Cardbound card provider supports (Cardbound's own sets, add-on sets,
 * and Buddycards through Cardbound's compat provider). Since Cardbound 2.0 a card is either an original per-card item
 * or a carrier stack ({@code cardbound:card} / {@code cardbound:location_card}) whose NBT {@code CardId} names a card definition;
 * in both cases the stack's rarity ({@link ItemStack#getRarity()}) is the card's own (a carrier reads it from its definition,
 * and an unknown or missing CardId is not a card at all, so it is never bought). Foil (0-3) and grade (0 none, 1 copper .. 4 netherite)
 * are NBT tags read through {@link CardMeta}, a slab holds the whole card stack (NBT included) inside its own tag.
 */
public final class CardValue {
    private CardValue() { }

    public static boolean available() { return ModList.get().isLoaded("cardbound"); }

    /**
     * Unit cards (any card provider, carriers included), location cards (original items and location carriers: neither is a "unit card" for
     * the providers) and slabs with a card in them.
     */
    public static boolean isCard(ItemStack s) {
        return !s.isEmpty() && (CardProviders.isCard(s) || CardIdentity.isLocation(s) || isSlab(s));
    }

    /** A graded card sealed in a Cardbound slab (the slab item holds the card and its grade). */
    public static boolean isSlab(ItemStack s) { return Slabs.isSlab(s) && !Slabs.card(s).isEmpty(); }

    /** The card to draw / price: the card inside a slab, or the stack itself. */
    public static ItemStack cardOf(ItemStack s) { return isSlab(s) ? Slabs.card(s) : s; }

    /** Dollars one card of this stack is worth: base by rarity x (1 + foil bonus + grade bonus). */
    public static double unitDollars(ItemStack s) {
        ItemStack card = cardOf(s);
        int grade = isSlab(s) ? Slabs.grade(s) : CardMeta.grade(card);     // a slab's own grade, else the card's
        double base = basePrice(card.getRarity());
        return base * (1.0 + foilBonus(CardMeta.foil(card)) + gradeBonus(grade));
    }

    /** Spurs paid for ONE card of this stack (the stack is paid unitPrice * count). */
    public static long unitPrice(ItemStack s) {
        return Math.max(0L, Math.round(unitDollars(s) * CardSellerConfig.SPURS_PER_DOLLAR.get()));
    }

    private static double foilBonus(int foil) {
        return switch (foil) {
            case 1 -> CardSellerConfig.FOIL_1.get();
            case 2 -> CardSellerConfig.FOIL_2.get();
            case 3 -> CardSellerConfig.FOIL_3.get();
            default -> 0.0;
        };
    }

    /** grade: 0 none, 1 copper, 2 gold, 3 diamond, 4 netherite */
    private static double gradeBonus(int grade) {
        return switch (grade) {
            case 1 -> CardSellerConfig.GRADE_COPPER.get();
            case 2 -> CardSellerConfig.GRADE_GOLD.get();
            case 3 -> CardSellerConfig.GRADE_DIAMOND.get();
            case 4 -> CardSellerConfig.GRADE_NETHERITE.get();
            default -> 0.0;
        };
    }

    private static double basePrice(Rarity r) {
        return switch (r) {
            case COMMON -> CardSellerConfig.PRICE_COMMON.get();
            case UNCOMMON -> CardSellerConfig.PRICE_UNCOMMON.get();
            case RARE -> CardSellerConfig.PRICE_RARE.get();
            case EPIC -> CardSellerConfig.PRICE_EPIC.get();
        };
    }
}
