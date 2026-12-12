package com.portalgun;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/**
 * Nexus Sword HUD'u. Yalnizca kilic ana elde iken cizilir. Tum degerler canli oyun verisidir
 * (can, zirh, aclik, yetenek bekleme sureleri, tus etiketleri). Tasarim "tasarim birimi" uzayinda cizilir ve
 * ekran boyutuna gore olceklenir; boylece farkli cozunurluk ve GUI olceklerinde bozulmaz.
 *
 * Yerlesim: sol ust = amblem + baslik, sag ust = durum paneli, ust orta = yetenek afisi (kullanilinca),
 * sol alt = bildirim, alt orta = 4 yetenek paneli (hotbar'in uzerinde), iki yanda can/zirh ve aclik cubuklari.
 */
public final class NexusHud {
    private static ResourceLocation tex(String name) {
        return new ResourceLocation(PortalGunMod.MODID, "textures/gui/" + name + ".png");
    }

    private static final ResourceLocation EMBLEM = tex("emblem");
    private static final ResourceLocation BAR_FRAME = tex("bar_frame");
    private static final ResourceLocation SLOT = tex("slot");
    private static final ResourceLocation SLOT_ACTIVE = tex("slot_active");
    private static final ResourceLocation BANNER = tex("banner");
    private static final ResourceLocation PANEL = tex("panel");
    private static final ResourceLocation TOAST = tex("toast");
    private static final ResourceLocation CHECK = tex("check");
    private static final ResourceLocation SWORD_ICON = tex("sword_icon");
    private static final ResourceLocation BAR_BACK = tex("bar_back");
    private static final ResourceLocation BAR_FILL = tex("bar_fill");
    private static final ResourceLocation ICON_HEART = tex("icon_heart");
    private static final ResourceLocation ICON_ARMOR = tex("icon_armor");
    private static final ResourceLocation ICON_FOOD = tex("icon_food");
    private static final char[] SLOT_KEYS = {'z', 'c', 'x', 'v'};

    private static final int BANNER_TICKS = 80;
    private static final int TOAST_TICKS = 70;

    private NexusHud() {
    }

    public static boolean holdingSword(Player player) {
        return player != null && player.getMainHandItem().getItem() instanceof NexusSwordItem;
    }

