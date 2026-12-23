package com.portalgun;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, PortalGunMod.MODID);

    public static final RegistryObject<SoundEvent> FIRE = reg("fire");
    public static final RegistryObject<SoundEvent> FIRE_ZAP = reg("fire_zap");
    public static final RegistryObject<SoundEvent> FIRE_OVERDRIVE = reg("fire_overdrive");
    public static final RegistryObject<SoundEvent> PORTAL_OPEN = reg("portal_open");
    public static final RegistryObject<SoundEvent> TELEPORT = reg("teleport");
    public static final RegistryObject<SoundEvent> OVERDRIVE_ON = reg("overdrive_on");
    public static final RegistryObject<SoundEvent> OVERDRIVE_OFF = reg("overdrive_off");
    public static final RegistryObject<SoundEvent> FAIL = reg("fail");

    // Nexus Sword
    public static final RegistryObject<SoundEvent> NEXUS_SWING = reg("nexus_swing");
    public static final RegistryObject<SoundEvent> NEXUS_HIT = reg("nexus_hit");
    public static final RegistryObject<SoundEvent> NEXUS_CAST = reg("nexus_cast");
    public static final RegistryObject<SoundEvent> NEXUS_WAVE = reg("nexus_wave");
    public static final RegistryObject<SoundEvent> NEXUS_HUM = reg("nexus_hum");
    public static final RegistryObject<SoundEvent> NEXUS_SLASH_CHARGE = reg("nexus_slash_charge");
    public static final RegistryObject<SoundEvent> NEXUS_SLASH_CAST = reg("nexus_slash_cast");
    public static final RegistryObject<SoundEvent> NEXUS_SLASH_IMPACT = reg("nexus_slash_impact");
    public static final RegistryObject<SoundEvent> NEXUS_SHIELD_FORM = reg("nexus_shield_form");
    public static final RegistryObject<SoundEvent> NEXUS_SHIELD_HIT = reg("nexus_shield_hit");
    public static final RegistryObject<SoundEvent> NEXUS_SHIELD_CLOSE = reg("nexus_shield_close");

    private static RegistryObject<SoundEvent> reg(String name) {
        return SOUNDS.register(name,
                () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(PortalGunMod.MODID, name)));
    }
}
