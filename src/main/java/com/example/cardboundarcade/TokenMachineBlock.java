package com.example.cardboundarcade;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Map;

/**
 * Token Machine: right-click = buy 1 Arcade Token, sneak + right-click = buy 8.
 * Paid with the money items of {@link ArcadeConfig#coinValues()} (Create: Numismatics coins by default) from the inventory,
 * smallest coins first, change is handed back. Price: {@link ArcadeConfig#TOKEN_PRICE} spurs (1 token = $1).
 */
public class TokenMachineBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final int BULK = 8;

    public static TokenMachineBlock create() {
        return new TokenMachineBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_GRAY).strength(3.0f).sound(SoundType.METAL).noOcclusion());
    }

    public TokenMachineBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new TokenMachineBlockEntity(pos, state); }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl))
            return InteractionResult.PASS;

        Map<Item, Integer> coins = ArcadeConfig.coinValues();
        if (coins.isEmpty()) {
            sp.displayClientMessage(Component.translatable("cardbound_arcade.token.no_money"), false);
            return InteractionResult.CONSUME;
        }
        int qty = sp.isShiftKeyDown() ? BULK : 1;
        long price = (long) ArcadeConfig.TOKEN_PRICE.get() * qty;
        long have = Money.total(sp.getInventory(), coins);
        if (have < price) {
            sp.displayClientMessage(Component.translatable("cardbound_arcade.token.need", price, have), true);
            sl.playSound(null, pos, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1f, 1f);
            return InteractionResult.CONSUME;
        }
        Money.spend(sp, price, coins);
        Money.give(sp, new ItemStack(Arcade.TOKEN.get(), qty));
        sp.displayClientMessage(Component.translatable("cardbound_arcade.token.bought", qty, price, 0), true);
        sl.playSound(null, pos, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 1f, 1f);
        sl.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 1f, 1.3f);
        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 4, 0.3, 0.2, 0.3, 0.02);
        return InteractionResult.CONSUME;
    }
}
