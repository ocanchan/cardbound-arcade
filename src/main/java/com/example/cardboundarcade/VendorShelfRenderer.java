package com.example.cardboundarcade;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Draws the real items on a vending machine's shelves and animates a purchase (client only):
 * the bought item tips off its shelf and drops out of sight, the slot stays empty for a moment,
 * then the replacement pops in. Everything is derived from the synced {@link VendorShelf} and the game time,
 * so no client state is needed and nothing flickers.
 *
 * The Item Vending Machine packs every item in a retail hanging box (textures/misc/box.png, tinted a different colour per item) with the item's
 * flat SPRITE pasted on the box front (no 3D item is rendered behind anything). The same goes for the one that falls.
 * The box is NOT drawn in the tray: the buyer gets the bare item.
 *
 * Coordinates are model pixels of the vending machine model (front = north, y up to ~26 for the window).
 */
public final class VendorShelfRenderer {
    private VendorShelfRenderer() { }

    /**
     * Item scale on the shelf. CALIBRATED FROM THE GAME (v13d): at scale 1.0 a Cardbound card draws about 10 x 15 px and a pack about
     * 9 x 14 px. A vanilla item / block item draws 8 px at scale 1.0.
     * item() multiplies this by ITEM_FIT (0.74), so the shelf really shows:
     *   card 0.24 -> 1.75 x 2.6 px,  pack 0.23 -> 1.6 x 2.4 px,  any other item 0.24 -> 1.4 px, drawn as a sprite on its hanging box.
     * Too big / small? Multiply these by the same factor.
     */
    public static final float CARD_SCALE = 0.24f, PACK_SCALE = 0.23f, ITEM_SCALE = 0.24f * 0.80f * 0.78f / (ModelFit.X_SCALE * (16f / 12f) * 0.92f);   // x 0.78 (v15), only used by the no-sprite fallback now

    /**
     * Applied to every item drawn by item(). The machine models are X_SCALE (0.8) as wide, so slot spacing shrank to 2.0 px but
     * cards stayed 2.3 px wide: neighbours overlapped at the same depth (z-fighting stripes). 0.74 = X_SCALE x 0.92 leaves a small gap.
     */
    public static final float WIDEN = 16f / 12f;                       // all three models are a full block wide (x 0..16)
    public static final float WIDE_X_SCALE = ModelFit.X_SCALE * WIDEN;
    public static final float ITEM_FIT = ModelFit.X_SCALE * WIDEN * 0.92f;   // cards and packs: items stay 8 % narrower than the slot pitch
    
    /**
     * Items resting in the dispenser tray (floor y 3.0, interior x 6.08..12.0, z -2.9..0.5 in model pixels: the tray is 2 px deeper since v13e),
     * lying flat and turned sideways. With ITEM_FIT these give (px, at the scale shown):
     *   card 0.27 -> 2.0 deep x 3.0 long, pack 0.27 -> 1.8 x 2.8, flat item 0.41 -> 2.4 square, 3D block item 0.37 -> 2.2 cube (stands up).
     * Tune here if they look too big or small.
     */
    // The remodelled tray is x 5.44..13.33, z -0.9..0.5 (shallower than before), so everything lying in it is smaller (re-tune in game).
    public static final float TRAY_CARD_SCALE = 0.375f, TRAY_PACK_SCALE = 0.30f, TRAY_ITEM_SCALE = 0.25f, TRAY_BLOCK_SCALE = 0.22f;
    /** Booster packs showed their back side (Cardbound's pack model faces the other way than a card). Spin them 180 degrees around their own vertical axis, applied last so tilt / roll / yaw are unchanged. Set to 0 to undo. */
    public static final float PACK_FLIP = 180f;
    /**
     * All three machines have their chute cut 3 px into the machine (tools/groove_chute.py): the groove is x 5.44..13.33, y 3..7, z 1..4.
     * Bought items lie on the groove floor, TRAY_Z is the middle of their depth (z 2.5: a pack, ~2.0 px deep, spans 1.5..3.5; a card, ~2.8 px, 1.1..3.9).
     * Bigger z = deeper into the machine.
     */
    private static final float TRAY_X = 9.4f, TRAY_Y = 3.06f, TRAY_Z = 2.5f;

