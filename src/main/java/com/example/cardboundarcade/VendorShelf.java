package com.example.cardboundarcade;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * The visible stock of a card / booster vending machine: 3 x 3 real items behind the glass.
 * What you can pull from the machine IS what is on the shelves:
 *   - a purchase takes a random stocked slot, that item falls and is what you receive,
 *   - the emptied slot is immediately refilled with a fresh item from the pool.
 *
 * Server side owns the stock; the client only reads it (via the block entity's update tag) and animates.
 * The pool is a Supplier so the machine keeps using its existing logic (rarity weights, foil / grade chance,
 * set lock, excluded sets / excluded packs).
 */
public class VendorShelf {
    public static final int COLS = 3, ROWS = 3, SLOTS = COLS * ROWS;

    /** Slot centres in model pixels (model front = north). Slot 0 = top-left as seen from the front, row-major. */
    public static final float[] SLOT_X = {12.3f, 9.8f, 7.3f};          // viewer-left -> viewer-right
    public static final float[] SLOT_Y = {22.1f, 17.4f, 12.7f};        // top shelf -> bottom shelf
    public static final float SLOT_Z = 1.9f;
    public static final float FALL_Z = 1.45f;                          // just behind the glass, in front of the shelf edge
    public static final float GRAVITY = 0.9f;                          // pixels per tick^2
    public static final int TIP_TICKS = 3;                             // item tips forward off the shelf first
    public static final int APPEAR_DELAY = 4;                          // ticks after the fall before the new item shows up
    public static final int APPEAR_TICKS = 8;

    private final NonNullList<ItemStack> stock = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    /** Token price of each slot (only the Item Vending Machine uses it; synced to the client). */
    private final int[] price = new int[SLOTS];
    private ToIntFunction<ItemStack> pricer;
    private int fallSlot = -1;
    private ItemStack fallItem = ItemStack.EMPTY;
    private long fallStart = -100000L;

    public static float slotX(int slot) { return SLOT_X[slot % COLS]; }

    /** Makes the shelf price every item it stocks (server side; the price is saved and synced with the slot). */
    public void setPricer(ToIntFunction<ItemStack> p) { pricer = p; }

    private void put(int slot, ItemStack s) {
        stock.set(slot, s);
        price[slot] = pricer != null && !s.isEmpty() ? pricer.applyAsInt(s) : 0;
    }

    /**
     * Which of the 9 slots the world position {@code hit} (a click or the crosshair) points at on the FRONT of the machine,
     * or -1 when it is not on a slot. Inverse of the renderer's placement (rotation by the blockstate y, then the full-block fit, VendorShelfRenderer.WIDE_X_SCALE).
     */
    public static int slotAt(Direction facing, BlockPos lowerPos, Vec3 hit) {
        double dx = hit.x - lowerPos.getX() - 0.5, dz = hit.z - lowerPos.getZ() - 0.5;
        double th = Math.toRadians((facing.toYRot() + 180f) % 360f);
        double vx = dx * Math.cos(th) + dz * Math.sin(th);
        double vz = -dx * Math.sin(th) + dz * Math.cos(th);
        double realX = 8 + vx * 16, realZ = 8 + vz * 16, y = (hit.y - lowerPos.getY()) * 16;
        if (realZ > 3.0) return -1;                                        // not the front face
        double px = 8 + (realX - 8) / VendorShelfRenderer.WIDE_X_SCALE;                    // back to the unsqueezed pixels the slots are written in
        int col = -1, row = -1;
        for (int c = 0; c < COLS; c++) if (Math.abs(px - SLOT_X[c]) <= 1.25) col = c;
        for (int r = 0; r < ROWS; r++) if (Math.abs(y - SLOT_Y[r]) <= 2.35) row = r;
        return col < 0 || row < 0 ? -1 : row * COLS + col;
    }
    /** True when {@code hit} is on the front of the lower block at the output chute (the opening x 5.44..13.33 plus its frame, y 2.4..7.4). */
    public static boolean chuteAt(Direction facing, BlockPos lowerPos, Vec3 hit) {
        double dx = hit.x - lowerPos.getX() - 0.5, dz = hit.z - lowerPos.getZ() - 0.5;
        double th = Math.toRadians((facing.toYRot() + 180f) % 360f);
        double vx = dx * Math.cos(th) + dz * Math.sin(th);
        double vz = -dx * Math.sin(th) + dz * Math.cos(th);
        double realX = 8 + vx * 16, realZ = 8 + vz * 16, y = (hit.y - lowerPos.getY()) * 16;
        return realZ <= 3.0 && realX >= 4.3 && realX <= 14.5 && y >= 2.3 && y <= 7.5;
    }

    public static float slotY(int slot) { return SLOT_Y[slot / COLS]; }

    /** How many ticks the drop takes for this slot (the item is out of sight behind the front panel after that). */
    public static int fallTicks(int slot) {
        float dist = Math.max(1f, slotY(slot) - 8f);
        return TIP_TICKS + (int) Math.ceil(Math.sqrt(2f * dist / GRAVITY)) + 1;
    }

    // ---------------------------------------------------------------- server side

    public boolean isEmpty() {
        for (ItemStack s : stock) if (!s.isEmpty()) return false;
        return true;
    }

    /** Fills every empty slot from the pool. Returns true if anything changed. */
    public boolean fill(Supplier<ItemStack> pool) {
        boolean changed = false;
        for (int i = 0; i < SLOTS; i++) {
            if (!stock.get(i).isEmpty()) continue;
            ItemStack s = pool.get();
            if (s != null && !s.isEmpty()) { put(i, s.copy()); changed = true; }
        }
        return changed;
    }

    /** Throws the whole stock away and restocks (use when the set lock changes). No fall animation. */
    public void restock(Supplier<ItemStack> pool) {
        for (int i = 0; i < SLOTS; i++) put(i, ItemStack.EMPTY);
        fallSlot = -1;
        fallItem = ItemStack.EMPTY;
        fill(pool);
    }

    /**
     * A purchase: picks a random stocked slot, returns a copy of its item (what the buyer gets), starts the
     * fall animation and puts a fresh item from the pool in that slot.
     * Returns ItemStack.EMPTY when nothing is in stock (caller should fall back to its old direct pick).
     */
    public ItemStack take(RandomSource rnd, long gameTime, Supplier<ItemStack> pool) {
        List<Integer> filled = new ArrayList<>();
        for (int i = 0; i < SLOTS; i++) if (!stock.get(i).isEmpty()) filled.add(i);
        if (filled.isEmpty()) return ItemStack.EMPTY;

        return takeSlot(filled.get(rnd.nextInt(filled.size())), gameTime, pool);
    }

    /** A purchase of one chosen slot (Item Vending Machine): same as {@link #take}, but the buyer picks the slot. EMPTY if it is empty. */
    public ItemStack takeSlot(int slot, long gameTime, Supplier<ItemStack> pool) {
        if (slot < 0 || slot >= SLOTS || stock.get(slot).isEmpty()) return ItemStack.EMPTY;
        ItemStack out = stock.get(slot).copy();

        fallSlot = slot;
        fallItem = out.copy();
        fallStart = gameTime;

        ItemStack fresh = pool.get();
        put(slot, fresh == null ? ItemStack.EMPTY : fresh.copy());
        return out;
    }

    public int price(int slot) { return price[slot]; }
    public List<ItemStack> stockView() { return stock; }

    // ---------------------------------------------------------------- read by the renderer

    public ItemStack get(int slot) { return stock.get(slot); }
    public int fallSlot() { return fallSlot; }
    public ItemStack fallItem() { return fallItem; }
    public long fallStart() { return fallStart; }

    // ---------------------------------------------------------------- persistence + sync

    public void save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (int i = 0; i < SLOTS; i++) {
            if (stock.get(i).isEmpty()) continue;
            CompoundTag c = new CompoundTag();
            c.putByte("Slot", (byte) i);
            stock.get(i).save(c);
            c.putInt("Price", price[i]);
            list.add(c);
        }
        tag.put("Shelf", list);
        tag.putInt("FallSlot", fallSlot);
        tag.putLong("FallStart", fallStart);
        if (!fallItem.isEmpty()) tag.put("FallItem", fallItem.save(new CompoundTag()));
    }

    public void load(CompoundTag tag) {
        for (int i = 0; i < SLOTS; i++) { stock.set(i, ItemStack.EMPTY); price[i] = 0; }
        ListTag list = tag.getList("Shelf", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            int slot = c.getByte("Slot");
            if (slot >= 0 && slot < SLOTS) { stock.set(slot, ItemStack.of(c)); price[slot] = c.getInt("Price"); }
        }
        fallSlot = tag.contains("FallSlot") ? tag.getInt("FallSlot") : -1;
        fallStart = tag.contains("FallStart") ? tag.getLong("FallStart") : -100000L;
        fallItem = tag.contains("FallItem") ? ItemStack.of(tag.getCompound("FallItem")) : ItemStack.EMPTY;
    }
}
