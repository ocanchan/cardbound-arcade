package com.example.cardboundarcade;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Client only. Draws the amount on the monitor of the Card Selling Station and the sold cards sliding into its slot:
 * each card floats in front of the slot, settles on it lying flat, and is pushed in edge first until the machine hides it.
 * The amount stays at 0 until the last card is in.
 */
public class CardSellerRenderer implements BlockEntityRenderer<CardSellerBlockEntity> {
    /** The card slot on the front panel, in model pixels (front = north). */
    private static final float SLOT_X = 8.0f, SLOT_Y = 9.65f, SLOT_FRONT_Z = -0.4f, SLOT_BACK_Z = 5.5f;   // far enough in that the whole card is inside the body (hidden) at the end
    private static final float HOVER_Y = 11.8f, HOVER_Z = -4.0f;
    private static final int GLIDE_TICKS = 8, PUSH_TICKS = 6, STAGGER = 7;
    /** The card item renders about 10 px wide at 0.85 (too big for the slot). 0.5 makes it about 5 x 7.5 px, well inside the 7 px slot. */
    private static final float CARD_SCALE = 0.5f;
    /** The card lying on top (first click): centre of the pad on the station's roof (pad top y 12.9, platform z 1.5..8.5). 0.4 -> about 3 x 4.5 px. */
    private static final float PAD_X = 8.0f, PAD_Y = 12.97f, PAD_Z = 5.0f, STAGED_SCALE = 0.4f;
    private static final float FLAT = -78f;                  // nearly lying down, so the art is still visible from the front

    public CardSellerRenderer(BlockEntityRendererProvider.Context ctx) { }

    @Override
    public void render(CardSellerBlockEntity be, float partialTick, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        if (be.getLevel() == null) return;
        Direction facing = be.getBlockState().getValue(CardSellerBlock.FACING);
        float now = be.getLevel().getGameTime() + partialTick;

        List<ItemStack> cards = be.slid();
        int n = cards.size();
        float since = now - be.slidAt();
        float animEnd = n == 0 ? 0f : (n - 1) * STAGGER + GLIDE_TICKS + PUSH_TICKS;
        boolean animating = n > 0 && since >= 0f && since < animEnd;

        long shown = animating ? 0 : be.shown();
        int color = shown == 0 ? 0x2FA36A : 0xA6FFD2;        // dim idle zero, bright amount
        // monitor face: z = 8.8, a tiny coin icon on its left, number centred in the right ~7 px
        DisplayText.draw(ps, buf, facing, Long.toString(shown), color, 8.8f, 0.9f, 13.85f, 7.0f, 1.8f);

        // the card waiting on top of the station (first click), lying flat on the pad; a stack shows up to 3 cards
        if (!animating && !be.staged().isEmpty()) {
            ItemStack card = CardValue.cardOf(be.staged());
            int shownCards = Math.min(3, be.staged().getCount());
            for (int i = 0; i < shownCards; i++) {
                VendorShelfRenderer.item(card, facing, be.getLevel(), ps, buf, light, overlay,
                        PAD_X, PAD_Y + i * 0.2f, PAD_Z, STAGED_SCALE, -90f, 0f, i * 7f);
            }
        }

        if (!animating) return;
        for (int i = 0; i < n; i++) {
            float t = since - i * STAGGER;
            if (t < 0f || t >= GLIDE_TICKS + PUSH_TICKS) continue;
            float y, z;
            if (t < GLIDE_TICKS) {                           // floats down onto the slot, easing out
                float k = 1f - (float) Math.pow(1f - t / GLIDE_TICKS, 2);
                y = HOVER_Y + (SLOT_Y - HOVER_Y) * k;
                z = HOVER_Z + (SLOT_FRONT_Z - HOVER_Z) * k;
            } else {                                         // pushed in, straight
                float k = (t - GLIDE_TICKS) / PUSH_TICKS;
                y = SLOT_Y;
                z = SLOT_FRONT_Z + (SLOT_BACK_Z - SLOT_FRONT_Z) * k;
            }
            VendorShelfRenderer.item(cards.get(i), facing, be.getLevel(), ps, buf, light, overlay,
                    SLOT_X, y, z, CARD_SCALE, FLAT, 0f);
        }
    }
}