    /**
     * Hanging retail box (textures/misc/box.png, 64 x 64, see tools/make_box_texture.py). Sizes in px: body BOX_W x BOX_BODY_H, hang tab on top
     * (TAB_W x TAB_H), depth BOX_D. The item's sprite is pasted on the front, SPRITE_PX square, centred on the label panel.
     */
    private static final ResourceLocation BOX_TEX = new ResourceLocation(CardboundArcade.MODID, "textures/misc/box.png");
    private static final float BOX_W = 1.85f, BOX_BODY_H = 2.45f, TAB_W = 1.04f, TAB_H = 0.456f, BOX_D = 0.7f, SPRITE_PX = 1.05f;
    /** Label panel centre, measured from the body's top-left: (16, 18) of the 32 x 43 body texels. */
    private static final float PANEL_CX = 16f / 32f, PANEL_CY = 18f / 43f;
    /** A different box colour per item (multiplied with the light grey body texture). */
    private static final int[][] BOX_COLORS = {
            {238, 88, 58}, {46, 160, 170}, {66, 110, 220}, {150, 90, 210}, {60, 170, 90}, {240, 190, 40},
            {230, 90, 140}, {235, 130, 40}, {30, 180, 225}, {200, 60, 60}, {120, 170, 40}, {110, 110, 130}};

    public static void drawTray(java.util.List<ItemStack> tray, VendorBlock.Kind kind, Direction facing, Level level,
                                PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        int n = tray.size();
        // item length along x on screen (px), and the real gap between item centres: 1.9 px, closer when several must share 5.9 px.
        // item() squeezes x by X_SCALE, so the step is divided by it here to land on the right real spacing.
        float len = kind == VendorBlock.Kind.CARD ? 3.0f : kind == VendorBlock.Kind.BOOSTER ? 3.1f : 2.4f;
        float step = n > 1 ? Math.min(1.9f, (7.4f - len) / (n - 1)) / WIDE_X_SCALE : 0f;
        for (int i = 0; i < n; i++) {
            ItemStack st = tray.get(i);
            float x = TRAY_X + (i - (n - 1) / 2f) * step;
            float y = TRAY_Y + i * 0.08f;                                   // each item a hair above the last, no z-fighting (a pile of them when you keep buying)
            float z = TRAY_Z + (i % 2 == 0 ? 0.15f : -0.15f);              // and nudged a little so the pile looks tossed in
            float yaw = 90f + (i % 2 == 0 ? 6f : -6f);                      // tossed in, not perfectly square
            float scale, tilt;
            if (kind == VendorBlock.Kind.ITEM) {
                boolean block = Minecraft.getInstance().getItemRenderer().getModel(st, level, null, 0).isGui3d();
                scale = block ? TRAY_BLOCK_SCALE : TRAY_ITEM_SCALE;
                tilt = block ? 0f : -90f;                                   // a block item stands on the floor, a flat one lies down
                if (block) y += 4f * scale * ITEM_FIT;
            } else {
                scale = kind == VendorBlock.Kind.BOOSTER ? TRAY_PACK_SCALE : TRAY_CARD_SCALE;
                tilt = -90f;
            }
            item(st, facing, level, ps, buf, light, overlay, x, y, z, scale, tilt, 0f, yaw, kind == VendorBlock.Kind.BOOSTER ? PACK_FLIP : 0f);
        }
    }

