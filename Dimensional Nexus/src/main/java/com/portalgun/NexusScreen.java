package com.portalgun;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * Ayri bir pencere degil: sadece fareyi serbest birakir ve silahin ust paneline bakan oyuncunun
 * tiklamalarini yakalar. Dugmeler silahin uzerinde (3D) cizilir, tiklama alanlari PortalGunRenderer'dan gelir.
 * R veya Esc ile kapanir.
 */
public class NexusScreen extends Screen {
    public NexusScreen() {
        super(Component.translatable("screen.portalgun.title"));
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
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (KeyBindings.OPEN_DISPLAY.matches(keyCode, scanCode)) {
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
        GunState.hover = hit(mouseX, mouseY);
        Component hint = Component.translatable("screen.portalgun.hint", KeyBindings.OPEN_DISPLAY.getTranslatedKeyMessage());
        g.drawCenteredString(this.font, hint, this.width / 2, this.height - 62, 0xFFD9B8FF);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int i = hit(mouseX, mouseY);
            if (i == 0) {
                ModNetwork.CHANNEL.sendToServer(new ToggleOverdrivePacket());
            } else if (i == 1) {
                ModNetwork.CHANNEL.sendToServer(new ClosePortalsPacket());
                GunState.violetActive = false;
                GunState.pinkActive = false;
            }
            if (i >= 0) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
