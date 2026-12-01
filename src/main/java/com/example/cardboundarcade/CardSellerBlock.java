package com.example.cardboundarcade;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Card Selling Station: pays Create: Numismatics coins for Cardbound cards.
 *  - right-click holding a card / slab = puts it on top of the station and shows what it is worth (the display stays)
 *  - right-click again (any hand)      = sells it
 *  - sneak + right-click when a card lies on top = takes it back
 *  - sneak + right-click with nothing on top     = sell every card in your inventory
 * Prices come from {@link CardValue}. Payment is handed over as coins (largest denominations first).
 */
public class CardSellerBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public static CardSellerBlock create() {
        return new CardSellerBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_GRAY).strength(3.0f).sound(SoundType.METAL).noOcclusion());
    }

    public CardSellerBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    /** How long the paid amount stays on the display before it falls back to 0 (ticks). */
    private static final int DISPLAY_TICKS = 100;

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new CardSellerBlockEntity(pos, state); }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof CardSellerBlockEntity be
                && be.shown() != 0 && level.getGameTime() >= be.clearAt()) be.clear();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl))
            return InteractionResult.PASS;

        if (!CardValue.available()) {
            sp.displayClientMessage(Component.translatable("cardbound_arcade.seller.no_cardbound"), true);
            return InteractionResult.CONSUME;
        }
        Map<Item, Integer> coins = ArcadeConfig.coinValues();
        if (coins.isEmpty()) {
            sp.displayClientMessage(Component.translatable("cardbound_arcade.token.no_money"), false);
            return InteractionResult.CONSUME;
        }

        Inventory inv = sp.getInventory();
        CardSellerBlockEntity sbe = sl.getBlockEntity(pos) instanceof CardSellerBlockEntity b ? b : null;

        // ---- a card already lies on top: sneak takes it back, any other right-click sells it
        if (sbe != null && !sbe.staged().isEmpty()) {
            if (sp.isShiftKeyDown()) {
                give(sp, sbe.takeStaged());
                sp.displayClientMessage(Component.translatable("cardbound_arcade.seller.taken_back"), true);
                sl.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6f, 1.1f);
                return InteractionResult.CONSUME;
            }
            ItemStack st = sbe.takeStaged();
            long worth = CardValue.unitPrice(st) * st.getCount();
            int count = st.getCount();
            ItemStack shown = CardValue.cardOf(st).copy();           // a graded slab slides in as the card inside it
            shown.setCount(1);
            payOut(sp, worth, coins);
            sbe.show(worth, sl.getGameTime() + DISPLAY_TICKS, List.of(shown), sl.getGameTime());   // display = exactly what was paid out
            sl.scheduleTick(pos, this, DISPLAY_TICKS);
            sp.displayClientMessage(Component.translatable("cardbound_arcade.seller.sold", count, worth), true);
            sl.playSound(null, pos, CardboundArcade.CASH_REGISTER.get(), SoundSource.BLOCKS, 1f, 1f);
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0.02);
            return InteractionResult.CONSUME;
        }

        // ---- first right-click with a card / slab in hand: put it on top and show what it is worth
        ItemStack held = sp.getMainHandItem();
        if (!sp.isShiftKeyDown() && sbe != null && CardValue.isCard(held)) {
            long worth = CardValue.unitPrice(held) * held.getCount();
            if (worth <= 0) {
                sp.displayClientMessage(Component.translatable("cardbound_arcade.seller.hint"), true);
                sl.playSound(null, pos, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1f, 1f);
                return InteractionResult.CONSUME;
            }
            int count = held.getCount();
            sbe.stage(held.copy(), worth);
            inv.setItem(inv.selected, ItemStack.EMPTY);
            inv.setChanged();
            sp.displayClientMessage(Component.translatable("cardbound_arcade.seller.worth", count, worth), true);
            sl.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 1f, 1.1f);
            return InteractionResult.CONSUME;
        }

        // ---- sneak + right-click with nothing on top: sell every card in the inventory at once
        List<Integer> slots = new ArrayList<>();
        if (sp.isShiftKeyDown()) {
            for (int i = 0; i < inv.items.size(); i++) if (CardValue.isCard(inv.getItem(i))) slots.add(i);
        }

        long total = 0;
        int cards = 0;
        List<ItemStack> sliding = new ArrayList<>();
        for (int i : slots) {
            ItemStack s = inv.getItem(i);
            total += CardValue.unitPrice(s) * s.getCount();
            cards += s.getCount();
            if (sliding.size() < CardSellerBlockEntity.MAX_SHOWN) {
                ItemStack shown = CardValue.cardOf(s).copy();       // a graded slab slides in as the card inside it
                shown.setCount(1);
                sliding.add(shown);
            }
        }

        if (slots.isEmpty() || total <= 0) {
            sp.displayClientMessage(Component.translatable(sp.isShiftKeyDown() ? "cardbound_arcade.seller.none" : "cardbound_arcade.seller.hint"), true);
            sl.playSound(null, pos, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1f, 1f);
            return InteractionResult.CONSUME;
        }

        for (int i : slots) inv.setItem(i, ItemStack.EMPTY);
        inv.setChanged();
        payOut(sp, total, coins);
        if (sl.getBlockEntity(pos) instanceof CardSellerBlockEntity be) {
            be.show(total, sl.getGameTime() + DISPLAY_TICKS, sliding, sl.getGameTime());       // display = exactly what was paid out
            sl.scheduleTick(pos, this, DISPLAY_TICKS);
        }

        sp.displayClientMessage(Component.translatable("cardbound_arcade.seller.sold", cards, total), true);
        sl.playSound(null, pos, CardboundArcade.CASH_REGISTER.get(), SoundSource.BLOCKS, 1f, 1f);
        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0.02);
        return InteractionResult.CONSUME;
    }

    /** Breaking the station gives back a card that lies on top of it. */
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof CardSellerBlockEntity be
                && !be.staged().isEmpty()) {
            Block.popResource(level, pos, be.takeStagedQuiet());
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    /** Hands out {@code spurs} as coins, biggest denominations first. */
    private static void payOut(ServerPlayer sp, long spurs, Map<Item, Integer> coins) {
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

    private static void give(ServerPlayer sp, ItemStack stack) {
        if (!sp.getInventory().add(stack)) sp.drop(stack, false);
    }
}