    public static void draw(VendorShelf shelf, Direction facing, Level level, float partialTick,
                            float itemScale, boolean boxed, float flip, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        float now = level.getGameTime() + partialTick;
        float since = now - shelf.fallStart();
        int fs = shelf.fallSlot();
        int fallLen = fs >= 0 ? VendorShelf.fallTicks(fs) : 0;
        
        for (int i = 0; i < VendorShelf.SLOTS; i++) {
            ItemStack s = shelf.get(i);
            if (s.isEmpty()) continue;
            float scale = 1f;
            if (i == fs && since >= 0f) {
                float age = since - (fallLen + VendorShelf.APPEAR_DELAY);    // empty until the old item is gone
                if (age < 0f) continue;
                scale = easeOutBack(Math.min(1f, age / VendorShelf.APPEAR_TICKS));
            }
            if (boxed) boxedItem(s, facing, level, ps, buf, light, overlay, VendorShelf.slotX(i), VendorShelf.slotY(i), VendorShelf.SLOT_Z, scale, 0f, 0f, itemScale);
            else item(s, facing, level, ps, buf, light, overlay,
                    VendorShelf.slotX(i), VendorShelf.slotY(i), VendorShelf.SLOT_Z, itemScale * scale, 0f, 0f, 0f, flip);
        }

        // the item that was just bought, falling
        if (fs >= 0 && since >= 0f && since < fallLen && !shelf.fallItem().isEmpty()) {
            float x = VendorShelf.slotX(fs), y = VendorShelf.slotY(fs), z = VendorShelf.SLOT_Z;
            float tilt = 0f, roll = 0f;
            if (since < VendorShelf.TIP_TICKS) {                           // tips forward off the shelf
                float k = since / VendorShelf.TIP_TICKS;
                z = VendorShelf.SLOT_Z + (VendorShelf.FALL_Z - VendorShelf.SLOT_Z) * k;
                tilt = -25f * k;
            } else {                                                       // then gravity
                float t = since - VendorShelf.TIP_TICKS;
                z = VendorShelf.FALL_Z;
                y -= 0.5f * VendorShelf.GRAVITY * t * t;
                tilt = -25f;
                roll = 10f * t;
            }
            if (boxed) boxedItem(shelf.fallItem(), facing, level, ps, buf, light, overlay, x, y, z, 1f, tilt, roll, itemScale);
            else item(shelf.fallItem(), facing, level, ps, buf, light, overlay, x, y, z, itemScale, tilt, roll, 0f, flip);
        }
    }

    static void item(ItemStack stack, Direction facing, Level level, PoseStack ps, MultiBufferSource buf,
                             int light, int overlay, float x, float y, float z, float scale, float tiltX, float rollZ) {
        item(stack, facing, level, ps, buf, light, overlay, x, y, z, scale, tiltX, rollZ, 0f, 0f);
    }

    /** Same, with an extra spin around the vertical axis (applied after the tilt, so a flat item turns on the spot). */
    static void item(ItemStack stack, Direction facing, Level level, PoseStack ps, MultiBufferSource buf,
                             int light, int overlay, float x, float y, float z, float scale, float tiltX, float rollZ, float yaw) {
        item(stack, facing, level, ps, buf, light, overlay, x, y, z, scale, tiltX, rollZ, yaw, 0f);
    }

