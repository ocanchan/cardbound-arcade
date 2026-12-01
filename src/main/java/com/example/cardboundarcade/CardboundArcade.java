package com.example.cardboundarcade;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Main class of Cardbound Arcade. Registers the creative tab, the config and the Card Selling Station. */
@Mod(CardboundArcade.MODID)
public class CardboundArcade {
    public static final String MODID = "cardbound_arcade";

    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MODID);

    /** Played when cards are sold at the Card Selling Station (sounds/cash_register.ogg, declared in sounds.json). */
    public static final RegistryObject<SoundEvent> CASH_REGISTER = SOUNDS.register("cash_register",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(MODID, "cash_register")));

    /** The mod's creative tab (name key: itemGroup.cardbound_arcade). Blocks and items add themselves in a BuildCreativeModeTabContentsEvent. */
    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + MODID))
            .icon(() -> new ItemStack(CardSeller.ITEM.get()))
            .build());

    public CardboundArcade() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        TABS.register(bus);
        SOUNDS.register(bus);
        Arcade.init(bus);
        CardSeller.init(bus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, ArcadeConfig.SPEC, "cardbound_arcade-common.toml");
    }
}
