package com.example.cardboundarcade;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Draws the real items on the shelves of a vending machine and the price on its screen. Client only.
 * The Item Vending Machine's screen shows the price of the item the player is looking at ("--" when none).
 */
public class VendorRenderer implements BlockEntityRenderer<VendorBlockEntity> {
    public VendorRenderer(BlockEntityRendererProvider.Context ctx) { }

    @Override
    public void render(VendorBlockEntity be, float partialTick, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        if (be.getLevel() == null) return;
        Direction facing = be.getBlockState().getValue(VendorBlock.FACING);
        VendorBlock.Kind kind = be.kind();
        boolean booster = kind == VendorBlock.Kind.BOOSTER, items = kind == VendorBlock.Kind.ITEM;
        float scale = items ? VendorShelfRenderer.ITEM_SCALE : booster ? VendorShelfRenderer.PACK_SCALE : VendorShelfRenderer.CARD_SCALE;
        VendorShelfRenderer.draw(be.shelf, facing, be.getLevel(), partialTick, scale, items, booster ? VendorShelfRenderer.PACK_FLIP : 0f, ps, buf, light, overlay);
        VendorShelfRenderer.drawTray(be.tray(), kind, facing, be.getLevel(), ps, buf, light, overlay);

        String text;
        if (items) {
            text = "--";
            int slot = lookedAtSlot(be, facing);
            if (slot >= 0 && !be.shelf.get(slot).isEmpty()) text = "x" + be.shelf.price(slot);
        } else {
            text = "x" + (booster ? VendorConfig.PACK_COST.get() : VendorConfig.CARD_COST.get());
        }
        // price screen: x 1.6..5 (centre 3.3 px from the left edge, i.e. 4.7 px right of the block centre), y 21.6..24.8, z 0.5
        // the models are WIDEN x wider, so the screen sits further out and is wider (offset and width in unsqueezed px)
        float k = VendorShelfRenderer.WIDEN;
        DisplayText.draw(ps, buf, facing, text, 0xA6FFD2, 0.5f, 4.7f * k, 23.2f, 3.0f * k, 1.8f);
    }

    /** The shelf slot under the local player's crosshair when it points at the front of this machine, else -1. */
    private static int lookedAtSlot(VendorBlockEntity be, Direction facing) {
        if (!(Minecraft.getInstance().hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return -1;
        BlockPos lower = be.getBlockPos();
        if (hit.getDirection() != facing || !(hit.getBlockPos().equals(lower) || hit.getBlockPos().equals(lower.above()))) return -1;
        return VendorShelf.slotAt(facing, lower, hit.getLocation());
    }
}
