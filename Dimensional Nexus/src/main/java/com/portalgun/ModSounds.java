package com.portalgun;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
- Ayri bir pencere degil: sadece fareyi serbest birakir ve silahin ust paneline bakan oyuncunun
- tiklamalarini yakalar. Dugmeler silahin uzerinde (3D) cizilir, tiklama alanlari PortalGunRenderer'dan gelir.
 *
- Kapatma: Esc, panel tusu (ilk basista degil, tus birakildiktan sonraki basista) veya envanter tusu.
- Tus basili tutulursa klavye tekrari paneli aninda kapatmaz / ac-kapa dongusu olusturmaz.
 *
- Guvenlik agi: panelin tiklama alanlari hesaplanamazsa iki yedek dugme gosterilir.
- Shift basili tutulursa sol ustte teshis satiri gorunur.
 */
public class NexusScreen extends Screen {
    private Button overdriveButton;
    private Button closeButton;
    private boolean closeArmed;
    private int lastHover = -1;

    public NexusScreen() {
        super(Component.translatable("screen.portalgun.title"));
    }

    @Override
    protected void init() {
        Minecraft mc = Minecraft.getInstance();
        // Panel tusu hala basiliysa (acan basis), birakilana kadar kapatma tusu sayilmaz
        closeArmed = !ClientEvents.physicallyDown(mc, KeyBindings.OPEN_DISPLAY);

        int w = 124;
        int h = 20;
        int y = this.height - 92;
        overdriveButton = addRenderableWidget(Button.builder(Component.translatable("screen.portalgun.toggle_overdrive"),
                b -> toggleOverdrive()).bounds(this.width / 2 - w - 4, y, w, h).build());
        closeButton = addRenderableWidget(Button.builder(Component.translatable("screen.portalgun.close_portals"),
                b -> closePortals()).bounds(this.width / 2 + 4, y, w, h).build());
    }

    private static void toggleOverdrive() {
        ModNetwork.CHANNEL.sendToServer(new ToggleOverdrivePacket());
    }

    private static void closePortals() {
        ModNetwork.CHANNEL.sendToServer(new ClosePortalsPacket());
        GunState.violetActive = false;
        GunState.pinkActive = false;
    }

    @Override
    public boolean isPauseScreen() {
        return false; // dunya akmaya devam eder, silah ve panel animasyonu gorunur
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || PortalGunItem.heldGun(mc.player).isEmpty()) {
            onClose();
            return;
        }
        if (!closeArmed && !ClientEvents.physicallyDown(mc, KeyBindings.OPEN_DISPLAY)) {
            closeArmed = true;
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        Minecraft mc = Minecraft.getInstance();
        if (KeyBindings.OPEN_DISPLAY.matches(keyCode, scanCode)) {
            if (closeArmed) {
                onClose();
            }
            return true; // acan basisin tekrarlari yutulur, hotbar'a / baska seye gitmez
        }
        if (mc.options.keyInventory.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void removed() {
        GunState.hover = -1;
        GunState.RECT_VALID[0] = false;
        GunState.RECT_VALID[1] = false;
    }

    private static int hit(double mx, double my) {
        for (int i = 0; i < 2; i++) {
            if (GunState.RECT_VALID[i]) {
                float[] r = GunState.RECTS[i];
                if (mx >= r[0] && mx <= r[2] && my >= r[1] && my <= r[3]) {
                    return i;
                }
            }
        }
        return -1;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        boolean panelOk = GunState.RECT_VALID[0] && GunState.RECT_VALID[1];
        int hover = hit(mouseX, mouseY);
        GunState.hover = hover;
        if (hover != lastHover && hover >= 0) { // ustune gelince hafif tik sesi
            Minecraft.getInstance().getSoundManager()
                    .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.get(), 1.7F, 0.25F));
        }
        lastHover = hover;
        overdriveButton.visible = !panelOk;
        closeButton.visible = !panelOk;

        Component hint = Component.translatable("screen.portalgun.hint", KeyBindings.OPEN_DISPLAY.getTranslatedKeyMessage());
        g.drawCenteredString(this.font, hint, this.width / 2, this.height - 62, 0xFFD9B8FF);

        if (hasShiftDown()) {
            String dbg = String.format("anim=%.2f prev=%.2f rects=%b/%b hover=%d", GunState.screenAnim,
                    GunState.screenAnimPrev, GunState.RECT_VALID[0], GunState.RECT_VALID[1], GunState.hover);
            g.drawString(this.font, dbg, 6, 6, 0xFFFFFF55);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int i = hit(mouseX, mouseY);
            if (i >= 0) {
                if (i == 0) {
                    toggleOverdrive();
                } else {
                    closePortals();
                }
                Minecraft mc = Minecraft.getInstance();
                GunState.pressIndex = i;
                GunState.pressTime = mc.level != null ? mc.level.getGameTime() : 0L;
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.get(), 1.0F));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}