    public static void render(ForgeGui gui, GuiGraphics g, float partialTick, int sw, int sh) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null || mc.options.hideGui || player.isSpectator() || !holdingSword(player)) {
            return;
        }
        Font font = mc.font;
        double now = mc.level.getGameTime() + partialTick;
        float s = Mth.clamp(Math.min(sw / 560.0F, sh / 315.0F), 0.6F, 1.5F);
        float dw = sw / s;

        PoseStack ps = g.pose();
        ps.pushPose();
        ps.scale(s, s, 1.0F);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        drawTitle(g, font);
        drawStatusPanel(g, font, (int) dw);
        drawBanner(g, font, (int) dw, now);

        int barX = (int) ((dw - 164.0F) / 2.0F);
        int barY = (int) ((sh - 36.0F) / s - 44.0F);
        drawToast(g, font, (int) ((sh - 74.0F) / s), now);
        drawAbilityBar(g, font, barX, barY, now);
        if (mc.gameMode != null && mc.gameMode.canHurtPlayer()) {
            drawVitals(g, font, player, barX, barY, now);
        }

        RenderSystem.disableBlend();
        g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        ps.popPose();
    }

    // ------------------------------------------------------------------ sol ust: amblem + baslik

    private static void drawTitle(GuiGraphics g, Font font) {
        blit(g, EMBLEM, 2, 0, 36, 36, 512, 512);
        text(g, font, Component.translatable("hud.portalgun.subtitle"), 42, 7, 0xFFD9B8FF, 0.8F, true);
        Component title = Component.translatable("hud.portalgun.title").withStyle(ChatFormatting.BOLD, ChatFormatting.ITALIC);
        for (int[] o : new int[][] {{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {          // neon parlama
            text(g, font, title, 42 + o[0], 17 + o[1], 0x88B050FF, 1.6F, false);
        }
        text(g, font, title, 42, 17, 0xFFF0DEFF, 1.6F, false);
        g.fill(42, 36, 150, 37, 0xCCB050FF);
        g.fill(44, 38, 100, 39, 0x66B050FF);
    }

    // ------------------------------------------------------------------ sag ust: durum paneli

    private static void drawStatusPanel(GuiGraphics g, Font font, int dw) {
        int x = dw - 126;
        int y = 6;
        blit(g, PANEL, x, y, 120, 28, 480, 112);
        blit(g, SWORD_ICON, x + 4, y + 4, 20, 20, 80, 80);
        text(g, font, Component.translatable("item.portalgun.nexus_sword"), x + 28, y + 6, 0xFFFFFFFF, 0.9F, true);
        text(g, font, Component.translatable("hud.portalgun.status_active", 1), x + 28, y + 16, 0xFFD9B8FF, 0.8F, true);
    }

    // ------------------------------------------------------------------ ust orta: yetenek afisi

    private static void drawBanner(GuiGraphics g, Font font, int dw, double now) {
        double age = now - HudState.bannerStart;
        if (age < 0.0 || age > BANNER_TICKS) {
            return;
        }
        float in = (float) Math.min(1.0, age / 6.0);
        float out = age > BANNER_TICKS - 14 ? (float) ((BANNER_TICKS - age) / 14.0) : 1.0F;
        float alpha = Mth.clamp(in * out, 0.0F, 1.0F);
        int x = dw / 2 - 80;
        int y = 6 - (int) ((1.0F - (1.0F - (1.0F - in) * (1.0F - in))) * 16.0F);
        g.setColor(1.0F, 1.0F, 1.0F, alpha);
        blit(g, BANNER, x, y, 160, 40, 640, 160);
        g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        int a = ((int) (alpha * 255.0F)) << 24;
        int slot = HudState.bannerSlot;
        textCentered(g, font, Component.translatable("hud.portalgun.status_active", slot + 1), dw / 2, y + 7, a | 0xE0C2FF, 0.8F);
        textCentered(g, font, Component.translatable(slotName(slot)), dw / 2, y + 15, a | 0xFFFFFF, 1.5F);
        textCentered(g, font, Component.translatable(slotName(slot) + ".sub"), dw / 2, y + 29, a | 0xD9B8FF, 0.75F);
    }

    private static String slotName(int slot) {
        return "ability.portalgun." + SLOT_KEYS[Mth.clamp(slot, 0, 3)] + ".name";
    }

    // ------------------------------------------------------------------ sol alt: bildirim

    private static void drawToast(GuiGraphics g, Font font, int y, double now) {
        double age = now - HudState.toastStart;
        if (age < 0.0 || age > TOAST_TICKS) {
            return;
        }
        float in = (float) Math.min(1.0, age / 6.0);
        float out = age > TOAST_TICKS - 10 ? (float) ((TOAST_TICKS - age) / 10.0) : 1.0F;
        float alpha = Mth.clamp(out, 0.0F, 1.0F);
        int x = -(int) ((1.0F - (1.0F - (1.0F - in) * (1.0F - in))) * 150.0F);
        g.setColor(1.0F, 1.0F, 1.0F, alpha);
        blit(g, TOAST, x, y, 140, 14, 560, 56);
        blit(g, CHECK, x + 4, y + 1, 12, 12, 48, 48);
        g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        int a = ((int) (alpha * 255.0F)) << 24;
        text(g, font, Component.translatable("hud.portalgun.ability_activated",
                Component.translatable(slotName(HudState.bannerSlot))), x + 20, y + 3, a | 0xFFFFFF, 0.9F, true);
    }

    // ------------------------------------------------------------------ alt orta: 4 yetenek paneli

    private static void drawAbilityBar(GuiGraphics g, Font font, int barX, int barY, double now) {
        blit(g, BAR_FRAME, barX, barY, 164, 44, 656, 176);
        for (int i = 0; i < HudState.SLOTS; i++) {
            int sx = barX + 25 + i * 29;
            int sy = barY + 9;
            double rem = HudState.remaining(i, now);
            boolean usable = i == NexusAbilities.SLOT_Z;          // C, X, V henuz kullanilamaz
            boolean ready = usable && rem <= 0.0;
            blit(g, ready ? SLOT_ACTIVE : SLOT, sx, sy, 26, 26, 104, 104);
            ResourceLocation icon = tex("ability_" + SLOT_KEYS[i] + (usable ? "" : "_dim"));
            blit(g, icon, sx + 1, sy + 1, 24, 24, 96, 96);

            if (rem > 0.0) {                                      // gercek sunucu bekleme suresi
                float frac = (float) Mth.clamp(rem / Math.max(HudState.cdTotal[i], 1), 0.0, 1.0);
                g.fill(sx + 2, sy + 2, sx + 24, sy + 2 + (int) (22 * frac), 0xB80A0418);
                double secs = rem / 20.0;
                String label = secs >= 10.0 ? String.valueOf((int) Math.ceil(secs)) : String.format("%.1f", secs);
                textCentered(g, font, Component.literal(label), sx + 13, sy + 9, 0xFFFFFFFF, 1.0F);
            } else if (!usable) {
                g.fill(sx + 2, sy + 2, sx + 24, sy + 24, 0x66000000); // kilitli panel hafifce kararir
            }

            // tus etiketi (Minecraft tus atamasindan; kontrollerden degisince otomatik guncellenir)
            Component key = KeyBindings.ABILITIES[i].getTranslatedKeyMessage();
            int kw = Math.max(10, (int) (font.width(key) * 0.9F) + 6);
            int kx = sx + 13 - kw / 2;
            int ky = sy + 25;
            g.fill(kx, ky, kx + kw, ky + 10, ready ? 0xE0301060 : 0xC0140A28);
            g.fill(kx, ky, kx + kw, ky + 1, ready ? 0xFFC890FF : 0xFF6A40A8);
            textCentered(g, font, key, sx + 13, ky + 1, ready ? 0xFFFFFFFF : 0xFFA890D0, 0.9F);
        }
    }

    // ------------------------------------------------------------------ can / zirh / aclik

    private static void drawVitals(GuiGraphics g, Font font, Player player, int barX, int barY, double now) {
        float hp = Mth.clamp(player.getHealth() / Math.max(player.getMaxHealth(), 1.0F), 0.0F, 1.0F);
        float armor = Mth.clamp(player.getArmorValue() / 20.0F, 0.0F, 1.0F);
        float food = Mth.clamp(player.getFoodData().getFoodLevel() / 20.0F, 0.0F, 1.0F);
        int hx = barX - 8 - 100;
        int hy = barY + 22;
        float pulse = hp < 0.3F ? 0.65F + 0.35F * Mth.sin((float) (now * 0.5)) : 1.0F;   // az canda nabiz

        drawBar(g, font, hx, hy - 15, armor, 0.62F, 0.70F, 1.0F, 1.0F, ICON_ARMOR,
                String.valueOf(player.getArmorValue()) + "/20");
        drawBar(g, font, hx, hy, hp, 1.0F, 0.28F, 0.55F, pulse, ICON_HEART,
                (int) Math.ceil(player.getHealth()) + "/" + (int) Math.ceil(player.getMaxHealth()));
        drawBar(g, font, barX + 164 + 8, hy, food, 1.0F, 0.75F, 0.30F, 1.0F, ICON_FOOD,
                player.getFoodData().getFoodLevel() + "/20");
    }

    private static void drawBar(GuiGraphics g, Font font, int x, int y, float frac, float r, float gr, float b, float a,
                                ResourceLocation icon, String value) {
        blit(g, BAR_BACK, x, y, 100, 10, 400, 40);
        int w = (int) (100 * frac);
        if (w > 0) {
            g.setColor(r, gr, b, a);
            g.blit(BAR_FILL, x, y, w, 10, 0.0F, 0.0F, (int) (400 * frac), 40, 400, 40);
            g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
        blit(g, icon, x - 13, y - 1, 12, 12, 48, 48);
        textCentered(g, font, Component.literal(value), x + 50, y + 1, 0xFFFFFFFF, 0.75F);
    }

    // ------------------------------------------------------------------ yardimcilar

    private static void blit(GuiGraphics g, ResourceLocation tex, int x, int y, int w, int h, int texW, int texH) {
        g.blit(tex, x, y, w, h, 0.0F, 0.0F, texW, texH, texW, texH);
    }

    private static void text(GuiGraphics g, Font font, Component c, int x, int y, int color, float scale, boolean shadow) {
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(x, y, 0.0F);
        ps.scale(scale, scale, 1.0F);
        g.drawString(font, c, 0, 0, color, shadow);
        ps.popPose();
    }

    private static void textCentered(GuiGraphics g, Font font, Component c, int cx, int y, int color, float scale) {
        text(g, font, c, cx - (int) (font.width(c) * scale / 2.0F), y, color, scale, true);
    }
}
