package com.portalgun;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(PortalGunMod.MODID)
public class PortalGunMod {
    public static final String MODID = "portalgun";

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final RegistryObject<Item> PORTAL_GUN = ITEMS.register("portal_gun",
            () -> new PortalGunItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    public static final RegistryObject<Item> NEXUS_SWORD = ITEMS.register("nexus_sword",
            () -> new NexusSwordItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));

    public static final RegistryObject<EntityType<NexusWaveEntity>> NEXUS_WAVE = ENTITIES.register("nexus_wave",
            () -> EntityType.Builder.<NexusWaveEntity>of(NexusWaveEntity::new, MobCategory.MISC)
                    .sized(2.0F, 0.6F)
                    .clientTrackingRange(10)
                    .updateInterval(3)
                    .fireImmune()
                    .noSummon()
                    .build("nexus_wave"));

    public static final RegistryObject<EntityType<NexusSlashEntity>> NEXUS_SLASH = ENTITIES.register("nexus_slash",
            () -> EntityType.Builder.<NexusSlashEntity>of(NexusSlashEntity::new, MobCategory.MISC)
                    .sized(2.5F, 0.8F)
                    .clientTrackingRange(12)
                    .updateInterval(3)
                    .fireImmune()
                    .noSummon()
                    .build("nexus_slash"));

    public static final RegistryObject<EntityType<PortalEntity>> PORTAL = ENTITIES.register("portal",
            () -> EntityType.Builder.<PortalEntity>of(PortalEntity::new, MobCategory.MISC)
                    .sized(0.1F, 0.1F)
                    .clientTrackingRange(32)
                    .updateInterval(20)
                    .fireImmune()
                    .noSummon()
                    .build("portal"));

    /** Yaratici envanterde kendi sekmesi. Modun butun esyalari (sonradan eklenenler dahil) otomatik girer. */
    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("portal_gun_2",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.portalgun"))
                    .icon(() -> {
                        ItemStack icon = new ItemStack(PORTAL_GUN.get());
                        icon.getOrCreateTag().putBoolean(PortalGunItem.TAG_OVERDRIVE, true);
                        return icon;
                    })
                    .displayItems((parameters, output) -> {
                        for (RegistryObject<Item> entry : ITEMS.getEntries()) {
                            output.accept(entry.get());
                        }
                    })
                    .build());

    public PortalGunMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, NexusConfig.SPEC, "dimensional-nexus-common.toml");
        // Kol pozu enum'u, oyuncu modeli ilk kez cizilmeden ONCE olusturulmali (cokme duzeltmesi)
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientArmPose::init);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientSwordPose::init);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        ModSounds.SOUNDS.register(bus);
        TABS.register(bus);
        bus.addListener(this::commonSetup);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(ModNetwork::register);
    }
}
