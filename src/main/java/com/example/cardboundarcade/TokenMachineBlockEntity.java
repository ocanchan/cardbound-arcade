package com.example.cardboundarcade;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** No data of its own: it exists so the price screen can be drawn by a renderer. */
public class TokenMachineBlockEntity extends BlockEntity {
    public TokenMachineBlockEntity(BlockPos pos, BlockState state) {
        super(Arcade.TOKEN_MACHINE_BE.get(), pos, state);
    }
}
