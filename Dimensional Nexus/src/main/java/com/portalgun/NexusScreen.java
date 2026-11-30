package com.portalgun;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Silahin dijital ekraninin buyuk, temiz arayuzu (varsayilan tus: R). */
public class NexusScreen extends Screen {
    private static final int PANEL_W = 184;
    private static final int PANEL_H = 156;

    private int left;
    private int top;

    public NexusScreen() {
        super(Component.translatable("screen.portalgun.title"));
    }

    @Override
    protected void init() {
        left = 14;
        top = (this.height - PANEL_H) / 2;
        int bx = left + 12;
        int bw = PANEL_W - 24;

        addRenderableWidget(Button.builder(Component.translatable("screen.portalgun.toggle_overdrive"),
                b -> ModNetwork.CHANNEL.sendToServer(new ToggleOverdrivePacket()))
                .bounds(bx, top + 84, bw, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.portalgun.close_portals"),
                b -> {
                    ModNetwork.CHANNEL.sendToServer(new ClosePortalsPacket());
                    GunState.violetActive = false;
                    GunState.pinkActive = false;
                }).bounds(bx, top + 108, bw, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.portalgun.close"),
                b -> onClose()).bounds(bx, top + 130, bw, 20).build());
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || PortalGunItem.heldGun(mc.player).isEmpty()) {
            onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false; // dunya akmaya devam eder, silah animasyonu gorunur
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
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        ItemStack gun = mc.player != null ? PortalGunItem.heldGun(mc.player) : ItemStack.EMPTY;
        boolean od = !gun.isEmpty() && PortalGunItem.isOverdrive(gun);
        boolean charging = !gun.isEmpty() && mc.player.getCooldowns().isOnCooldown(gun.getItem());
        boolean both = GunState.violetActive && GunState.pinkActive;

        g.fill(left, top, left + PANEL_W, top + PANEL_H, 0xCC140A24);
        g.renderOutline(left, top, PANEL_W, PANEL_H, od ? 0xFFFF4FC8 : 0xFF8A4DFF);
        g.drawCenteredString(this.font, this.title, left + PANEL_W / 2, top + 8, 0xFFE0C2FF);
        g.fill(left + 10, top + 20, left + PANEL_W - 10, top + 21, 0x668A4DFF);

        Component status = Component.translatable(charging ? "screen.portalgun.status.charging"
                : (both ? "screen.portalgun.status.live" : "screen.portalgun.status.ready"));
        int statusColor = charging ? 0xFFFFC857 : (both ? 0xFF78FFBE : 0xFFE0C2FF);
        int x = left + 14;
        g.drawString(this.font, Component.translatable("screen.portalgun.status", status), x, top + 28, statusColor);

        g.drawString(this.font, Component.translatable("screen.portalgun.violet", onlineText(GunState.violetActive)),
                x, top + 42, GunState.violetActive ? 0xFFB07CFF : 0xFF7B6A99);
        g.drawString(this.font, Component.translatable("screen.portalgun.pink", onlineText(GunState.pinkActive)),
                x, top + 54, GunState.pinkActive ? 0xFFFF6FD8 : 0xFF7B6A99);
        g.drawString(this.font, Component.translatable("screen.portalgun.overdrive",
                Component.translatable(od ? "screen.portalgun.on" : "screen.portalgun.off")),
                x, top + 66, od ? 0xFFFF4FC8 : 0xFF7B6A99);

        super.render(g, mouseX, mouseY, partialTick);
    }

    private static Component onlineText(boolean on) {
        return Component.translatable(on ? "screen.portalgun.online" : "screen.portalgun.offline");
    }
}
