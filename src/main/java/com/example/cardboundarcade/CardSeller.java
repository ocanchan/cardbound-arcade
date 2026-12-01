package com.example.cardboundarcade;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Registers the Card Selling Station (and the vendor price config). Self-contained: the only change needed in CardboundArcade.java is one line
 * in the constructor, after the other registers:   CardSeller.init(bus);
 */
public final class CardSeller {
    private CardSeller() { }

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, CardboundArcade.MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, CardboundArcade.MODID);

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, CardboundArcade.MODID);

    public static final RegistryObject<Block> BLOCK = BLOCKS.register("card_seller", CardSellerBlock::create);
    public static final RegistryObject<Item> ITEM = ITEMS.register("card_seller",
            () -> new BlockItem(BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<BlockEntityType<CardSellerBlockEntity>> BE = BLOCK_ENTITIES.register("card_seller",
            () -> BlockEntityType.Builder.of(CardSellerBlockEntity::new, BLOCK.get()).build(null));

    public static void init(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        bus.addListener(CardSeller::addToTab);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, CardSellerConfig.SPEC, "cardbound_arcade-card-seller.toml");
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, VendorConfig.SPEC, "cardbound_arcade-vendors.toml");
    }

    /** Puts the station into the existing Cardbound Arcade creative tab. */
    private static void addToTab(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey().equals(CardboundArcade.TAB.getKey())) e.accept(ITEM.get());
    }
}