    /** Same, with {@code flip}: a last spin around the item's own vertical axis (shows the other face of a two-sided model). */
    static void item(ItemStack stack, Direction facing, Level level, PoseStack ps, MultiBufferSource buf,
                             int light, int overlay, float x, float y, float z, float scale, float tiltX, float rollZ, float yaw, float flip) {
        float stateY = (facing.toYRot() + 180f) % 360f;        // the blockstate "y" rotation for this facing
        ps.pushPose();
        ps.translate(0.5, 0.0, 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(-stateY));
        float bx = 0.5f + (x - 8f) / 16f * WIDE_X_SCALE;       // x is squeezed with the machine model (full-block model)
        ps.translate(bx - 0.5f, y / 16f, (z - 8f) / 16f);
        ps.mulPose(Axis.YP.rotationDegrees(180f));             // item sprites face +z, the machine front is -z
        ps.mulPose(Axis.YP.rotationDegrees(yaw));
        ps.mulPose(Axis.XP.rotationDegrees(tiltX));
        ps.mulPose(Axis.ZP.rotationDegrees(rollZ));
        if (flip != 0f) ps.mulPose(Axis.YP.rotationDegrees(flip));
        float s = scale * ITEM_FIT;                            // slots were squeezed by X_SCALE, so items shrink with them
        ps.scale(s, s, s);
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, overlay, ps, buf, level, 0);
        ps.popPose();
    }

    /** Box colour for a stack: stable per item (and per NBT, so different cards / sets differ), never random per frame. */
    static int[] boxColor(ItemStack st) {
        int h = BuiltInRegistries.ITEM.getKey(st.getItem()).hashCode() * 31 + (st.hasTag() ? st.getTag().hashCode() : 0);
        h ^= h >>> 15; h *= 0x2c1b3c6d; h ^= h >>> 12;
        return BOX_COLORS[Math.floorMod(h, BOX_COLORS.length)];
    }

    /**
     * One item in its hanging box: the box (tinted, with hang tab) and the item's flat sprite pasted on its front.
     * Nothing 3D is rendered behind the box any more, so there is nothing for the box to hide.
     * {@code k} scales box and sprite with the pop-in animation. If the item has no sprite in the atlas (a model drawn by a custom
     * renderer) it falls back to the item model drawn on the box front.
     */
    private static void boxedItem(ItemStack st, Direction facing, Level level, PoseStack ps, MultiBufferSource buf, int light, int overlay,
                                  float x, float y, float z, float k, float tiltX, float rollZ, float itemScale) {
        float stateY = (facing.toYRot() + 180f) % 360f;
        TextureAtlasSprite sp = null;
        BakedModel model = Minecraft.getInstance().getItemRenderer().getModel(st, level, null, 0);
        if (model != null) {
            TextureAtlasSprite p = model.getParticleIcon();
            if (p != null && !p.contents().name().equals(MissingTextureAtlasSprite.getLocation())) sp = p;
        }
        ps.pushPose();
        ps.translate(0.5, 0.0, 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(-stateY));
        ps.translate(0.5f + (x - 8f) / 16f * WIDE_X_SCALE - 0.5f, y / 16f, (z - 8f) / 16f);
        ps.mulPose(Axis.YP.rotationDegrees(180f));
        ps.mulPose(Axis.XP.rotationDegrees(tiltX));
        ps.mulPose(Axis.ZP.rotationDegrees(rollZ));

        int[] c = boxColor(st);
        final float u = 1f / 16f * k;                                   // 1 px in blocks
        float hw = BOX_W / 2f * u, hd = BOX_D / 2f * u, bodyH = BOX_BODY_H * u, tabH = TAB_H * u, tabHw = TAB_W / 2f * u;
        float yb = -(BOX_BODY_H + TAB_H) / 2f * u, yt = yb + bodyH;     // body bottom / top
        PoseStack.Pose pose = ps.last();
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(BOX_TEX));

        // texture regions (64 x 64): body, tab, plain
        float bu0 = 0f, bv0 = 16f / 64f, bu1 = 32f / 64f, bv1 = 59f / 64f;
        float tu0 = 36.2f / 64f, tv0 = 0f, tu1 = 53.8f / 64f, tv1 = 8f / 64f;
        float pu = 48f / 64f, pv = 28f / 64f;
        int r = c[0], g = c[1], b = c[2], rs = c[0] * 4 / 5, gs = c[1] * 4 / 5, bs = c[2] * 4 / 5;

        quad(vc, pose, light, overlay, r, g, b, 0, 0, 1, bu0, bv0, bu1, bv1, -hw, yb, hd, hw, yb, hd, hw, yt, hd, -hw, yt, hd);          // front
        quad(vc, pose, light, overlay, rs, gs, bs, 0, 0, -1, pu, pv, pu, pv, hw, yb, -hd, -hw, yb, -hd, -hw, yt, -hd, hw, yt, -hd);      // back
        quad(vc, pose, light, overlay, rs, gs, bs, 1, 0, 0, pu, pv, pu, pv, hw, yb, hd, hw, yb, -hd, hw, yt, -hd, hw, yt, hd);           // right
        quad(vc, pose, light, overlay, rs, gs, bs, -1, 0, 0, pu, pv, pu, pv, -hw, yb, -hd, -hw, yb, hd, -hw, yt, hd, -hw, yt, -hd);      // left
        quad(vc, pose, light, overlay, r, g, b, 0, 1, 0, pu, pv, pu, pv, -hw, yt, hd, hw, yt, hd, hw, yt, -hd, -hw, yt, -hd);            // top
        quad(vc, pose, light, overlay, rs, gs, bs, 0, -1, 0, pu, pv, pu, pv, -hw, yb, -hd, hw, yb, -hd, hw, yb, hd, -hw, yb, hd);        // bottom
        // hang tab: dark grey, flush with the back of the box, standing above its top
        quad(vc, pose, light, overlay, 255, 255, 255, 0, 0, 1, tu0, tv0, tu1, tv1, -tabHw, yt, -hd + 0.0004f, tabHw, yt, -hd + 0.0004f, tabHw, yt + tabH, -hd + 0.0004f, -tabHw, yt + tabH, -hd + 0.0004f);

        // the item's sprite on the label panel, a hair in front of the box so it never z-fights
        float cx = (PANEL_CX - 0.5f) * BOX_W * u, cy = yt - PANEL_CY * bodyH, sh = SPRITE_PX / 2f * u, fz = hd + 0.0006f;
        if (sp != null) {
            VertexConsumer sv = buf.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
            quad(sv, pose, light, overlay, 255, 255, 255, 0, 0, 1, sp.getU0(), sp.getV0(), sp.getU1(), sp.getV1(),
                    cx - sh, cy - sh, fz, cx + sh, cy - sh, fz, cx + sh, cy + sh, fz, cx - sh, cy + sh, fz);
            ps.popPose();
        } else {
            ps.popPose();
            item(st, facing, level, ps, buf, light, overlay, x, y, z + BOX_D / 2f + 0.05f, itemScale * k * 0.6f, tiltX, rollZ, 0f, 0f);
        }
    }

    /** One textured quad; corners bottom-left, bottom-right, top-right, top-left of the face as seen from its normal. */
    private static void quad(VertexConsumer vc, PoseStack.Pose pose, int light, int overlay, int r, int g, int b, float nx, float ny, float nz,
                             float u0, float v0, float u1, float v1,
                             float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3) {
        v(vc, pose, x0, y0, z0, u0, v1, r, g, b, nx, ny, nz, light, overlay);
        v(vc, pose, x1, y1, z1, u1, v1, r, g, b, nx, ny, nz, light, overlay);
        v(vc, pose, x2, y2, z2, u1, v0, r, g, b, nx, ny, nz, light, overlay);
        v(vc, pose, x3, y3, z3, u0, v0, r, g, b, nx, ny, nz, light, overlay);
    }

    private static void v(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v, int r, int g, int b,
                          float nx, float ny, float nz, int light, int overlay) {
        vc.vertex(pose.pose(), x, y, z).color(r, g, b, 255).uv(u, v).overlayCoords(overlay).uv2(light)
                .normal(pose.normal(), nx, ny, nz).endVertex();
    }

    private static float easeOutBack(float t) {
        float c1 = 1.70158f, c3 = c1 + 1f, u = t - 1f;
        return 1f + c3 * u * u * u + c1 * u * u;
    }
}
