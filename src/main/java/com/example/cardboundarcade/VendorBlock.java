package com.example.cardboundarcade;

import com.cardbound.card.CardIdentity;
import com.cardbound.card.CardProviders;
import com.cardbound.carddef.CardItem;
import com.cardbound.sets.BoosterPackItem;
import com.cardbound.sets.DataBoosterItem;
import com.cardbound.sets.LocationCardItem;
import com.cardbound.sets.MysteryBoosterItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import javax.annotation.Nullable;

/**
 * The Card Vending Machine and the Booster Pack Vending Machine: 2 blocks tall, the block entity is in the lower half.
 *  - right-click with Arcade Tokens: pay the cost, a random item from the shelves drops into the tray, its slot is refilled;
 *    it lies in the chute (you can keep buying, they pile up) until a player right-clicks the chute to take everything
 *  - right-click holding a card / booster pack: lock the machine to that set (stock is replaced)
 *  - sneak + right-click with an empty hand: unlock (every set)
 * Costs: {@link VendorConfig}. The pools: {@link CardboundPool}.
 */
public class VendorBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final net.minecraft.world.level.block.state.properties.EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    /** Only here because the blockstate files list it; the models do not change with it. */
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    /** What the machine sells: random cards, random booster packs, or items the buyer picks (in zip-lock bags). */
    public enum Kind { CARD, BOOSTER, ITEM }

    private final Kind kind;
    private final boolean booster;

    public static VendorBlock create(boolean booster) { return create(booster ? Kind.BOOSTER : Kind.CARD); }

    public static VendorBlock create(Kind kind) {
        return new VendorBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_GRAY).strength(3.0f).sound(SoundType.METAL).noOcclusion(), kind);
    }

    public VendorBlock(Properties props, Kind kind) {
        super(props);
        this.kind = kind;
        this.booster = kind == Kind.BOOSTER;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
                .setValue(HALF, DoubleBlockHalf.LOWER).setValue(ACTIVE, false));
    }

    public boolean booster() { return booster; }
    public Kind kind() { return kind; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, HALF, ACTIVE); }

    // ---------------------------------------------------------------- two blocks tall

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos pos = ctx.getClickedPos();
        Level level = ctx.getLevel();
        if (pos.getY() >= level.getMaxBuildHeight() - 1 || !level.getBlockState(pos.above()).canBeReplaced(ctx)) return null;
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite()).setValue(HALF, DoubleBlockHalf.LOWER);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), 3);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        DoubleBlockHalf half = state.getValue(HALF);
        if (dir.getAxis() == Direction.Axis.Y && (half == DoubleBlockHalf.LOWER) == (dir == Direction.UP)) {
            return neighbor.is(this) && neighbor.getValue(HALF) != half ? state : Blocks.AIR.defaultBlockState();
        }
        return state;
    }

    @Override
    public boolean canSurvive(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos) {
        if (state.getValue(HALF) == DoubleBlockHalf.LOWER) return true;
        BlockState below = level.getBlockState(pos.below());
        return below.is(this) && below.getValue(HALF) == DoubleBlockHalf.LOWER;
    }

    /** Creative mode: breaking the top must not drop the machine (the loot table only drops from the lower half). */
    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockPos below = pos.below();
            BlockState bs = level.getBlockState(below);
            if (bs.is(state.getBlock()) && bs.getValue(HALF) == DoubleBlockHalf.LOWER) {
                level.setBlock(below, bs.getFluidState().is(Fluids.WATER) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), 35);
                level.levelEvent(player, 2001, below, Block.getId(bs));
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new VendorBlockEntity(pos, state) : null;
    }

    // ---------------------------------------------------------------- using it

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl))
            return InteractionResult.PASS;
        BlockPos lowerPos = state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
        if (!(sl.getBlockEntity(lowerPos) instanceof VendorBlockEntity be)) return InteractionResult.PASS;
        be.ensureStocked();

        // ---- take what is in the chute: right-click the chute itself (the opening at the bottom). Anywhere else a right-click buys,
        //      so you can keep buying and the items pile up in the chute until you collect them.
        boolean atChute = hit.getDirection() == state.getValue(FACING) && hit.getBlockPos().equals(lowerPos)
                && VendorShelf.chuteAt(state.getValue(FACING), lowerPos, hit.getLocation());
        if (!be.tray().isEmpty() && atChute) {
            for (ItemStack s : be.takeTray()) {
                if (!sp.getInventory().add(s)) sp.drop(s, false);
            }
            sl.playSound(null, lowerPos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6f, 1.1f);
            return InteractionResult.CONSUME;
        }

        ItemStack held = sp.getMainHandItem();

        // ---- lock / unlock
        if (kind != Kind.ITEM && sp.isShiftKeyDown() && held.isEmpty()) {
            be.lock("");
            sp.displayClientMessage(Component.translatable(booster ? "cardbound_arcade.vendor.unlocked_packs" : "cardbound_arcade.vendor.unlocked"), true);
            sl.playSound(null, lowerPos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 1f, 1f);
            return InteractionResult.CONSUME;
        }
        String set = lockKey(held);
        if (set != null) {
            be.lock(set);
            sp.displayClientMessage(Component.translatable("cardbound_arcade.vendor.locked", set), true);
            sl.playSound(null, lowerPos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 1f, 1.2f);
            return InteractionResult.CONSUME;
        }

        // ---- buy
        if (be.busy()) {
            sp.displayClientMessage(Component.translatable(kind == Kind.ITEM ? "cardbound_arcade.vendor.busy_item" : "cardbound_arcade.vendor.busy"), true);
            return InteractionResult.CONSUME;
        }
        if (be.trayFull()) {
            sp.displayClientMessage(Component.translatable("cardbound_arcade.vendor.tray_full"), true);
            return InteractionResult.CONSUME;
        }
        int slot = -1;
        ItemStack want = ItemStack.EMPTY;
        int cost;
        if (kind == Kind.ITEM) {
            // the buyer clicks the item they want on the shelves
            Direction facing = state.getValue(FACING);
            slot = hit.getDirection() == facing ? VendorShelf.slotAt(facing, lowerPos, hit.getLocation()) : -1;
            if (slot < 0) {
                sp.displayClientMessage(Component.translatable("cardbound_arcade.vendor.pick_item"), true);
                return InteractionResult.CONSUME;
            }
            want = be.shelf.get(slot).copy();
            if (want.isEmpty()) {
                sp.displayClientMessage(Component.translatable("cardbound_arcade.vendor.empty_slot"), true);
                return InteractionResult.CONSUME;
            }
            cost = Math.max(1, be.shelf.price(slot));
        } else {
            cost = booster ? VendorConfig.PACK_COST.get() : VendorConfig.CARD_COST.get();
        }
        if (countTokens(sp.getInventory()) < cost) {
            if (kind == Kind.ITEM) {
                sp.displayClientMessage(Component.translatable("cardbound_arcade.vendor.item_price", want.getHoverName(), want.getCount(), cost,
                        Arcade.TOKEN.get().getDescription()), true);
            } else {
                sp.displayClientMessage(Component.translatable("cardbound_arcade.need_cost", cost, Arcade.TOKEN.get().getDescription()), true);
            }
            sl.playSound(null, lowerPos, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1f, 1f);
            return InteractionResult.CONSUME;
        }
        ItemStack out;
        if (kind == Kind.ITEM) {
            out = be.shelf.takeSlot(slot, sl.getGameTime(), be::fromPool);
        } else {
            out = be.shelf.take(sl.random, sl.getGameTime(), be::fromPool);
            if (out.isEmpty()) out = be.fromPool();                            // nothing stocked
        }
        if (out.isEmpty()) {
            sp.displayClientMessage(Component.translatable(kind == Kind.ITEM ? "cardbound_arcade.vendor.no_items"
                    : booster ? "cardbound_arcade.vendor.no_packs" : "cardbound_arcade.vendor.no_cards"), true);
            return InteractionResult.CONSUME;
        }
        takeTokens(sp.getInventory(), cost);

        long delay = be.shelf.fallSlot() >= 0 ? VendorShelf.fallTicks(be.shelf.fallSlot()) : 10;
        be.startDispense(out, sl.getGameTime() + delay, sp.getGameProfile().getName());
        sl.scheduleTick(lowerPos, this, (int) delay);
        sl.playSound(null, lowerPos, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 1f, 1f);
        return InteractionResult.CONSUME;
    }

    /** The set a held item locks the machine to, or null if the item does not lock this machine. */
    @Nullable
    private String lockKey(ItemStack held) {
        if (held.isEmpty() || kind == Kind.ITEM) return null;
        if (booster) {
            if (held.getItem() instanceof MysteryBoosterItem) return null;                     // no set of its own: does not lock
            if (held.getItem() instanceof DataBoosterItem) {                                   // the generic booster: its set is in its PackSet tag
                String set = held.hasTag() ? held.getTag().getString(DataBoosterItem.SET_TAG) : "";
                return set.isEmpty() ? null : set;
            }
            return held.getItem() instanceof BoosterPackItem p && !p.set().isEmpty() ? p.set() : null;
        }
        if (held.getItem() instanceof LocationCardItem l) return l.def().set();
        if (CardIdentity.isLocation(held) && CardItem.definition(held) != null) {              // a location carrier (CardId tag)
            String set = CardItem.definition(held).set();
            return set.isEmpty() ? null : set;
        }
        if (CardProviders.isCard(held)) {
            String key = CardProviders.setKey(held);
            return key.isEmpty() ? null : key;
        }
        return null;
    }

    private static int countTokens(Inventory inv) {
        int n = 0;
        for (ItemStack s : inv.items) if (s.getItem() == Arcade.TOKEN.get()) n += s.getCount();
        return n;
    }

    private static void takeTokens(Inventory inv, int amount) {
        for (ItemStack s : inv.items) {
            if (amount <= 0) break;
            if (s.getItem() != Arcade.TOKEN.get()) continue;
            int k = Math.min(amount, s.getCount());
            s.shrink(k);
            amount -= k;
        }
        inv.setChanged();
    }

    // ---------------------------------------------------------------- the drop reaches the tray

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(HALF) != DoubleBlockHalf.LOWER || !(level.getBlockEntity(pos) instanceof VendorBlockEntity be) || !be.busy()) return;
        long now = level.getGameTime();
        if (now < be.readyAt()) {
            level.scheduleTick(pos, this, (int) Math.max(1, be.readyAt() - now));
            return;
        }
        String buyer = be.buyer();
        ItemStack out = be.takePending();
        be.addToTray(out);                                                      // waits in the tray, right-click to take it
        level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 1f, 0.8f);
        if (kind == Kind.CARD && out.getRarity() == Rarity.EPIC && level.getServer() != null) {
            level.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("cardbound_arcade.vendor.announce", buyer), false);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && state.getValue(HALF) == DoubleBlockHalf.LOWER
                && level.getBlockEntity(pos) instanceof VendorBlockEntity be) {
            be.dropContents(level, pos);
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
