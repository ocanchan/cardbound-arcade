package com.example.cardboundarcade;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/** Holds the number shown on the station's display: 0 when idle, the amount paid after a sale. */
public class CardSellerBlockEntity extends BlockEntity {
    private long shown;     // spurs currently on the display
    private long clearAt;   // game time at which the display goes back to 0
    /** Cards of the last sale (at most MAX_SHOWN, one of each, graded cards as the card inside) that slide into the slot. */
    public static final int MAX_SHOWN = 4;
    private final List<ItemStack> slid = new ArrayList<>();
    private long slidAt = -100000L;     // game time the first card starts sliding
    /** The card (or stack of cards, or graded slab) lying on top of the station, waiting for the second right-click that sells it. */
    private ItemStack staged = ItemStack.EMPTY;

    public CardSellerBlockEntity(BlockPos pos, BlockState state) {
        super(CardSeller.BE.get(), pos, state);
    }

    public long shown() { return shown; }
    public long clearAt() { return clearAt; }

    public ItemStack staged() { return staged; }

    /** Puts a card on top of the station and shows what it is worth. The display stays until it is sold or taken back. */
    public void stage(ItemStack stack, long worth) {
        staged = stack;
        shown = worth;
        clearAt = Long.MAX_VALUE;
        slid.clear();
        slidAt = -100000L;
        sync();
    }

    /** Takes the staged card off the station (sold or taken back). The display goes back to 0. */
    public ItemStack takeStaged() {
        ItemStack out = staged;
        staged = ItemStack.EMPTY;
        shown = 0;
        clearAt = 0;
        sync();
        return out;
    }

    /** Same, without syncing: used when the block is being broken. */
    public ItemStack takeStagedQuiet() {
        ItemStack out = staged;
        staged = ItemStack.EMPTY;
        return out;
    }

    public List<ItemStack> slid() { return slid; }
    public long slidAt() { return slidAt; }

    public void show(long amount, long clearAtGameTime, List<ItemStack> cards, long startGameTime) {
        shown = amount;
        clearAt = clearAtGameTime;
        slid.clear();
        for (ItemStack c : cards) if (slid.size() < MAX_SHOWN) slid.add(c);
        slidAt = startGameTime;
        sync();
    }

    public void clear() {
        shown = 0;
        clearAt = 0;
        sync();
    }

    private void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("Shown", shown);
        tag.putLong("ClearAt", clearAt);
        tag.putLong("SlidAt", slidAt);
        ListTag list = new ListTag();
        for (ItemStack c : slid) list.add(c.save(new CompoundTag()));
        tag.put("Slid", list);
        if (!staged.isEmpty()) tag.put("Staged", staged.save(new CompoundTag()));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        shown = tag.getLong("Shown");
        clearAt = tag.getLong("ClearAt");
        slidAt = tag.contains("SlidAt") ? tag.getLong("SlidAt") : -100000L;
        staged = tag.contains("Staged") ? ItemStack.of(tag.getCompound("Staged")) : ItemStack.EMPTY;
        slid.clear();
        ListTag list = tag.getList("Slid", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) slid.add(ItemStack.of(list.getCompound(i)));
    }

    @Override
    public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
