package com.portalgun;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * Ayri bir pencere degil: sadece fareyi serbest birakir ve silahin ust paneline bakan oyuncunun
 * tiklamalarini yakalar. Dugmeler silahin uzerinde (3D) cizilir, tiklama alanlari PortalGunRenderer'dan gelir.
 * Ekran acikken fare/klavye dunyaya gitmez (ates, blok kirma, etkilesim olmaz).
 *
 * Kapatma: Esc, panel tusu (tus birakildiktan sonraki basista), envanter tusu veya paneldeki "Ekrani Kapat".
 * Tus basili tutulursa klavye tekrari paneli aninda kapatmaz / ac-kapa dongusu olusturmaz.
 *
 * Guvenlik agi: panelin tiklama alanlari hesaplanamazsa uc yedek dugme gosterilir.
 * Shift basili tutulursa sol ustte teshis satiri gorunur.
 */
public class NexusScreen extends Screen {
    private Button overdriveButton;
    private Button portalsButton;
    private Button exitButton;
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

        int w = 112;
        int h = 20;
        int y = this.height - 92;
        int x = this.width / 2 - (w * 3 + 8) / 2;
        overdriveButton = addRenderableWidget(Button.builder(Component.translatable("screen.portalgun.toggle_overdrive"),
                b -> toggleOverdrive()).bounds(x, y, w, h).build());
        portalsButton = addRenderableWidget(Button.builder(Component.translatable("screen.portalgun.close_portals"),
                b -> closePortals()).bounds(x + w + 4, y, w, h).build());
        exitButton = addRenderableWidget(Button.builder(Component.translatable("screen.portalgun.close"),
                b -> onClose()).bounds(x + (w + 4) * 2, y, w, h).build());
    }

    private static void toggleOverdrive() {
        ModNetwork.CHANNEL.sendToServer(new ToggleOverdrivePacket());
    }

    /** Sunucu portallari kapatir ve guncel durumu geri gonderir (istemci tahmin etmez). */
    private static void closePortals() {
        ModNetwork.CHANNEL.sendToServer(new ClosePortalsPacket());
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
        GunState.invalidateRects();
    }

    private static int hit(double mx, double my) {
        for (int i = 0; i < GunState.BUTTONS; i++) {
            if (GunState.RECT_VALID[i]) {
                float[] r = GunState.RECTS[i];
                if (mx >= r[0] && mx <= r[2] && my >= r[1] && my <= r[3]) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static boolean panelReady() {
        for (int i = 0; i < GunState.BUTTONS; i++) {
            if (!GunState.RECT_VALID[i]) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        boolean panelOk = panelReady();
        int hover = hit(mouseX, mouseY);
        GunState.hover = hover;
        if (hover != lastHover && hover >= 0) { // ustune gelince hafif tik sesi
            Minecraft.getInstance().getSoundManager()
                    .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.get(), 1.7F, 0.25F));
        }
        lastHover = hover;
        overdriveButton.visible = !panelOk;
        portalsButton.visible = !panelOk;
        exitButton.visible = !panelOk;

        Component hint = Component.translatable("screen.portalgun.hint", KeyBindings.OPEN_DISPLAY.getTranslatedKeyMessage());
        g.drawCenteredString(this.font, hint, this.width / 2, this.height - 62, 0xFFD9B8FF);

        if (hasShiftDown()) {
            String dbg = String.format("anim=%.2f prev=%.2f rects=%b/%b/%b hover=%d portals=%d", GunState.screenAnim,
                    GunState.screenAnimPrev, GunState.RECT_VALID[0], GunState.RECT_VALID[1], GunState.RECT_VALID[2],
                    GunState.hover, GunState.activeCount());
            g.drawString(this.font, dbg, 6, 6, 0xFFFFFF55);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int i = hit(mouseX, mouseY);
            if (i >= 0) {
                Minecraft mc = Minecraft.getInstance();
                GunState.pressIndex = i;
                GunState.pressTime = mc.level != null ? mc.level.getGameTime() : 0L;
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.get(), 1.0F));
                if (i == 0) {
                    toggleOverdrive();
                } else if (i == 1) {
                    closePortals();
                } else {
                    onClose();
                }
                return true;
            }
        }
        // Panel disindaki tiklamalar yutulur: dunyaya (ates / blok) gitmez
        super.mouseClicked(mouseX, mouseY, button);
        return true;
    }
}
