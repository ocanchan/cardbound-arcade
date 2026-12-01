package com.example.cardboundarcade;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;

/**
 * Draws a short text (a number) flat on a screen face of a block entity, glowing, readable from the front.
 * Client only. Used by the Card Selling Station and by the Token Machine.
 *
 * All positions are in model pixels (0..16) of a block whose model FRONT FACES NORTH, and are given
 * for the unrotated model, the facing rotation is applied here.
 *
 * @param zPx           z of the screen face in the model (front faces are at small z)
 * @param centerRightPx how far right of the block centre the text is centred, as seen by the viewer
 * @param centerYpx     height of the text centre
 * @param areaWidthPx   text shrinks to fit this width
 * @param heightPx      wanted digit height
 */
public final class DisplayText {
    private DisplayText() { }

    /** Machines are modelled X_SCALE as wide as a full block (leaves a gap between neighbours); see ModelFit. */
    private static final float XS = ModelFit.X_SCALE;

    public static void draw(PoseStack ps, MultiBufferSource buf, Direction facing, String text, int color,
                            float zPx, float centerRightPx, float centerYpx, float areaWidthPx, float heightPx) {
        Font font = Minecraft.getInstance().font;
        float stateY = (facing.toYRot() + 180f) % 360f;      // the blockstate "y" for this facing
        float w = font.width(text);
        float s = Math.min(heightPx / 8f / 16f, areaWidthPx / 16f / Math.max(1f, w));

        ps.pushPose();
        ps.translate(0.5, 0.0, 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(-stateY));
        ps.translate(-centerRightPx * XS / 16f, centerYpx / 16f, (zPx - 8f) / 16f - 0.002f);   // viewer-right is world -x
        ps.scale(-s * XS, -s, s);                                                           // readable from the front
        font.drawInBatch(text, -w / 2f, -4f, color, false, ps.last().pose(), buf,
                Font.DisplayMode.NORMAL, 0, 0xF000F0);
        ps.popPose();
    }
}
