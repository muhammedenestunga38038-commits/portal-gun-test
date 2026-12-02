package com.portalgun;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.UUID;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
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

    /** Ikinci (pembe) portali atar: animasyonu baslatir ve sunucuya paket yollar. */
    private static void fireSecondary(Player player) {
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

    /** Bloga sol tik: kazmayi iptal et, ikinci portali at. */
    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide() && PortalGunItem.isHolding(event.getEntity())) {
            event.setCanceled(true);
            fireSecondary(event.getEntity());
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

    /** Halka donus hizi, tuslar, panel animasyonu ve aktif portal taramasi. */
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

        double target = (overdrive ? 14.0 : 5.0) + GunState.fireK(now) * 40.0;
        GunState.ringSpeed += (target - GunState.ringSpeed) * 0.25;
        GunState.ringAngle += GunState.ringSpeed;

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
            GunState.violetActive = false;
            GunState.pinkActive = false;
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
        }
        if (holding && now % 10 == 0) {
            UUID id = mc.player.getUUID();
            boolean violet = false;
            boolean pink = false;
            for (PortalEntity p : mc.level.getEntitiesOfClass(PortalEntity.class,
                    mc.player.getBoundingBox().inflate(200.0), q -> id.equals(q.getSyncedOwner()))) {
                if (p.getColor() == PortalEntity.BLUE) {
                    violet = true;
                } else {
                    pink = true;
                }
            }
            GunState.violetActive = violet;
            GunState.pinkActive = pink;
        }
    }
}
