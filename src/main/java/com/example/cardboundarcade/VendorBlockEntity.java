package com.example.cardboundarcade;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** All three vending machines (cards, booster packs, items). Lives in the LOWER block: the 3 x 3 stock, the set lock and the item that is on its way out. */
public class VendorBlockEntity extends BlockEntity {
    public final VendorShelf shelf = new VendorShelf();
    private String lockedSet = "";
    private ItemStack pending = ItemStack.EMPTY;     // bought, still falling
    private long readyAt;                            // game time at which it comes out of the tray
    private String buyer = "";
    /** Items that have come out and wait in the chute until a player right-clicks the chute (or sneak-right-clicks the machine). */
    public static final int TRAY_MAX = 10;     // you can keep buying without collecting; they pile up in the chute until it holds this many
    private final List<ItemStack> tray = new ArrayList<>();

    public VendorBlockEntity(BlockPos pos, BlockState state) {
        super(Arcade.VENDOR_BE.get(), pos, state);
        if (isItem()) shelf.setPricer(ItemPool::priceOf);          // the Item Vending Machine prices each slot (saved + synced)
    }

    public VendorBlock.Kind kind() { return getBlockState().getBlock() instanceof VendorBlock v ? v.kind() : VendorBlock.Kind.CARD; }
    public boolean isBooster() { return kind() == VendorBlock.Kind.BOOSTER; }
    public boolean isItem() { return kind() == VendorBlock.Kind.ITEM; }

    public String lockedSet() { return lockedSet; }
    public boolean busy() { return !pending.isEmpty(); }
    public long readyAt() { return readyAt; }
    public String buyer() { return buyer; }
    public ItemStack pending() { return pending; }

    /** A new item from the pool: a card for the card machine, a booster pack for the booster machine. */
    public ItemStack fromPool() {
        if (level == null) return ItemStack.EMPTY;
        if (isItem()) return ItemPool.random(level.random, shelf.stockView());
        if (isBooster()) return CardboundPool.randomPack(level.random, lockedSet, Set.of());
        List<? extends Integer> w = VendorConfig.CARD_WEIGHTS.get();
        int[] weights = new int[4];
        for (int i = 0; i < 4; i++) weights[i] = i < w.size() ? w.get(i) : 1;
        return CardboundPool.randomCard(level.random, lockedSet, Set.of(), weights,
                VendorConfig.LOCATION_CHANCE.get(), VendorConfig.FOIL_CHANCE.get(), VendorConfig.GRADE_CHANCE.get());
    }

    public void ensureStocked() {
        if (shelf.isEmpty()) { shelf.fill(this::fromPool); sync(); }
    }

    public void lock(String set) {
        lockedSet = set == null ? "" : set;
        shelf.restock(this::fromPool);
        sync();
    }

    public void startDispense(ItemStack out, long readyAtGameTime, String buyerName) {
        pending = out;
        readyAt = readyAtGameTime;
        buyer = buyerName;
        sync();
    }

    public List<ItemStack> tray() { return tray; }
    public boolean trayFull() { return tray.size() >= TRAY_MAX; }

    /** The bought item has reached the tray. */
    public void addToTray(ItemStack s) {
        if (s.isEmpty()) return;
        tray.add(s);
        sync();
    }

    /** A player collects everything in the tray. */
    public List<ItemStack> takeTray() {
        List<ItemStack> out = new ArrayList<>(tray);
        tray.clear();
        sync();
        return out;
    }

    /** The machine is broken: whatever is in the tray (or still falling) is thrown out. */
    public void dropContents(Level lvl, BlockPos pos) {
        List<ItemStack> all = new ArrayList<>(tray);
        if (!pending.isEmpty()) all.add(pending);
        tray.clear();
        pending = ItemStack.EMPTY;
        for (ItemStack st : all) {
            lvl.addFreshEntity(new ItemEntity(lvl, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, st));
        }
    }

    public ItemStack takePending() {
        ItemStack out = pending;
        pending = ItemStack.EMPTY;
        sync();
        return out;
    }

    public void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel sl) {
            ensureStocked();
            if (!pending.isEmpty()) sl.scheduleTick(worldPosition, getBlockState().getBlock(), 20);   // finish a purchase interrupted by a reload
        }
    }

    /** The items on the upper shelves are drawn above this block. */
    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition, worldPosition.offset(1, 2, 1));
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        shelf.save(tag);
        tag.putString("LockedSet", lockedSet);
        tag.putLong("ReadyAt", readyAt);
        tag.putString("Buyer", buyer);
        if (!pending.isEmpty()) tag.put("Pending", pending.save(new CompoundTag()));
        ListTag t = new ListTag();
        for (ItemStack st : tray) t.add(st.save(new CompoundTag()));
        tag.put("Tray", t);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        shelf.load(tag);
        lockedSet = tag.getString("LockedSet");
        readyAt = tag.getLong("ReadyAt");
        buyer = tag.getString("Buyer");
        tray.clear();
        ListTag t = tag.getList("Tray", Tag.TAG_COMPOUND);
        for (int i = 0; i < t.size(); i++) {
            ItemStack st = ItemStack.of(t.getCompound(i));
            if (!st.isEmpty()) tray.add(st);
        }
        pending = tag.contains("Pending") ? ItemStack.of(tag.getCompound("Pending")) : ItemStack.EMPTY;
    }

    @Override
    public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
