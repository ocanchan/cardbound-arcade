package com.example.cardboundarcade;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/** Draws the token price (in spurs) on the Token Machine's screen. Client only. */
public class TokenMachineRenderer implements BlockEntityRenderer<TokenMachineBlockEntity> {
    public TokenMachineRenderer(BlockEntityRendererProvider.Context ctx) { }

    @Override
    public void render(TokenMachineBlockEntity be, float partialTick, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        DisplayText.draw(ps, buf, be.getBlockState().getValue(TokenMachineBlock.FACING),
                String.valueOf(ArcadeConfig.TOKEN_PRICE.get()), 0xA6FFD2, 0.8f, 1.3f, 12.45f, 4.6f, 2.2f);
    }
}
