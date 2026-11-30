package com.portalgun;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;

/**
 * Portal Gun 2.0 modelini kodla cizer: gercek 3D kutular (gövde, ray, vida, panel, havalandirma),
 * donen enerji cekirdegi, donen enerji halkalari ve dijital ekran. Hepsi dinamik oldugu icin
 * sabit JSON modeli yerine BEWLR kullanilir.
 *
 * Koordinatlar "silah uzayinda" (0-16 birim): namlu +X, ust +Y, genislik Z (merkez z=8).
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

    /** Dijital ekran atlasi (64x64): sol sutun Ingilizce, sag sutun Turkce kelimeler + gosterge kareleri. */
    private static final ResourceLocation SCREEN_TEX =
            new ResourceLocation(PortalGunMod.MODID, "textures/item/portal_screen.png");

    private static final ResourceLocation PALETTE =
            new ResourceLocation(PortalGunMod.MODID, "textures/item/portal_gun_palette.png");

    // Palet hucreleri (portal_gun_palette.png, 4x4 piksellik hucreler)
    private static final int BLACK = 0, DGRAY = 1, PURPLE = 2, LIGHT = 3, MID = 4, GRAY = 5, STEEL = 6,
            SCREW = 7, PINK = 8, DEEP = 9, SCREEN = 10, MAGENTA = 11;

    private static final float CY = 9.4F; // namlu ekseni y
    private static final float CZ = 8.0F; // namlu ekseni z

    private static float[] b(float x1, float y1, float z1, float x2, float y2, float z2, int cell) {
        return new float[] {x1, y1, z1, x2, y2, z2, cell};
    }

    // ---- Katı parçalar (merkez, her zaman)
    private static final float[][] CENTER_SOLID = {
        b(2.0F, 8.0F, 6.4F, 6.8F, 11.0F, 9.6F, DGRAY),     // govde arka
        b(9.4F, 8.0F, 6.4F, 13.0F, 11.0F, 9.6F, DGRAY),    // govde on
        b(6.8F, 10.5F, 6.4F, 9.4F, 11.0F, 9.6F, DGRAY),    // cekirdek odasi ust
        b(6.8F, 8.0F, 6.4F, 9.4F, 8.5F, 9.6F, DGRAY),      // cekirdek odasi alt
        b(0.8F, 7.2F, 6.1F, 2.0F, 11.6F, 9.9F, BLACK),     // arka blok
        b(0.4F, 8.0F, 6.6F, 0.8F, 10.8F, 9.4F, DGRAY),     // arka kapak
        b(1.0F, 11.0F, 6.0F, 4.6F, 11.7F, 10.0F, BLACK),   // ekran yuvasi
        b(1.0F, 11.7F, 6.0F, 4.6F, 11.9F, 6.3F, STEEL),    // ekran cercevesi
        b(1.0F, 11.7F, 9.7F, 4.6F, 11.9F, 10.0F, STEEL),
        b(1.0F, 11.7F, 6.3F, 1.2F, 11.9F, 9.7F, STEEL),
        b(4.4F, 11.7F, 6.3F, 4.6F, 11.9F, 9.7F, STEEL),
        b(1.2F, 11.7F, 6.3F, 4.4F, 11.8F, 9.7F, SCREEN),   // ekran zemini
        b(4.6F, 11.0F, 7.0F, 12.5F, 11.6F, 9.0F, GRAY),    // ust ray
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
        float[] ridgeX = {5.2F, 6.5F, 7.8F, 9.1F, 10.4F, 11.7F};
        for (float x : ridgeX) {                       // ray disleri
            l.add(b(x, 11.6F, 7.0F, x + 0.6F, 12.0F, 7.6F, STEEL));
            l.add(b(x, 11.6F, 8.4F, x + 0.6F, 12.0F, 9.0F, STEEL));
        }
        float[] grooveY = {4.4F, 5.4F, 6.4F};
        for (float y : grooveY) {                      // kabza girintileri
            l.add(b(5.6F, y, 7.2F, 5.75F, y + 0.3F, 8.8F, BLACK));
        }
        return l.toArray(new float[0][]);
    }

    // ---- Iki yanda da bulunan katı parçalar (+Z tanimli, -Z otomatik aynalanir)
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

    // ---- Isik kanallari (parlayan, cell = enerji rengi; cell -1 => LIGHT)
    private static final float[][] CENTER_GLOW = {
        b(5.0F, 11.62F, 7.8F, 12.5F, 11.7F, 8.2F, -1),     // ust ray isik kanali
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

        float fireK = GunState.fireK(now);
        double ang = GunState.ringAngle + GunState.ringSpeed * partial;
        float pulse = 0.5F + 0.5F * Mth.sin((float) (now * 0.2));
        float inten = Mth.clamp(0.60F + 0.10F * pulse + (od ? 0.18F : 0.0F) + fireK * 0.35F, 0.0F, 1.0F);
        float tg = od ? 0.75F : 1.0F;
        float tb = od ? 0.95F : 1.0F;
        int energy = od ? PINK : PURPLE;

        ps.pushPose();
        ps.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);

        // Geri tepme: namlu arkaya kayar ve yukari kalkar (atis animasyonu)
        if (fireK > 0.0F) {
            ps.translate(-fireK * (first ? 1.2F : 0.7F), 0.0F, 0.0F);
            ps.translate(3.5F, 4.0F, 8.0F);
            ps.mulPose(Axis.ZP.rotationDegrees(fireK * (first ? 6.0F : 4.0F)));
            ps.translate(-3.5F, -4.0F, -8.0F);
        }

        // Dijital ekran acikken: silah kameraya yaklasir ve ust ekrani gosterecek sekilde egilir
        float sa = Mth.lerp(partial, GunState.screenAnimPrev, GunState.screenAnim);
        if (first && sa > 0.001F) {
            float e = sa * sa * (3.0F - 2.0F * sa);
            ps.translate(-6.0F * e, 3.0F * e, 0.0F);
            ps.translate(8.0F, 6.0F, 8.0F);
            ps.mulPose(Axis.ZP.rotationDegrees(-45.0F * e));
            ps.translate(-8.0F, -6.0F, -8.0F);
        }

        // ---------------- 1) Katı geometri
        VertexConsumer solid = buffer.getBuffer(RenderType.entityCutoutNoCull(PALETTE));
        PoseStack.Pose pose = ps.last();
        for (float[] e : CENTER_SOLID) {
            box(solid, pose, e, 0, false, light, 1F, 1F, 1F, 1F);
        }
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

        // Iki elle tutus (yalnizca 1. sahis): kavrama eli kabzada, destek eli on tutamagin altinda
        if (first) {
            drawHands(ps, buffer, mc, ctx, light, now);
        }

        // ---------------- 2) Parlayan parcalar (tam parlaklik)
        VertexConsumer glow = buffer.getBuffer(RenderType.entityTranslucentEmissive(PALETTE));
        int full = LightTexture.FULL_BRIGHT;
        pose = ps.last();
        for (float[] e : CENTER_GLOW) {
            box(glow, pose, e, energy, false, full, inten, inten * tg, inten * tb, 1F);
        }
        for (float[] e : SIDE_GLOW) {
            box(glow, pose, e, energy, false, full, inten, inten * tg, inten * tb, 1F);
            box(glow, pose, e, energy, true, full, inten, inten * tg, inten * tb, 1F);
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

        // Hareketli halkalar (namlu ekseni etrafinda, farkli yonlerde/hizlarda)
        ring(ps, glow, 13.8F, 2.55F, (float) (ang % 360.0), 10, 0.5F, 1.0F, 0.35F, energy, full, inten, tg, tb);
        ring(ps, glow, 15.2F, 2.15F, (float) (-ang * 1.35 % 360.0 + 22.5), 8, 0.5F, 1.1F, 0.3F, energy, full, inten, tg, tb);
        ring(ps, glow, 16.9F, 1.35F, (float) (ang * 2.0 % 360.0), 6, 0.4F, 0.9F, 0.25F, LIGHT, full, inten, tg, tb);

        // ---------------- 3) Dijital ekran (yalnizca 1. sahis)
        if (first) {
            drawScreen(ps, buffer, mc, stack, now, od);
        }

        ps.popPose();
    }

    // ------------------------------------------------------------------ ekran

    /**
     * Yuksek kontrastli dijital ekran: yazilar duz renkli 5x7 piksel fontuyla atlasa onceden cizilidir
     * ve ekran yuzeyine buyuk, net kareler olarak bindirilir. Durum: READY / LIVE / WAIT (HAZIR / AKTIF / BEKLE),
     * mod: STD / OVRD, alttaki iki kare mor ve pembe portalin acik olup olmadigini gosterir.
     */
    private void drawScreen(PoseStack ps, MultiBufferSource buffer, Minecraft mc, ItemStack stack,
                            double now, boolean od) {
        String lang = mc.options.languageCode;
        boolean tr = lang != null && lang.toLowerCase().startsWith("tr");
        boolean charging = mc.player != null && mc.player.getCooldowns().isOnCooldown(stack.getItem());
        boolean both = GunState.violetActive && GunState.pinkActive;
        int statusRow = charging ? 2 : (both ? 1 : 0);
        int modeRow = od ? 4 : 3;
        int col = tr ? 32 : 0;
        boolean blink = ((int) (now / 6.0)) % 2 == 0;
        float modeAlpha = (od && !blink) ? 0.55F : 1.0F;

        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(SCREEN_TEX));
        PoseStack.Pose pose = ps.last();
        float y = 11.84F;
        screenQuad(vc, pose, 3.3F, 4.1F, 6.4F, 9.6F, col, statusRow * 8, 32, 8, y, 1.0F);
        screenQuad(vc, pose, 2.25F, 3.05F, 6.4F, 9.6F, col, modeRow * 8, 32, 8, y, modeAlpha);
        screenQuad(vc, pose, 1.35F, 2.0F, 6.9F, 7.55F, GunState.violetActive ? 0 : 8, 40, 8, 8, y, 1.0F);
        screenQuad(vc, pose, 1.35F, 2.0F, 8.45F, 9.1F, GunState.pinkActive ? 16 : 24, 40, 8, 8, y, 1.0F);
    }

    /** Ust yuzeye yatik atlas dilimi: soldan saga = +Z, yukari = +X (namlu yonu). */
    private static void screenQuad(VertexConsumer vc, PoseStack.Pose pose, float x0, float x1, float z0, float z1,
                                   int px, int py, int pw, int ph, float y, float alpha) {
        float u0 = px / 64.0F;
        float u1 = (px + pw) / 64.0F;
        float v0 = py / 64.0F;
        float v1 = (py + ph) / 64.0F;
        int full = LightTexture.FULL_BRIGHT;
        vertex(vc, pose, x0, y, z0, 0, 1, 0, u0, v1, full, 1F, 1F, 1F, alpha);
        vertex(vc, pose, x0, y, z1, 0, 1, 0, u1, v1, full, 1F, 1F, 1F, alpha);
        vertex(vc, pose, x1, y, z1, 0, 1, 0, u1, v0, full, 1F, 1F, 1F, alpha);
        vertex(vc, pose, x1, y, z0, 0, 1, 0, u0, v0, full, 1F, 1F, 1F, alpha);
    }

    // ------------------------------------------------------------------ eller

    private void drawHands(PoseStack ps, MultiBufferSource buffer, Minecraft mc, ItemDisplayContext ctx,
                           int light, double now) {
        if (mc.player == null) {
            return;
        }
        net.minecraft.resources.ResourceLocation skin = mc.player.getSkinTextureLocation();
        boolean slim = "slim".equals(mc.player.getModelName());
        boolean gunLeft = ctx == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        float m = gunLeft ? -1.0F : 1.0F;
        float breath = (float) Math.sin(now * 0.12) * 0.12F;
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(skin));
        // kavrama eli kabzayi sarar, destek eli on tutamagin altindan tutar
        arm(ps, vc, gunLeft, slim, 3.9F, 4.9F + breath, 8.0F, -0.8F, -0.55F, 0.35F * m, light);
        arm(ps, vc, !gunLeft, slim, 8.4F, 4.2F - breath, 8.0F, -0.7F, -0.5F, -0.55F * m, light);
    }

    /** Oyuncu kolunu (kaplama olmadan, ana katman) hand noktasindan dir yonunde 12 birim cizer. */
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
