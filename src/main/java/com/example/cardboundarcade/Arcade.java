package com.example.cardboundarcade;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Registers the Arcade Token, the Token Machine and the three vending machines (cards, booster packs, items). (The Card Selling Station registers itself in {@link CardSeller}.) */
public final class Arcade {
    private Arcade() { }

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, CardboundArcade.MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, CardboundArcade.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, CardboundArcade.MODID);

    /** 1 token = $1 */
    public static final RegistryObject<Item> TOKEN = ITEMS.register("token", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Block> TOKEN_MACHINE = BLOCKS.register("token_machine", TokenMachineBlock::create);
    public static final RegistryObject<Item> TOKEN_MACHINE_ITEM = ITEMS.register("token_machine",
            () -> new BlockItem(TOKEN_MACHINE.get(), new Item.Properties()));

    public static final RegistryObject<Block> CARD_VENDOR = BLOCKS.register("card_vendor", () -> VendorBlock.create(false));
    public static final RegistryObject<Item> CARD_VENDOR_ITEM = ITEMS.register("card_vendor",
            () -> new BlockItem(CARD_VENDOR.get(), new Item.Properties()));

    public static final RegistryObject<Block> BOOSTER_VENDOR = BLOCKS.register("booster_vendor", () -> VendorBlock.create(true));
    public static final RegistryObject<Item> BOOSTER_VENDOR_ITEM = ITEMS.register("booster_vendor",
            () -> new BlockItem(BOOSTER_VENDOR.get(), new Item.Properties()));

    public static final RegistryObject<Block> ITEM_VENDOR = BLOCKS.register("item_vendor", () -> VendorBlock.create(VendorBlock.Kind.ITEM));
    public static final RegistryObject<Item> ITEM_VENDOR_ITEM = ITEMS.register("item_vendor",
            () -> new BlockItem(ITEM_VENDOR.get(), new Item.Properties()));

    public static final RegistryObject<BlockEntityType<TokenMachineBlockEntity>> TOKEN_MACHINE_BE = BLOCK_ENTITIES.register("token_machine",
            () -> BlockEntityType.Builder.of(TokenMachineBlockEntity::new, TOKEN_MACHINE.get()).build(null));

    /** Used by both vending machines; the block entity lives in the LOWER half. */
    public static final RegistryObject<BlockEntityType<VendorBlockEntity>> VENDOR_BE = BLOCK_ENTITIES.register("vendor",
            () -> BlockEntityType.Builder.of(VendorBlockEntity::new, CARD_VENDOR.get(), BOOSTER_VENDOR.get(), ITEM_VENDOR.get()).build(null));

    public static void init(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        bus.addListener(Arcade::addToTab);
    }

    private static void addToTab(BuildCreativeModeTabContentsEvent e) {
        if (!e.getTabKey().equals(CardboundArcade.TAB.getKey())) return;
        e.accept(TOKEN.get());
        e.accept(TOKEN_MACHINE_ITEM.get());
        e.accept(CARD_VENDOR_ITEM.get());
        e.accept(BOOSTER_VENDOR_ITEM.get());
        e.accept(ITEM_VENDOR_ITEM.get());
    }
}
