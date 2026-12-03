package com.portalgun;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Nexus Blaster modelini kodla cizer: gercek 3D kutular (govde, ray, vida, panel, havalandirma),
 * donen enerji cekirdegi, donen enerji halkalari ve ust panel. Hepsi dinamik oldugu icin sabit JSON modeli
 * yerine BEWLR kullanilir.
 *
 * Koordinatlar "silah uzayinda" (0-16 birim): namlu +X, ust +Y, genislik Z (merkez z=8).
 *
 * Ust panel: normalde sadece temiz LED gostergeler gosterir. R tusuna basilinca silah kameraya yaklasir,
 * panel yuzunu oyuncuya doner ve uzerindeki dugmeler (Overdrive / Portallari Kapat) buyuk, okunur ve
 * tiklanabilir olur (tiklama NexusScreen'de, dugme konumlari burada ekrana yansitilip GunState'e yazilir).
 */
public class PortalGunRenderer extends BlockEntityWithoutLevelRenderer {
    private static PortalGunRenderer instance;

    public static PortalGunRenderer getInstance() {
        if (instance == null) {
            Minecraft mc = Minecraft.getInstance();
            instance = new PortalGunRenderer(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels());
        }
        return instance;
    }

    private PortalGunRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet models) {
        super(dispatcher, models);
    }

    private static final ResourceLocation PALETTE =
            new ResourceLocation(PortalGunMod.MODID, "textures/item/portal_gun_palette.png");

    // Palet hucreleri (portal_gun_palette.png, 4x4 piksellik hucreler)
    private static final int BLACK = 0, DGRAY = 1, PURPLE = 2, LIGHT = 3, MID = 4, GRAY = 5, STEEL = 6,
            SCREW = 7, PINK = 8, DEEP = 9, SCREEN = 10, MAGENTA = 11, MINT = 14, AMBER = 15;

    private static final float CY = 9.4F; // namlu ekseni y
    private static final float CZ = 8.0F; // namlu ekseni z
    private static final float PY = 11.84F; // ust panel yuzeyi

    // Ust panel duzeni (x = ileri/ekranda yukari, z = sag/ekranda sag). Dugmeler: {x0, x1, z0, z1}
    private static final float[][] BTN = {
        {2.45F, 2.90F, 6.45F, 9.55F},  // 0: Overdrive ac/kapat
        {1.96F, 2.41F, 6.45F, 9.55F},  // 1: Portallari kapat
        {1.47F, 1.92F, 6.45F, 9.55F},  // 2: Ekrani kapat
    };

    /** Panel metinleri icin: yerel (sag, yukari, normal) -> silah uzayi (+Z, +X, +Y). */
    private static final Matrix4f TEXT_PLANE = new Matrix4f(
            0, 0, 1, 0,
            1, 0, 0, 0,
            0, 1, 0, 0,
            0, 0, 0, 1);

    /** Inceleme pozunda silah birimi basina gorunum uzayi olcegi (panel ekranda ~%40 yer kaplar). */
    private static final float INSPECT_SCALE = 2.5F / 16.0F;

    private static float[] b(float x1, float y1, float z1, float x2, float y2, float z2, int cell) {
        return new float[] {x1, y1, z1, x2, y2, z2, cell};
    }

    // ---- Kati parcalar (merkez, her zaman)
    private static final float[][] CENTER_SOLID = {
        b(2.0F, 8.0F, 6.4F, 6.8F, 11.0F, 9.6F, DGRAY),     // govde arka
        b(9.4F, 8.0F, 6.4F, 13.0F, 11.0F, 9.6F, DGRAY),    // govde on
        b(6.8F, 10.5F, 6.4F, 9.4F, 11.0F, 9.6F, DGRAY),    // cekirdek odasi ust
        b(6.8F, 8.0F, 6.4F, 9.4F, 8.5F, 9.6F, DGRAY),      // cekirdek odasi alt
        b(0.8F, 7.2F, 6.1F, 2.0F, 11.6F, 9.9F, BLACK),     // arka blok
        b(0.4F, 8.0F, 6.6F, 0.8F, 10.8F, 9.4F, DGRAY),     // arka kapak
        b(1.0F, 11.0F, 6.0F, 4.6F, 11.7F, 10.0F, BLACK),   // panel yuvasi
        b(1.0F, 11.7F, 6.0F, 4.6F, 11.9F, 6.3F, STEEL),    // panel cercevesi
        b(1.0F, 11.7F, 9.7F, 4.6F, 11.9F, 10.0F, STEEL),
        b(1.0F, 11.7F, 6.3F, 1.2F, 11.9F, 9.7F, STEEL),
        b(4.4F, 11.7F, 6.3F, 4.6F, 11.9F, 9.7F, STEEL),
        b(1.2F, 11.7F, 6.3F, 4.4F, 11.8F, 9.7F, SCREEN),   // panel zemini
        b(13.0F, 7.6F, 6.2F, 14.6F, 11.2F, 9.8F, BLACK),   // namlu yuvasi
        b(14.6F, 8.0F, 6.6F, 15.8F, 10.8F, 9.4F, DGRAY),   // namlu kilifi
        b(15.8F, 8.3F, 6.9F, 16.2F, 10.5F, 9.1F, BLACK),   // namlu agzi
        b(13.4F, 11.2F, 7.2F, 14.2F, 11.5F, 8.8F, STEEL),  // ust stabilizator
        b(13.2F, 7.2F, 7.2F, 14.4F, 7.6F, 8.8F, STEEL),    // alt stabilizator
        b(4.4F, 6.4F, 6.5F, 11.4F, 8.0F, 9.5F, GRAY),      // on tutamak
        b(5.0F, 5.8F, 7.2F, 10.6F, 6.4F, 8.8F, BLACK),     // aksesuar rayi
        b(2.4F, 3.4F, 6.8F, 5.6F, 8.0F, 9.2F, DGRAY),      // kabza ust
        b(1.8F, 1.2F, 6.8F, 4.8F, 3.4F, 9.2F, BLACK),      // kabza orta
        b(1.2F, 0.2F, 6.5F, 5.2F, 1.2F, 9.5F, STEEL),      // kabza taban
        b(5.5F, 3.6F, 7.3F, 9.8F, 4.4F, 8.7F, STEEL),      // tetik korumasi alt
        b(9.0F, 4.4F, 7.3F, 9.8F, 6.4F, 8.7F, STEEL),      // tetik korumasi on
        b(6.6F, 4.4F, 7.7F, 7.2F, 6.4F, 8.3F, BLACK),      // tetik
    };

    // ---- Yalnizca detayli gorunumlerde (1. sahis / envanter / cerceve)
    private static final float[][] CENTER_DETAIL = buildCenterDetail();

    private static float[][] buildCenterDetail() {
        java.util.List<float[]> l = new java.util.ArrayList<>();
        float[] grooveY = {4.4F, 5.4F, 6.4F};
        for (float y : grooveY) {                      // kabza girintileri
            l.add(b(5.6F, y, 7.2F, 5.75F, y + 0.3F, 8.8F, BLACK));
        }
        return l.toArray(new float[0][]);
    }

    // ---- Ust kizak (atista geriye kayan grup): ray + ray disleri + ray isik kanali
    private static final float[] SLIDE_RAIL = b(4.6F, 11.0F, 7.0F, 12.5F, 11.6F, 9.0F, GRAY);
    private static final float[] SLIDE_GLOW = b(5.0F, 11.62F, 7.8F, 12.5F, 11.7F, 8.2F, -1);
    private static final float[][] SLIDE_RIDGES = buildRidges();

    private static float[][] buildRidges() {
        java.util.List<float[]> l = new java.util.ArrayList<>();
        float[] ridgeX = {5.2F, 6.5F, 7.8F, 9.1F, 10.4F, 11.7F};
        for (float x : ridgeX) {
            l.add(b(x, 11.6F, 7.0F, x + 0.6F, 12.0F, 7.6F, STEEL));
            l.add(b(x, 11.6F, 8.4F, x + 0.6F, 12.0F, 9.0F, STEEL));
        }
        return l.toArray(new float[0][]);
    }

    // ---- Iki yanda da bulunan kati parcalar (+Z tanimli, -Z otomatik aynalanir)
    private static final float[][] SIDE_SOLID = {
        b(6.2F, 7.8F, 9.6F, 6.8F, 11.2F, 10.2F, BLACK),    // cekirdek penceresi cercevesi
        b(9.4F, 7.8F, 9.6F, 10.0F, 11.2F, 10.2F, BLACK),
        b(6.8F, 7.8F, 9.6F, 9.4F, 8.5F, 10.2F, BLACK),
        b(6.8F, 10.5F, 9.6F, 9.4F, 11.2F, 10.2F, BLACK),
        b(5.0F, 6.7F, 9.5F, 10.8F, 7.7F, 9.62F, DEEP),     // on tutamak paneli
        b(2.5F, 3.6F, 9.2F, 5.5F, 7.8F, 9.4F, DEEP),       // kabza panelleri
        b(2.0F, 1.4F, 9.2F, 4.6F, 3.4F, 9.4F, DEEP),
    };

    private static final float[][] SIDE_DETAIL = buildSideDetail();

    private static float[][] buildSideDetail() {
        java.util.List<float[]> l = new java.util.ArrayList<>();
        float[] ventX = {10.4F, 11.0F, 11.6F, 12.2F};
        for (float x : ventX) {                        // havalandirma yarliklari
            l.add(b(x, 8.7F, 9.6F, x + 0.3F, 10.3F, 9.7F, BLACK));
        }
        float[][] screws = {{3.2F, 10.5F}, {3.2F, 8.5F}, {5.6F, 10.5F}, {5.6F, 8.5F},
                {10.8F, 10.65F}, {10.8F, 8.35F}, {12.5F, 10.65F}, {12.5F, 8.35F}};
        for (float[] s : screws) {                     // vidalar
            l.add(b(s[0] - 0.25F, s[1] - 0.25F, 9.6F, s[0] + 0.25F, s[1] + 0.25F, 9.75F, SCREW));
        }
        float[][] hgScrews = {{5.4F, 7.2F}, {10.2F, 7.2F}};
        for (float[] s : hgScrews) {
            l.add(b(s[0] - 0.2F, s[1] - 0.2F, 9.62F, s[0] + 0.2F, s[1] + 0.2F, 9.75F, SCREW));
        }
        return l.toArray(new float[0][]);
    }

    // ---- Isik kanallari (parlayan, cell = enerji rengi; cell -1 => enerji rengi)
    private static final float[][] CENTER_GLOW = {
        b(14.6F, 10.8F, 7.4F, 15.8F, 10.9F, 8.6F, -1),     // namlu kilifi cizgileri
        b(14.6F, 7.9F, 7.4F, 15.8F, 8.0F, 8.6F, -1),
        b(16.2F, 8.8F, 7.4F, 16.35F, 10.0F, 8.6F, LIGHT),  // yayici
    };

    private static final float[][] SIDE_GLOW = {
        b(2.6F, 9.25F, 9.6F, 6.0F, 9.7F, 9.72F, -1),       // govde arka serit
        b(5.4F, 7.0F, 9.62F, 10.4F, 7.3F, 9.72F, -1),      // on tutamak serit
        b(3.4F, 1.6F, 9.4F, 3.7F, 7.4F, 9.5F, -1),         // kabza kanali
        b(6.8F, 8.5F, 9.6F, 9.4F, 8.6F, 10.2F, -1),        // cekirdek penceresi ic kenarlari
        b(6.8F, 10.4F, 9.6F, 9.4F, 10.5F, 10.2F, -1),
        b(6.8F, 8.6F, 9.6F, 6.9F, 10.4F, 10.2F, -1),
        b(9.3F, 8.6F, 9.6F, 9.4F, 10.4F, 10.2F, -1),
    };

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack ps,
                             MultiBufferSource buffer, int light, int overlay) {
        Minecraft mc = Minecraft.getInstance();
        float partial = mc.getFrameTime();
        double now = mc.level != null ? mc.level.getGameTime() + partial : 0.0;
        boolean od = PortalGunItem.isOverdrive(stack);
        boolean first = ctx.firstPerson();
        boolean third = ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        boolean detail = !third; // 3. sahista kucuk detaylar atlanir (performans)

        float fireK = GunState.fireKSmooth(now);
        float rk = GunState.recoilK(now, od);   // geri tepme (negatif = kisa one asiri salinim)
        float sk = GunState.slideK(now, od);    // ust kizak
        float flash = GunState.flashK(now);     // namlu patlamasi
        float odm = od ? 1.45F : 1.0F;          // Overdrive: daha sert ve genis hareket
        double ang = GunState.ringAngle + GunState.ringSpeed * partial;
        float pulse = 0.5F + 0.5F * Mth.sin((float) (now * 0.2));
        float inten = Mth.clamp(0.60F + 0.10F * pulse + (od ? 0.18F : 0.0F) + fireK * 0.35F, 0.0F, 1.0F);
        float tg = od ? 0.75F : 1.0F;
        float tb = od ? 0.95F : 1.0F;
        int energy = od ? PINK : PURPLE;

        float sa = first ? Mth.lerp(partial, GunState.screenAnimPrev, GunState.screenAnim) : 0.0F;
        float ease = sa * sa * (3.0F - 2.0F * sa);
        boolean inspecting = first && ease > 0.5F;

        ps.pushPose();
        ps.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);

        // R: silah kameraya yaklasir ve ust panel yuzunu oyuncuya doner (animasyonlu gecis)
        if (first && ease > 0.001F) {
            blendToInspect(ps, ease);
        }

        // Geri tepme: namlu hizlica geriye vurur, hafifce yukari kalkar, sonra yumusakca yerine doner
        if (Math.abs(rk) > 0.004F && !inspecting) {
            // geri vurus + hafif yukari kayma; namlu yukari kalkar; her atista hafif yana sapma (ardisik atislar farkli his verir)
            float side = GunState.lastFireTick % 2L == 0L ? 1.0F : -1.0F;
            ps.translate(-rk * odm * (first ? 1.9F : 1.0F), rk * odm * (first ? 0.25F : 0.15F), 0.0F);
            ps.translate(3.5F, 4.0F, 8.0F);
            ps.mulPose(Axis.ZP.rotationDegrees(rk * odm * (first ? 9.0F : 6.0F)));
            ps.mulPose(Axis.YP.rotationDegrees(rk * odm * (first ? 1.3F : 0.0F) * side));
            ps.translate(-3.5F, -4.0F, -8.0F);
        }

        // ---------------- 1) Kati geometri
        VertexConsumer solid = buffer.getBuffer(RenderType.entityCutoutNoCull(PALETTE));
        PoseStack.Pose pose = ps.last();
        for (float[] e : CENTER_SOLID) {
            box(solid, pose, e, 0, false, light, 1F, 1F, 1F, 1F);
        }
        // Ust kizak: atista hizla geriye kayar, sonra yumusakca yerine doner
        ps.pushPose();
        ps.translate(-sk * odm * 1.5F, 0.0F, 0.0F);
        PoseStack.Pose slidePose = ps.last();
        box(solid, slidePose, SLIDE_RAIL, 0, false, light, 1F, 1F, 1F, 1F);
        if (detail) {
            for (float[] e : SLIDE_RIDGES) {
                box(solid, slidePose, e, 0, false, light, 1F, 1F, 1F, 1F);
            }
        }
        ps.popPose();
        for (float[] e : SIDE_SOLID) {
            box(solid, pose, e, 0, false, light, 1F, 1F, 1F, 1F);
            box(solid, pose, e, 0, true, light, 1F, 1F, 1F, 1F);
        }
        if (detail) {
            for (float[] e : CENTER_DETAIL) {
                box(solid, pose, e, 0, false, light, 1F, 1F, 1F, 1F);
            }
            for (float[] e : SIDE_DETAIL) {
                box(solid, pose, e, 0, false, light, 1F, 1F, 1F, 1F);
                box(solid, pose, e, 0, true, light, 1F, 1F, 1F, 1F);
            }
        }

        // Iki elle tutus (yalnizca 1. sahis, inceleme disinda)
        if (first && ease < 0.5F) {
            drawHands(ps, buffer, mc, ctx, light, now);
        }

        // ---------------- 2) Parlayan parcalar (tam parlaklik)
        VertexConsumer glow = buffer.getBuffer(RenderType.entityTranslucentEmissive(PALETTE));
        int full = LightTexture.FULL_BRIGHT;
        pose = ps.last();
        for (float[] e : CENTER_GLOW) {
            box(glow, pose, e, energy, false, full, inten, inten * tg, inten * tb, 1F);
        }
        ps.pushPose();
        ps.translate(-sk * odm * 1.5F, 0.0F, 0.0F);
        box(glow, ps.last(), SLIDE_GLOW, energy, false, full, inten, inten * tg, inten * tb, 1F);
        ps.popPose();
        for (float[] e : SIDE_GLOW) {
            box(glow, pose, e, energy, false, full, inten, inten * tg, inten * tb, 1F);
            box(glow, pose, e, energy, true, full, inten, inten * tg, inten * tb, 1F);
        }

        // Atis aninda namlu ucunda enerji parlamasi
        if (flash > 0.02F) {
            float f = (0.45F + 1.5F * flash) * (od ? 1.3F : 1.0F);
            box(glow, pose, b(17.2F - f, CY - f, CZ - f, 17.2F + f, CY + f, CZ + f, LIGHT), 0, false, full,
                    1F, 1F, 1F, 0.85F * flash);
            float g2 = f * 1.7F;
            box(glow, pose, b(17.0F - g2, CY - g2, CZ - g2, 17.0F + g2, CY + g2, CZ + g2, energy), 0, false, full,
                    inten, inten * tg, inten * tb, 0.28F * flash);
        }

        // Overdrive: namlu ucunda surekli nabiz atan pembe enerji
        if (od) {
            float f = 0.35F + 0.25F * pulse;
            box(glow, pose, b(17.0F - f, CY - f, CZ - f, 17.0F + f, CY + f, CZ + f, PINK), 0, false, full,
                    1F, 1F, 1F, 0.35F + 0.25F * pulse);
        }

        // Enerji cekirdegi: icte parlak kup + dista saydam kup, ters yonlerde doner
        float grow = 1.0F + 0.3F * fireK;
        float inner = 0.55F * grow * (0.9F + 0.1F * pulse);
        float outer = 0.95F * grow;
        ps.pushPose();
        ps.translate(8.1F, 9.5F, CZ);
        ps.mulPose(Axis.YP.rotationDegrees((float) (ang * 1.5 % 360.0)));
        ps.mulPose(Axis.XP.rotationDegrees((float) (ang * 0.8 % 360.0)));
        box(glow, ps.last(), b(-inner, -inner, -inner, inner, inner, inner, LIGHT), 0, false, full, 1F, 1F, 1F, 1F);
        ps.popPose();
        ps.pushPose();
        ps.translate(8.1F, 9.5F, CZ);
        ps.mulPose(Axis.YP.rotationDegrees((float) (-ang * 1.1 % 360.0)));
        ps.mulPose(Axis.ZP.rotationDegrees((float) (ang * 0.7 % 360.0)));
        box(glow, ps.last(), b(-outer, -outer, -outer, outer, outer, outer, energy), 0, false, full,
                inten, inten * tg, inten * tb, 0.38F + 0.3F * fireK);
        ps.popPose();

        // Hareketli halkalar: atista hafifce genisler
        float expand = 1.0F + 0.28F * Math.max(rk, 0.0F) * odm;
        ring(ps, glow, 13.8F, 2.55F * expand, (float) (ang % 360.0), 10, 0.5F, 1.0F, 0.35F, energy, full, inten, tg, tb);
        ring(ps, glow, 15.2F, 2.15F * expand, (float) (-ang * 1.35 % 360.0 + 22.5), 8, 0.5F, 1.1F, 0.3F, energy, full, inten, tg, tb);
        ring(ps, glow, 16.9F, 1.35F * expand, (float) (ang * 2.0 % 360.0), 6, 0.4F, 0.9F, 0.25F, LIGHT, full, inten, tg, tb);

        // ---------------- 3) Ust panel
        boolean charging = isCharging(mc, stack, now);
        boolean both = GunState.violetActive && GunState.pinkActive;
        pose = ps.last();
        drawPanelFlash(glow, pose, full, both);
        if (inspecting) {
            drawInspectPanel(glow, pose, od, full, now);
            if (ease > 0.9F) {
                for (int i = 0; i < GunState.BUTTONS; i++) {
                    captureRect(i, pose, BTN[i], mc);
                }
            } else {
                GunState.invalidateRects();
            }
            drawPanelText(ps, buffer, mc, od, charging, both);
        } else {
            if (first) {
                GunState.invalidateRects();
            }
            // Bosta: yazi yok, sadece temiz durum cubugu ve 3 LED
            int statusCell = charging ? AMBER : (both ? MINT : LIGHT);
            box(glow, pose, b(3.5F, 11.82F, 6.6F, 4.2F, 11.88F, 9.4F, statusCell), 0, false, full, 1F, 1F, 1F, 0.95F);
            drawPanelLeds(glow, pose, od, full, 2.3F, 3.1F);
        }

        ps.popPose();
    }

    /** Silah az once ateslendiyse (veya bekleme suresindeyse) "sarj oluyor". Paneldeki durumla senkron. */
    private static boolean isCharging(Minecraft mc, ItemStack stack, double now) {
        boolean cooldown = mc.player != null && mc.player.getCooldowns().isOnCooldown(stack.getItem());
        double sinceFire = now - GunState.lastFireTick;
        return cooldown || (sinceFire >= 0.0 && sinceFire < 5.0);
    }

    // ------------------------------------------------------------------ ust panel

    /** Violet / Pembe portal LED'leri ve (bosta) Overdrive LED'i. x0..x1 = LED satiri. */
    private void drawPanelLeds(VertexConsumer glow, PoseStack.Pose pose, boolean od, int full, float x0, float x1) {
        float v = GunState.violetActive ? 1.0F : 0.18F;
        float p = GunState.pinkActive ? 1.0F : 0.18F;
        box(glow, pose, b(x0, 11.82F, 6.5F, x1, 11.9F, 7.1F, PURPLE), 0, false, full, v, v, v, 1F);
        box(glow, pose, b(x0, 11.82F, 8.9F, x1, 11.9F, 9.5F, PINK), 0, false, full, p, p, p, 1F);
        float o = od ? 1.0F : 0.18F;
        box(glow, pose, b(x0, 11.82F, 7.7F, x1, 11.9F, 8.3F, od ? PINK : DEEP), 0, false, full, o, o, o, 1F);
    }

    /** Portal durumu degisince (acilinca) panelin kenarinda kisa bir parlama. */
    private void drawPanelFlash(VertexConsumer glow, PoseStack.Pose pose, int full, boolean both) {
        long dt = System.currentTimeMillis() - GunState.stateChangeMs;
        if (dt < 0L || dt > 700L) {
            return;
        }
        float a = 1.0F - dt / 700.0F;
        int cell = both ? MINT : LIGHT;
        float t = 0.09F;
        box(glow, pose, b(4.31F, 11.82F, 6.3F, 4.4F, 11.92F, 9.7F, cell), 0, false, full, 1F, 1F, 1F, a);
        box(glow, pose, b(1.2F, 11.82F, 6.3F, 1.29F, 11.92F, 9.7F, cell), 0, false, full, 1F, 1F, 1F, a);
        box(glow, pose, b(1.29F, 11.82F, 6.3F, 4.31F, 11.92F, 6.3F + t, cell), 0, false, full, 1F, 1F, 1F, a);
        box(glow, pose, b(1.29F, 11.82F, 9.7F - t, 4.31F, 11.92F, 9.7F, cell), 0, false, full, 1F, 1F, 1F, a);
    }

    /** Inceleme paneli: portal satir LED'leri + 3 dugme. */
    private void drawInspectPanel(VertexConsumer glow, PoseStack.Pose pose, boolean od, int full, double now) {
        float v = GunState.violetActive ? 1.0F : 0.2F;
        float p = GunState.pinkActive ? 1.0F : 0.2F;
        box(glow, pose, b(3.65F, 11.82F, 6.5F, 3.93F, 11.9F, 6.9F, PURPLE), 0, false, full, v, v, v, 1F);
        box(glow, pose, b(3.29F, 11.82F, 6.5F, 3.57F, 11.9F, 6.9F, PINK), 0, false, full, p, p, p, 1F);

        int hover = GunState.hover;
        double pressAge = now - GunState.pressTime;
        for (int i = 0; i < GunState.BUTTONS; i++) {
            boolean pressed = GunState.pressIndex == i && pressAge >= 0.0 && pressAge < 6.0;
            boolean hovered = hover == i;
            int cell;
            if (pressed) {
                cell = LIGHT;
            } else if (i == 0) {
                cell = od ? (hovered ? MAGENTA : PINK) : (hovered ? PURPLE : MID);
            } else if (i == 1) {
                cell = hovered ? PINK : DEEP;
            } else {
                cell = hovered ? GRAY : DGRAY;
            }
            button(glow, pose, BTN[i], cell, hovered, pressed, full);
        }
    }

    /** Dugme: zemin + (ustune gelince) parlak cerceve; basilinca hafifce kuculur ve beyazlar. */
    private void button(VertexConsumer glow, PoseStack.Pose pose, float[] r, int cell, boolean hovered,
                        boolean pressed, int full) {
        float in = pressed ? 0.06F : 0.0F;
        float x0 = r[0] + in;
        float x1 = r[1] - in;
        float z0 = r[2] + in;
        float z1 = r[3] - in;
        box(glow, pose, b(x0, 11.82F, z0, x1, 11.86F, z1, cell), 0, false, full, 1F, 1F, 1F, 0.97F);
        if (hovered || pressed) {
            float t = 0.06F;
            box(glow, pose, b(x0, 11.86F, z0, x1, 11.9F, z0 + t, LIGHT), 0, false, full, 1F, 1F, 1F, 1F);
            box(glow, pose, b(x0, 11.86F, z1 - t, x1, 11.9F, z1, LIGHT), 0, false, full, 1F, 1F, 1F, 1F);
            box(glow, pose, b(x0, 11.86F, z0 + t, x0 + t, 11.9F, z1 - t, LIGHT), 0, false, full, 1F, 1F, 1F, 1F);
            box(glow, pose, b(x1 - t, 11.86F, z0 + t, x1, 11.9F, z1 - t, LIGHT), 0, false, full, 1F, 1F, 1F, 1F);
        }
    }

    /** Panel metinleri (hepsi dil dosyalarindan: screen.portalgun.*). */
    private void drawPanelText(PoseStack ps, MultiBufferSource buffer, Minecraft mc, boolean od,
                               boolean charging, boolean both) {
        Font font = mc.font;
        float ty = 11.9F;

        // Durum: HAZIR / SARJ OLUYOR / PORTALLAR AKTIF
        String status = Component.translatable(charging ? "screen.portalgun.status.charging"
                : (both ? "screen.portalgun.status.live" : "screen.portalgun.status.ready")).getString();
        int statusColor = charging ? 0xFFFFC857 : (both ? 0xFF78FFBE : 0xFFE0C2FF);
        text(ps, buffer, font, status, 4.2F, ty, CZ, 3.0F, 0.34F, statusColor);

        // Mor / pembe portal durumu
        boolean v = GunState.violetActive;
        boolean p = GunState.pinkActive;
        String violet = Component.translatable("screen.portalgun.violet",
                Component.translatable(v ? "screen.portalgun.online" : "screen.portalgun.offline")).getString();
        String pink = Component.translatable("screen.portalgun.pink",
                Component.translatable(p ? "screen.portalgun.online" : "screen.portalgun.offline")).getString();
        text(ps, buffer, font, violet, 3.79F, ty, 8.3F, 2.5F, 0.28F, v ? 0xFFB07CFF : 0xFF8C7CAA);
        text(ps, buffer, font, pink, 3.43F, ty, 8.3F, 2.5F, 0.28F, p ? 0xFFFF6FD8 : 0xFF8C7CAA);

        // Aktif portal sayisi
        int count = GunState.activeCount();
        String countText = Component.translatable("screen.portalgun.count", count).getString();
        text(ps, buffer, font, countText, 3.09F, ty, CZ, 3.0F, 0.26F, count == 2 ? 0xFF78FFBE : 0xFFD9B8FF);

        // Dugme etiketleri
        String odLabel = Component.translatable("screen.portalgun.overdrive",
                Component.translatable(od ? "screen.portalgun.on" : "screen.portalgun.off")).getString();
        text(ps, buffer, font, odLabel, (BTN[0][0] + BTN[0][1]) / 2.0F, ty, CZ, 2.9F, 0.34F, 0xFFFFFFFF);
        text(ps, buffer, font, Component.translatable("screen.portalgun.close_portals").getString(),
                (BTN[1][0] + BTN[1][1]) / 2.0F, ty, CZ, 2.9F, 0.34F, 0xFFFFE8F5);
        text(ps, buffer, font, Component.translatable("screen.portalgun.close").getString(),
                (BTN[2][0] + BTN[2][1]) / 2.0F, ty, CZ, 2.9F, 0.34F, 0xFFE0E0F0);
    }

    /** Ust yuzeye yatik metin: soldan saga = +Z, yukari = +X (namlu yonu). Genislige VE yukseklige sigdirilir. */
    private static void text(PoseStack ps, MultiBufferSource buffer, Font font, String s, float xCenter,
                             float y, float zCenter, float maxWidth, float maxHeight, int color) {
        float w = font.width(s);
        if (w <= 0.0F) {
            return;
        }
        float scale = Math.min(maxWidth / w, maxHeight / 8.0F);
        ps.pushPose();
        ps.translate(xCenter + 4.0F * scale, y, zCenter - w * scale / 2.0F);
        ps.mulPoseMatrix(TEXT_PLANE);
        ps.scale(scale, -scale, scale);
        font.drawInBatch(s, 0.0F, 0.0F, color, false, ps.last().pose(), buffer,
                Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
        ps.popPose();
    }

    /** Dugmenin 4 kosesini ekrana yansitip GUI koordinatlarinda tiklama alani olarak kaydeder. */
    private static void captureRect(int index, PoseStack.Pose pose, float[] btn, Minecraft mc) {
        Matrix4f proj = RenderSystem.getProjectionMatrix();
        Matrix4f mv = pose.pose();
        float guiW = mc.getWindow().getGuiScaledWidth();
        float guiH = mc.getWindow().getGuiScaledHeight();
        float minX = Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        float[][] corners = {{btn[0], btn[2]}, {btn[0], btn[3]}, {btn[1], btn[3]}, {btn[1], btn[2]}};
        for (float[] c : corners) {
            Vector4f v = new Vector4f(c[0], 11.86F, c[1], 1.0F);
            mv.transform(v);
            proj.transform(v);
            if (v.w <= 1.0E-4F) {
                GunState.RECT_VALID[index] = false;
                return;
            }
            float gx = (v.x / v.w * 0.5F + 0.5F) * guiW;
            float gy = (1.0F - (v.y / v.w * 0.5F + 0.5F)) * guiH;
            minX = Math.min(minX, gx);
            maxX = Math.max(maxX, gx);
            minY = Math.min(minY, gy);
            maxY = Math.max(maxY, gy);
        }
        GunState.RECTS[index][0] = minX;
        GunState.RECTS[index][1] = minY;
        GunState.RECTS[index][2] = maxX;
        GunState.RECTS[index][3] = maxY;
        GunState.RECT_VALID[index] = true;
    }

    /**
     * Ust paneli kameraya cevirir ve ekran ortasina getirir.
     *
     * Hicbir eksen varsayimina dayanmaz: silahin mevcut (elde) donusumu m0 uzerinden panelin sag / yukari /
     * normal yonleri gorunum uzayinda olculur, sonra bu uc yon ekran eksenlerine (sag, yukari, kameraya) cevrilir.
     * Gecis, m0'dan inceleme pozuna "delta" donusumunun yumusakca uygulanmasidir (e = 0 -> m0, e = 1 -> inceleme).
     */
    private static void blendToInspect(PoseStack ps, float e) {
        Matrix4f m0 = new Matrix4f(ps.last().pose());

        Vector3f p0 = m0.transformPosition(new Vector3f(2.8F, PY, CZ));            // panel merkezi (gorunum uzayi)
        Vector3f r = m0.transformDirection(new Vector3f(0.0F, 0.0F, 1.0F)).normalize(); // yazi sagi
        Vector3f u = m0.transformDirection(new Vector3f(1.0F, 0.0F, 0.0F)).normalize(); // yazi yukarisi
        Vector3f n = r.cross(u, new Vector3f()).normalize();                          // panel normali
        Vector3f u2 = n.cross(r, new Vector3f()).normalize();

        // Sutunlari (r, u2, n) olan matrisin tersi: r -> +X (sag), u -> +Y (yukari), n -> +Z (kameraya)
        Matrix3f basis = new Matrix3f(r.x, r.y, r.z, u2.x, u2.y, u2.z, n.x, n.y, n.z);
        Quaternionf full = basis.transpose(new Matrix3f()).getNormalizedRotation(new Quaternionf());
        Quaternionf q = new Quaternionf().slerp(full, e);

        float curScale = m0.getScale(new Vector3f()).x;
        float factor = curScale > 1.0E-6F ? INSPECT_SCALE / curScale : 1.0F;
        float fs = 1.0F + (factor - 1.0F) * e;

        Vector3f pos = p0.lerp(new Vector3f(0.0F, -0.02F, -0.62F), e, new Vector3f());
        Matrix4f delta = new Matrix4f()
                .translate(pos)
                .rotate(q)
                .scale(fs)
                .translate(-p0.x, -p0.y, -p0.z);
        Matrix4f result = delta.mul(m0, new Matrix4f());

        ps.last().pose().set(result);
        ps.last().normal().set(new Matrix3f().rotation(result.getNormalizedRotation(new Quaternionf())));
    }

    // ------------------------------------------------------------------ eller

    private void drawHands(PoseStack ps, MultiBufferSource buffer, Minecraft mc, ItemDisplayContext ctx,
                           int light, double now) {
        if (mc.player == null) {
            return;
        }
        ResourceLocation skin = mc.player.getSkinTextureLocation();
        boolean slim = "slim".equals(mc.player.getModelName());
        boolean gunLeft = ctx == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        float m = gunLeft ? -1.0F : 1.0F;
        float breath = (float) Math.sin(now * 0.12) * 0.12F;
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(skin));
        // kavrama eli kabzayi sarar, destek eli on tutamagin altindan tutar
        arm(ps, vc, gunLeft, slim, 3.9F, 4.9F + breath, 8.0F, -0.8F, -0.55F, 0.35F * m, light);
        arm(ps, vc, !gunLeft, slim, 8.4F, 4.2F - breath, 8.0F, -0.7F, -0.5F, -0.55F * m, light);
    }

    /** Oyuncu kolunu (kaplama olmadan, ana katman) el noktasindan dir yonunde 12 birim cizer. */
    private static void arm(PoseStack ps, VertexConsumer vc, boolean left, boolean slim, float hx, float hy, float hz,
                            float dx, float dy, float dz, int light) {
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        dx /= len;
        dy /= len;
        dz /= len;
        int w = slim ? 3 : 4;
        int u0 = left ? 32 : 40;
        int v0 = left ? 48 : 16;
        float x1 = -w / 2.0F;
        float x2 = w / 2.0F;
        float y1 = 0.0F;   // el ucu
        float y2 = 12.0F;  // omuz
        float z1 = -2.0F;
        float z2 = 2.0F;

        ps.pushPose();
        ps.translate(hx, hy, hz);
        ps.mulPose(new Quaternionf().rotationTo(0.0F, 1.0F, 0.0F, dx, dy, dz));
        PoseStack.Pose pose = ps.last();
        skinQuad(vc, pose, x2, y2, z1, x1, y2, z1, x1, y1, z1, x2, y1, z1, 0, 0, -1, u0 + 4, v0 + 4, w, 12, light);
        skinQuad(vc, pose, x1, y2, z2, x2, y2, z2, x2, y1, z2, x1, y1, z2, 0, 0, 1, u0 + 8 + w, v0 + 4, w, 12, light);
        skinQuad(vc, pose, x1, y2, z1, x1, y2, z2, x1, y1, z2, x1, y1, z1, -1, 0, 0, u0, v0 + 4, 4, 12, light);
        skinQuad(vc, pose, x2, y2, z2, x2, y2, z1, x2, y1, z1, x2, y1, z2, 1, 0, 0, u0 + 4 + w, v0 + 4, 4, 12, light);
        skinQuad(vc, pose, x1, y2, z1, x2, y2, z1, x2, y2, z2, x1, y2, z2, 0, 1, 0, u0 + 4, v0, w, 4, light);
        skinQuad(vc, pose, x1, y1, z2, x2, y1, z2, x2, y1, z1, x1, y1, z1, 0, -1, 0, u0 + 4 + w, v0, w, 4, light);
        ps.popPose();
    }

    /** Dokudan (64x64 skin) bir dilimi dortgene kaplar: sol-ust, sag-ust, sag-alt, sol-alt. */
    private static void skinQuad(VertexConsumer vc, PoseStack.Pose pose,
                                 float ax, float ay, float az, float bx, float by, float bz,
                                 float cx, float cy, float cz, float dx, float dy, float dz,
                                 float nx, float ny, float nz, int tx, int ty, int tw, int th, int light) {
        float u0 = tx / 64.0F;
        float u1 = (tx + tw) / 64.0F;
        float v0 = ty / 64.0F;
        float v1 = (ty + th) / 64.0F;
        vertex(vc, pose, ax, ay, az, nx, ny, nz, u0, v0, light, 1F, 1F, 1F, 1F);
        vertex(vc, pose, bx, by, bz, nx, ny, nz, u1, v0, light, 1F, 1F, 1F, 1F);
        vertex(vc, pose, cx, cy, cz, nx, ny, nz, u1, v1, light, 1F, 1F, 1F, 1F);
        vertex(vc, pose, dx, dy, dz, nx, ny, nz, u0, v1, light, 1F, 1F, 1F, 1F);
    }

    // ------------------------------------------------------------------ geometri yardimcilari

    /** Namlu ekseni (X) etrafinda donen enerji halkasi: segmentlerden olusur. */
    private static void ring(PoseStack ps, VertexConsumer vc, float x, float radius, float angle, int segs,
                             float axial, float tang, float rad, int cell, int light,
                             float inten, float tg, float tb) {
        ps.pushPose();
        ps.translate(x, CY, CZ);
        ps.mulPose(Axis.XP.rotationDegrees(angle));
        float[] seg = b(-axial / 2.0F, radius - rad / 2.0F, -tang / 2.0F, axial / 2.0F, radius + rad / 2.0F, tang / 2.0F, cell);
        for (int i = 0; i < segs; i++) {
            ps.pushPose();
            ps.mulPose(Axis.XP.rotationDegrees(360.0F * i / segs));
            box(vc, ps.last(), seg, 0, false, light, inten, inten * tg, inten * tb, 0.9F);
            ps.popPose();
        }
        ps.popPose();
    }

    /**
     * Palet renginde tek renkli kutu. e[6] hucre; hucre -1 ise fallbackCell kullanilir.
     * mirror = Z ekseninde (z=8) aynala.
     */
    private static void box(VertexConsumer vc, PoseStack.Pose pose, float[] e, int fallbackCell, boolean mirror,
                            int light, float r, float g, float b, float a) {
        float x1 = e[0], y1 = e[1], z1 = e[2], x2 = e[3], y2 = e[4], z2 = e[5];
        int cell = (int) e[6];
        if (cell < 0) {
            cell = fallbackCell;
        }
        if (mirror) {
            float nz1 = 16.0F - z2;
            float nz2 = 16.0F - z1;
            z1 = nz1;
            z2 = nz2;
        }
        float u = ((cell % 4) * 4 + 2) / 16.0F;
        float v = ((cell / 4) * 4 + 2) / 16.0F;
        quad(vc, pose, x1, y2, z1, x2, y2, z1, x2, y2, z2, x1, y2, z2, 0, 1, 0, u, v, light, r, g, b, a);   // +Y
        quad(vc, pose, x1, y1, z2, x2, y1, z2, x2, y1, z1, x1, y1, z1, 0, -1, 0, u, v, light, r, g, b, a);  // -Y
        quad(vc, pose, x2, y1, z1, x2, y1, z2, x2, y2, z2, x2, y2, z1, 1, 0, 0, u, v, light, r, g, b, a);   // +X
        quad(vc, pose, x1, y1, z2, x1, y1, z1, x1, y2, z1, x1, y2, z2, -1, 0, 0, u, v, light, r, g, b, a);  // -X
        quad(vc, pose, x2, y1, z2, x1, y1, z2, x1, y2, z2, x2, y2, z2, 0, 0, 1, u, v, light, r, g, b, a);   // +Z
        quad(vc, pose, x1, y1, z1, x2, y1, z1, x2, y2, z1, x1, y2, z1, 0, 0, -1, u, v, light, r, g, b, a);  // -Z
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose pose,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float nx, float ny, float nz, float u, float v, int light,
                             float r, float g, float b, float a) {
        vertex(vc, pose, ax, ay, az, nx, ny, nz, u, v, light, r, g, b, a);
        vertex(vc, pose, bx, by, bz, nx, ny, nz, u, v, light, r, g, b, a);
        vertex(vc, pose, cx, cy, cz, nx, ny, nz, u, v, light, r, g, b, a);
        vertex(vc, pose, dx, dy, dz, nx, ny, nz, u, v, light, r, g, b, a);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z,
                               float nx, float ny, float nz, float u, float v, int light,
                               float r, float g, float b, float a) {
        vc.vertex(pose.pose(), x, y, z)
                .color(r, g, b, a)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(pose.normal(), nx, ny, nz)
                .endVertex();
    }
}
