package com.portalgun;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = PortalGunMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class ClientEvents {
    /** Panel animasyonunun tik basina adimi (~7 tikte tamamlanir). */
    private static final float ANIM_STEP = 0.14F;

    /** Tus basili tutuldugunda klavye tekrari paneli ac-kapa dongusune sokmasin: tus birakilana kadar silahli. */
    private static boolean openArmed = true;
    /** Tikin basinda silah elde miydi? (ayni tusla hotbar'dan silahi secmek paneli acmasin) */
    private static boolean heldAtTickStart = false;

    /** Tus fiziksel olarak su an basili mi? (oyun ici durumdan bagimsiz) */
    public static boolean physicallyDown(Minecraft mc, KeyMapping km) {
        InputConstants.Key key = km.getKey();
        long window = mc.getWindow().getWindow();
        if (key.getType() == InputConstants.Type.KEYSYM) {
            return InputConstants.isKeyDown(window, key.getValue());
        }
        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        }
        return false;
    }

    /** Panel acikken (veya acilip kapanirken) dunyaya ates/etkilesim gitmesin. */
    private static boolean panelBusy(Minecraft mc) {
        return mc.screen instanceof NexusScreen || GunState.screenAnim > 0.05F;
    }

    /** Ikinci (pembe) portali atar: animasyonu baslatir ve sunucuya paket yollar. */
    private static void fireSecondary(Player player) {
        Minecraft mc = Minecraft.getInstance();
        if (panelBusy(mc)) {
            return;
        }
        ItemStack gun = PortalGunItem.heldGun(player);
        if (gun.isEmpty() || player.getCooldowns().isOnCooldown(gun.getItem())) {
            return;
        }
        GunState.fired(player.level().getGameTime(), PortalEntity.ORANGE);
        ModNetwork.CHANNEL.sendToServer(new ShootOrangePacket());
    }

    /** Havaya sol tik. */
    @SubscribeEvent
    public static void onLeftClickEmpty(PlayerInteractEvent.LeftClickEmpty event) {
        if (PortalGunItem.isHolding(event.getEntity())) {
            fireSecondary(event.getEntity());
        }
    }

    /** Bloga sol tik: kazmayi iptal et, ikinci portali at (panel acikken hicbir sey yapma). */
    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide() && PortalGunItem.isHolding(event.getEntity())) {
            event.setCanceled(true);
            fireSecondary(event.getEntity());
        }
    }

    /** Sag tik (kullan): panel acikken blok etkilesimi / ates olmasin. */
    @SubscribeEvent
    public static void onRightClick(PlayerInteractEvent.RightClickItem event) {
        if (event.getLevel().isClientSide() && PortalGunItem.isHolding(event.getEntity()) && panelBusy(Minecraft.getInstance())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide() && PortalGunItem.isHolding(event.getEntity()) && panelBusy(Minecraft.getInstance())) {
            event.setCanceled(true);
        }
    }

    /** Silah sol elde, ana el bossa vanilla'nin bos kolunu cizmesin (iki elle tutusu biz ciziyoruz). */
    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getMainHandItem().isEmpty()
                && mc.player.getOffhandItem().getItem() instanceof PortalGunItem) {
            event.setCanceled(true);
        }
    }

    /** Birinci sahista atista kameraya kisa, gorsel bir tepme (nisan degismez, sadece goruntu). */
    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (!cameraKickAllowed(mc)) {
            return;
        }
        boolean od = PortalGunItem.isOverdrive(PortalGunItem.heldGun(mc.player));
        double now = mc.level.getGameTime() + event.getPartialTick();
        float rk = GunState.recoilK(now, od);
        float mul = od ? 1.8F : 1.0F;
        float side = GunState.lastFireTick % 2L == 0L ? 1.0F : -1.0F;
        event.setPitch(event.getPitch() - rk * 0.9F * mul);
        event.setRoll(event.getRoll() + rk * 0.5F * mul * side);
    }

    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.usedConfiguredFov() || !cameraKickAllowed(mc)) {
            return;
        }
        boolean od = PortalGunItem.isOverdrive(PortalGunItem.heldGun(mc.player));
        double now = mc.level.getGameTime() + event.getPartialTick();
        float rk = Math.max(GunState.recoilK(now, od), 0.0F);
        event.setFOV(event.getFOV() - rk * (od ? 2.2F : 1.2F));
    }

    /** Nexus Sword ozel saldirisi: savrulma aninda kisa kamera tepmesi (yalnizca goruntu). */
    @SubscribeEvent
    public static void onSwordCamera(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null || !mc.options.getCameraType().isFirstPerson()
                || !(mc.player.getMainHandItem().getItem() instanceof NexusSwordItem)) {
            return;
        }
        double now = mc.level.getGameTime() + event.getPartialTick();
        float k = SwordState.slashK(now);
        if (k > 0.0F) {
            event.setPitch(event.getPitch() + k * 1.4F);
            event.setRoll(event.getRoll() - k * 0.8F);
        }
        float zk = SwordState.zKick(now); // Nexus Slash savurmasi: daha guclu ama kisa tepme
        if (zk > 0.0F) {
            event.setPitch(event.getPitch() + zk * 2.2F);
            event.setRoll(event.getRoll() - zk * 1.2F);
        }
    }

    /** Yetenek tusuna basildi. 0 = Z (calisir), 1-3 = C/X/V (henuz kullanilamaz). */
    private static void useAbility(Minecraft mc, int slot, long now) {
        if (slot != NexusAbilities.SLOT_Z) {
            mc.player.displayClientMessage(Component.translatable("message.portalgun.ability_locked"), true);
            return;
        }
        double rem = HudState.remaining(slot, now);
        if (rem > 0.0) {
            mc.player.displayClientMessage(Component.translatable("message.portalgun.ability_cooldown",
                    Component.translatable("ability.portalgun.z.name"), String.format("%.1f", rem / 20.0)), true);
            return;
        }
        ModNetwork.CHANNEL.sendToServer(new UseAbilityPacket(slot));
    }

    /** Nexus Sword HUD'u acikken vanilla can / zirh / aclik ve efekt simgelerini gizle (cift gosterim olmasin). */
    @SubscribeEvent
    public static void onOverlayPre(RenderGuiOverlayEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !NexusHud.holdingSword(mc.player)) {
            return;
        }
        net.minecraft.resources.ResourceLocation id = event.getOverlay().id();
        if (id.equals(VanillaGuiOverlay.PLAYER_HEALTH.id()) || id.equals(VanillaGuiOverlay.ARMOR_LEVEL.id())
                || id.equals(VanillaGuiOverlay.FOOD_LEVEL.id()) || id.equals(VanillaGuiOverlay.POTION_ICONS.id())) {
            event.setCanceled(true);
        }
    }

    /** Yakinda bir Nexus Slash (Z) yere/duvara carptiginda kisa kamera titremesi (kilic elde olmasa da). */
    @SubscribeEvent
    public static void onSlashShake(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null) {
            return;
        }
        float sh = NexusSlashFx.shake((float) event.getPartialTick());
        if (sh <= 0.0F) {
            return;
        }
        double t = (mc.level.getGameTime() + event.getPartialTick()) * 1.9;
        event.setPitch(event.getPitch() + sh * 1.1F * (float) Math.sin(t * 1.7));
        event.setYaw(event.getYaw() + sh * 0.8F * (float) Math.sin(t * 2.3 + 1.0));
        event.setRoll(event.getRoll() + sh * 1.4F * (float) Math.sin(t * 2.9 + 2.0));
    }

    private static boolean cameraKickAllowed(Minecraft mc) {
        return mc.player != null && mc.level != null && mc.screen == null
                && mc.options.getCameraType().isFirstPerson() && !PortalGunItem.heldGun(mc.player).isEmpty();
    }

    /** Dunyadan cikinca eski portal durumu kalmasin (yeni dunyada sunucu yeniden gonderir). */
    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        GunState.violetActive = false;
        GunState.pinkActive = false;
        GunState.screenAnim = 0.0F;
        GunState.screenAnimPrev = 0.0F;
        GunState.hover = -1;
        GunState.invalidateRects();
        HudState.reset();
        openArmed = true;
    }

    /** Halka donus hizi, tuslar ve panel animasyonu. */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.START) {
            heldAtTickStart = mc.player != null && !PortalGunItem.heldGun(mc.player).isEmpty();
            return;
        }
        if (mc.player == null || mc.level == null) {
            return;
        }
        ItemStack held = PortalGunItem.heldGun(mc.player);
        boolean holding = !held.isEmpty();
        boolean overdrive = holding && PortalGunItem.isOverdrive(held);
        long now = mc.level.getGameTime();

        // Overdrive'da halkalar belirgin sekilde daha hizli doner
        double target = (overdrive ? 24.0 : 5.0) + GunState.fireK(now) * 45.0;
        GunState.ringSpeed += (target - GunState.ringSpeed) * 0.25;
        GunState.ringAngle += GunState.ringSpeed;

        // Nexus Sword: halka hizi (ozel saldirida hizlanir) ve elde hafif kristal titresimi
        double swordTarget = 4.0 + SwordState.flareTick(now) * 30.0 + SwordState.zFlareTick(now) * 40.0;
        SwordState.ringSpeed += (swordTarget - SwordState.ringSpeed) * 0.2;
        SwordState.ringAngle += SwordState.ringSpeed;
        if (mc.player.getMainHandItem().getItem() instanceof NexusSwordItem && now % 160 == 0) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.NEXUS_HUM.get(), 1.0F, 0.16F));
        }

        // Overdrive acikken hafif enerji nabzi sesi
        if (overdrive && now % 70 == 0) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.FIRE_ZAP.get(), 0.55F, 0.12F));
        }

        // Panel animasyonu: sabit hizli dogrusal adim (render tarafinda yumusatilir), ac-kapa titremesi yok
        GunState.screenAnimPrev = GunState.screenAnim;
        float screenTarget = mc.screen instanceof NexusScreen ? 1.0F : 0.0F;
        if (GunState.screenAnim < screenTarget) {
            GunState.screenAnim = Math.min(screenTarget, GunState.screenAnim + ANIM_STEP);
        } else if (GunState.screenAnim > screenTarget) {
            GunState.screenAnim = Math.max(screenTarget, GunState.screenAnim - ANIM_STEP);
        }

        while (KeyBindings.OVERDRIVE.consumeClick()) {
            if (holding) {
                ModNetwork.CHANNEL.sendToServer(new ToggleOverdrivePacket());
            }
        }
        while (KeyBindings.CLOSE_PORTALS.consumeClick()) {
            ModNetwork.CHANNEL.sendToServer(new ClosePortalsPacket());
        }
        // Nexus Sword yetenek tuslari (Z, C, X, V): karar sunucuda; burada yalnizca istek ve hizli bildirim
        boolean swordInHand = mc.player.getMainHandItem().getItem() instanceof NexusSwordItem;
        for (int i = 0; i < KeyBindings.ABILITIES.length; i++) {
            while (KeyBindings.ABILITIES[i].consumeClick()) {
                if (swordInHand && mc.screen == null) {
                    useAbility(mc, i, now);
                }
            }
        }

        // Paneli ac: tus once birakilmis olmali ve silah tik basinda zaten elde olmali
        if (!physicallyDown(mc, KeyBindings.OPEN_DISPLAY)) {
            openArmed = true;
        }
        while (KeyBindings.OPEN_DISPLAY.consumeClick()) {
            if (openArmed && holding && heldAtTickStart && mc.screen == null) {
                mc.setScreen(new NexusScreen());
                openArmed = false;
            }
        }

        if (now % 200 == 0) {
            GunState.prune(now);
            SwordState.pruneAbilities(now);
        }
    }
}
