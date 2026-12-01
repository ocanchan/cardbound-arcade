package com.example.cardboundarcade;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client-only hookup; Forge registers this automatically, nothing to add to CardboundArcade.java. */
@Mod.EventBusSubscriber(modid = CardboundArcade.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CardSellerClient {
    private CardSellerClient() { }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(CardSeller.BE.get(), CardSellerRenderer::new);
        e.registerBlockEntityRenderer(Arcade.TOKEN_MACHINE_BE.get(), TokenMachineRenderer::new);
        e.registerBlockEntityRenderer(Arcade.VENDOR_BE.get(), VendorRenderer::new);
    }
}
