package com.portalgun;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Nexus Sword (v6): siyah / koyu mor, tirtikli, parlak damarli anime kilici.
 *
 * Model verisi NexusSwordModel'de (loft kayitlari: iki kesit arasi dikdortgen ya da elmas prizma); burada yuzlere
 * acilir. Sabit parcalar bir kez uretilir, her karede yalnizca canli parcalar (kristal nabzi, yorunge halkalari,
 * yildiz parlamasi, suzulen kristaller, savurma izi) yeniden hesaplanir.
 *
 * Yerel koordinat: +X bicak yonu (topuz ucu x=0, bicak ucu x=35.2), Y genislik, Z kalinlik (merkez 0).
 * Kilic sprite gibi capraz (45 derece) durur; boylece "handheld" display degerleri 1. ve 3. sahista dogru calisir.
 */
public class NexusSwordRenderer extends BlockEntityWithoutLevelRenderer {
    private static NexusSwordRenderer instance;

    public static NexusSwordRenderer getInstance() {
        if (instance == null) {
            Minecraft mc = Minecraft.getInstance();
            instance = new NexusSwordRenderer(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels());
        }
        return instance;
    }

    private NexusSwordRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet models) {
        super(dispatcher, models);
    }

    private static final ResourceLocation PALETTE =
            new ResourceLocation(PortalGunMod.MODID, "textures/item/nexus_sword_palette.png");

    // palet hucreleri (nexus_sword_palette.png, 4x4)
    private static final int BLACK = 0, DPURP = 1, BPURP = 3, NEON = 4, CRYS = 5, WHITE = 8, CRYS2 = 10, VIOLET = 11,
            PINK = 14, LAV = 15;

    private static final float GRIP_X = 7.3F;      // kabzanin tutuldugu nokta (yerel x)
    private static final float PIVOT = 12.0F;      // eldeyken yerel x ekseninin model merkezine oturdugu nokta
    private static final float CENTER = 17.6F;     // envanter/yer/cerceve icin kilicin ortasi
    private static final float CRYSTAL_X = 13.0F;  // buyuk kristalin merkezi

    // Birinci sahista kilici tutan standart Minecraft kolu (vanilla esyalarda kol cizilmez). false: kol cizilmez.
    private static final boolean SHOW_FIRST_PERSON_HAND = true;
    private static final float HAND_GRIP_X = 6.4F;     // elin kabzada tuttugu nokta (yerel x); yumruk siperligin altinda kalir

    // ---- sabit geometri: dortgen listeleri (her biri 16 sayi: 4 kose xyz, normal xyz, palet hucresi)
    private static final List<float[]> SOLID = new ArrayList<>();
    private static final List<float[]> DSOLID = new ArrayList<>();   // kucuk ayrintilar (3. sahista atlanir)
    private static final List<float[]> GLOW = new ArrayList<>();
    private static final List<float[]> DGLOW = new ArrayList<>();
    private static final List<float[]> GEM = new ArrayList<>();
    private static final List<float[]> TRAIL = new ArrayList<>();    // savurma izi icin bicak damar/kenar cizgileri

    static {
        float[] data = NexusSwordModel.data();
        float[] corner = new float[24];
        float[] quad = new float[16];
        for (int o = 0; o + NexusSwordModel.REC <= data.length; o += NexusSwordModel.REC) {
            int kind = (int) data[o];
            int cell = (int) data[o + 19];
            int layer = (int) data[o + 20];
            fillCorners(corner, kind, data, o + 1, o + 10);
            for (int f = 0; f < 6; f++) {
                if (buildFace(corner, f, quad, cell)) {
                    float[] q = quad.clone();
                    switch (layer) {
                        case 0 -> SOLID.add(q);
                        case 1 -> GLOW.add(q);
                        case 2 -> GEM.add(q);
                        case 3 -> DSOLID.add(q);
                        case 4 -> DGLOW.add(q);
                        default -> {
                            GLOW.add(q);
                            TRAIL.add(q);
                        }
                    }
                }
            }
        }
    }

    /** Iki kesit (kind 0 dikdortgen, 1 elmas) icin 8 kose: 0-3 ilk kesit, 4-7 ikinci kesit. */
    private static void fillCorners(float[] out, int kind, float[] d, int s0, int s1) {
        sectionCorners(out, 0, kind, d[s0], d[s0 + 1], d[s0 + 2], d[s0 + 3], d[s0 + 4], d[s0 + 5], d[s0 + 6], d[s0 + 7], d[s0 + 8]);
        sectionCorners(out, 12, kind, d[s1], d[s1 + 1], d[s1 + 2], d[s1 + 3], d[s1 + 4], d[s1 + 5], d[s1 + 6], d[s1 + 7], d[s1 + 8]);
    }

    private static void sectionCorners(float[] o, int off, int kind, float cx, float cy, float cz,
                                       float ax, float ay, float az, float bx, float by, float bz) {
        if (kind == 0) {
            put(o, off, cx + ax + bx, cy + ay + by, cz + az + bz);
            put(o, off + 3, cx + ax - bx, cy + ay - by, cz + az - bz);
            put(o, off + 6, cx - ax - bx, cy - ay - by, cz - az - bz);
            put(o, off + 9, cx - ax + bx, cy - ay + by, cz - az + bz);
        } else {
            put(o, off, cx + ax, cy + ay, cz + az);
            put(o, off + 3, cx + bx, cy + by, cz + bz);
            put(o, off + 6, cx - ax, cy - ay, cz - az);
            put(o, off + 9, cx - bx, cy - by, cz - bz);
        }
    }

    private static void put(float[] o, int i, float x, float y, float z) {
        o[i] = x;
        o[i + 1] = y;
        o[i + 2] = z;
    }

    /** f: 0-3 yan yuzler, 4 ilk kapak, 5 ikinci kapak. Alani sifir olan yuzler atlanir; normal dista kalacak sekilde. */
    private static boolean buildFace(float[] c, int f, float[] q, int cell) {
        int i0, i1, i2, i3;
        if (f < 4) {
            int j = (f + 1) % 4;
            i0 = f; i1 = j; i2 = 4 + j; i3 = 4 + f;
        } else if (f == 4) {
            i0 = 0; i1 = 1; i2 = 2; i3 = 3;
        } else {
            i0 = 4; i1 = 5; i2 = 6; i3 = 7;
        }
        int[] idx = {i0, i1, i2, i3};
        for (int k = 0; k < 4; k++) {
            q[k * 3] = c[idx[k] * 3];
            q[k * 3 + 1] = c[idx[k] * 3 + 1];
            q[k * 3 + 2] = c[idx[k] * 3 + 2];
        }
        float dx1 = q[6] - q[0], dy1 = q[7] - q[1], dz1 = q[8] - q[2];
        float dx2 = q[9] - q[3], dy2 = q[10] - q[4], dz2 = q[11] - q[5];
        float nx = dy1 * dz2 - dz1 * dy2;
        float ny = dz1 * dx2 - dx1 * dz2;
        float nz = dx1 * dy2 - dy1 * dx2;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1.0E-5F) {
            return false;
        }
        nx /= len;
        ny /= len;
        nz /= len;
        float cx = 0.0F, cy = 0.0F, cz = 0.0F;
        for (int k = 0; k < 8; k++) {
            cx += c[k * 3];
            cy += c[k * 3 + 1];
            cz += c[k * 3 + 2];
        }
        cx /= 8.0F;
        cy /= 8.0F;
        cz /= 8.0F;
        float qx = (q[0] + q[3] + q[6] + q[9]) / 4.0F - cx;
        float qy = (q[1] + q[4] + q[7] + q[10]) / 4.0F - cy;
        float qz = (q[2] + q[5] + q[8] + q[11]) / 4.0F - cz;
        if (nx * qx + ny * qy + nz * qz < 0.0F) {
            nx = -nx;
            ny = -ny;
            nz = -nz;
        }
        q[12] = nx;
        q[13] = ny;
        q[14] = nz;
        q[15] = cell;
        return true;
    }

    // ---- canli parcalar icin ortak ara bellekler (yalnizca cizim is parcacigi)
    private static final float[] DC = new float[24];
    private static final float[] DQ = new float[16];

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack ps,
                             MultiBufferSource buffer, int light, int overlay) {
        Minecraft mc = Minecraft.getInstance();
        float partial = mc.getFrameTime();
        double now = mc.level != null ? mc.level.getGameTime() + partial : 0.0;
        boolean first = ctx.firstPerson();
        boolean third = ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        boolean inHand = first || third;
        boolean ground = ctx == ItemDisplayContext.GROUND;
        boolean detail = !third;

        double ang = SwordState.ringAngle + SwordState.ringSpeed * partial;
        float pulse = 0.5F + 0.5F * Mth.sin((float) (now * 0.15));
        float castAng = inHand ? SwordState.angle(now) : 0.0F;
        float flare = inHand ? SwordState.flare(now) : 0.0F;
        float roll = inHand ? SwordState.roll(now) : 0.0F;
        float inten = Mth.clamp(0.74F + 0.2F * pulse + 0.25F * flare, 0.0F, 1.0F);
        float swing = (first && mc.player != null) ? mc.player.getAttackAnim(partial) : 0.0F;
        float trail = Mth.sin(swing * (float) Math.PI);

        ps.pushPose();
        ps.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
        // kilic yerel animasyonlarindan (yetenek donusu vb.) once: vanilla el/display donusumleri dahil cerceve
        Matrix4f viewBase = first ? new Matrix4f(ps.last().pose()) : null;

        // Ozel yetenek animasyonu: kabzadan kurulur, one savrulur, yerine oturur (sprite duzleminde)
        if (castAng != 0.0F) {
            float gx = 8.0F + (GRIP_X - PIVOT) * 0.7071F;
            ps.translate(gx, gx, 8.0F);
            ps.mulPose(Axis.ZP.rotationDegrees(castAng));
            ps.translate(-gx, -gx, -8.0F);
            float thrust = -castAng * 0.08F;
            ps.translate(thrust * 0.7071F, thrust * 0.7071F, 0.0F);
        }

        // Yerel cerceve: kilic sprite gibi capraz (45 derece). Eldeyse kabza, degilse kilicin ortasi merkeze oturur.
        ps.translate(8.0F, 8.0F, 8.0F);
        ps.mulPose(Axis.ZP.rotationDegrees(45.0F));
        float pivot = inHand ? PIVOT : CENTER;
        float fit = inHand ? 0.9F : (ground ? 0.8F : 0.5F);
        ps.scale(fit, fit, fit);
        if (roll != 0.0F) {
            ps.mulPose(Axis.XP.rotationDegrees(roll)); // kendi ekseni etrafinda donus
        }
        ps.translate(-pivot, 0.0F, 0.0F);

        int full = LightTexture.FULL_BRIGHT;

        // ---------------- 1) kati geometri (dunya isigi)
        VertexConsumer solid = buffer.getBuffer(RenderType.entityCutoutNoCull(PALETTE));
        PoseStack.Pose pose = ps.last();
        drawQuads(solid, pose, SOLID, light, 1F, 1F, 1F, 1F);
        if (detail) {
            drawQuads(solid, pose, DSOLID, light, 1F, 1F, 1F, 1F);
        }

        // ---------------- 2) parlayan parcalar (tam parlak, yari saydam)
        VertexConsumer glow = buffer.getBuffer(RenderType.entityTranslucentEmissive(PALETTE));
        drawQuads(glow, pose, GLOW, full, inten, inten, inten, 1F);
        if (detail) {
            drawQuads(glow, pose, DGLOW, full, inten, inten, inten, 0.9F);
        }
        float gemPulse = 0.88F + 0.12F * pulse + 0.35F * flare;
        drawQuads(glow, pose, GEM, full, gemPulse, gemPulse, gemPulse, 0.96F);

        // kristal isimasi: buyuk, yumusak mor elmas + dort uclu yildiz parlamasi
        float halo = 1.0F + 0.12F * pulse + 0.7F * flare;
        diamond(glow, pose, CRYSTAL_X - 3.6F * halo, CRYSTAL_X + 4.2F * halo, CRYSTAL_X, 2.5F * halo, 1.9F * halo, VIOLET, full,
                0.18F + 0.12F * flare);
        float starLen = 3.4F + 1.6F * flare + 0.5F * pulse;
        star(glow, pose, CRYSTAL_X, starLen, WHITE, full, 0.85F * inten);

        // yorunge halkalari: kristalin etrafinda ve bicak boyunca, farkli hizda ve yonde
        float expand = 1.0F + 0.35F * flare;
        hoop(ps, glow, CRYSTAL_X, 6.4F * expand, (float) (ang % 360.0), 16.0F, detail ? 22 : 14, 0.34F, NEON, full, inten);
        if (detail) {
            hoop(ps, glow, 19.6F, 4.0F * expand, (float) (-ang * 1.55 % 360.0 + 18.0), -12.0F, 18, 0.26F, BPURP, full, inten);
            hoop(ps, glow, 7.4F, 2.8F * expand, (float) (ang * 0.8 % 360.0 + 90.0), 10.0F, 14, 0.22F, CRYS2, full, inten);
        } else {
            hoop(ps, glow, 19.6F, 4.0F * expand, (float) (-ang * 1.55 % 360.0 + 18.0), -12.0F, 12, 0.26F, BPURP, full, inten);
        }

        // kilicin cevresinde suzulen kucuk kristal kiymiklari
        if (detail) {
            drawShards(glow, ps, now, full, inten, ground ? 14 : 9, ground ? 1.6F : 1.0F);
        }

        // savrulurken mor isik izi (hayalet bicak damarlari)
        if (trail > 0.02F) {
            for (int k = 1; k <= 3; k++) {
                ps.pushPose();
                ps.translate(GRIP_X, 0.0F, 0.0F);
                ps.mulPose(Axis.ZP.rotationDegrees(k * 13.0F * trail));
                ps.translate(-GRIP_X, 0.0F, 0.0F);
                drawQuads(glow, ps.last(), TRAIL, full, 1F, 1F, 1F, trail * (0.5F - 0.13F * k));
                ps.popPose();
            }
        }

        // yerdeyken: buyuk yavas nabiz atan hale
        if (ground) {
            float gh = 4.0F + 0.8F * pulse;
            diamond(glow, pose, 12.0F - gh * 3.0F, 12.0F + gh * 3.0F, 12.0F, gh * 1.2F, gh * 0.8F, VIOLET, full,
                    0.13F + 0.08F * pulse);
        }

        ps.popPose();

        // birinci sahis: kabzayi saran el ve kol (kilic cizimi bittikten sonra, ayri bir poz yigininda)
        if (viewBase != null && SHOW_FIRST_PERSON_HAND) {
            renderHand(viewBase, swing, buffer, light, ctx == ItemDisplayContext.FIRST_PERSON_LEFT_HAND);
        }
    }

    /** Sallanma olmayan son karedeki "yerel kilic cercevesi -> kamera" matrisi (elin duruş referansi). */
    private static Matrix4f restView;

    /**
     * Standart Minecraft birinci sahis kolu: vanilla'nin bos elde cizdigi kolla AYNI geometri, ayni olcek (1.0) ve ayni
     * duruş (ItemInHandRenderer.renderPlayerArm donusum dizisi, sallanmasiz hali). Tek fark, kolun yumrugunun
     * kilicin kabzasina oturacak sekilde kaydirilmasi; saldirida kol kilicla birlikte rijit hareket eder.
     * Oyuncunun kendi skini ve kol rengi kullanilir (PlayerRenderer.renderRightHand / renderLeftHand).
     */
    private static void renderHand(Matrix4f viewBase, float swing, MultiBufferSource buffer, int light, boolean left) {
        Minecraft mc = Minecraft.getInstance();
        AbstractClientPlayer player = mc.player;
        if (player == null || player.isInvisible()) {
            return;
        }
        EntityRenderer<?> renderer = mc.getEntityRenderDispatcher().getRenderer(player);
        if (!(renderer instanceof PlayerRenderer playerRenderer)) {
            return;
        }
        if (swing <= 0.0F || restView == null) {
            restView = new Matrix4f(viewBase);          // sallanmiyorken her kare guncellenir (esya kalkarken de elle birlikte gider)
        }
        float f = left ? -1.0F : 1.0F;

        // dinlenme halinde kabzanin kamera uzayindaki yeri ve vanilla kolun yumruk merkezi
        Matrix4f local = new Matrix4f().translate(8.0F, 8.0F, 8.0F).rotateZ((float) Math.toRadians(45.0))
                .scale(0.9F).translate(-PIVOT, 0.0F, 0.0F);
        Vector3f grip = new Matrix4f(restView).mul(local).transformPosition(HAND_GRIP_X, 0.0F, 0.0F, new Vector3f());
        Matrix4f vanilla = new Matrix4f().translate(f * 0.64000005F, -0.6F, -0.71999997F)
                .rotateY((float) Math.toRadians(f * 45.0)).translate(f * -1.0F, 3.6F, 3.5F)
                .rotateZ((float) Math.toRadians(f * 120.0)).rotateX((float) Math.toRadians(200.0))
                .rotateY((float) Math.toRadians(f * -135.0)).translate(f * 5.6F, 0.0F, 0.0F);
        // kol kutusunun alt 4 px'i (el) ortasi; sol kolda ayna
        Vector3f fist = vanilla.transformPosition(-f * 0.375F, 0.625F, 0.0F, new Vector3f());
        Vector3f shift = grip.sub(fist, new Vector3f());

        // sallanirken: dinlenme cercevesinden simdiki cerceveye rijit donusum (donme + oteleme)
        Matrix4f rigid = new Matrix4f(viewBase).mul(new Matrix4f(restView).invert());
        Vector3f t = rigid.getTranslation(new Vector3f());
        Quaternionf q = rigid.getUnnormalizedRotation(new Quaternionf());

        PoseStack arm = new PoseStack();
        arm.translate(t.x, t.y, t.z);
        arm.mulPose(q);
        arm.translate(shift.x, shift.y, shift.z);
        // --- ItemInHandRenderer.renderPlayerArm (1.20.1), sallanma ve esya kalkma terimleri sifir ---
        arm.translate(f * 0.64000005F, -0.6F, -0.71999997F);
        arm.mulPose(Axis.YP.rotationDegrees(f * 45.0F));
        arm.translate(f * -1.0F, 3.6F, 3.5F);
        arm.mulPose(Axis.ZP.rotationDegrees(f * 120.0F));
        arm.mulPose(Axis.XP.rotationDegrees(200.0F));
        arm.mulPose(Axis.YP.rotationDegrees(f * -135.0F));
        arm.translate(f * 5.6F, 0.0F, 0.0F);
        if (left) {
            playerRenderer.renderLeftHand(arm, buffer, light, player);
        } else {
            playerRenderer.renderRightHand(arm, buffer, light, player);
        }
    }

    // ------------------------------------------------------------------ canli parca yardimcilari

    /** Elmas: x0'dan x1'e, belly'de en genis (hw x ht). */
    private void diamond(VertexConsumer vc, PoseStack.Pose pose, float x0, float x1, float belly, float hw, float ht,
                         int cell, int light, float alpha) {
        loft(vc, pose, 1, x0, 0, 0, 0.01F, 0, 0, 0, 0, 0.01F, belly, 0, 0, 0, hw, 0, 0, 0, ht, cell, light, 1F, 1F, 1F, alpha);
        loft(vc, pose, 1, belly, 0, 0, 0, hw, 0, 0, 0, ht, x1, 0, 0, 0, 0.01F, 0, 0, 0, 0.01F, cell, light, 1F, 1F, 1F, alpha);
    }

    /** Uc boyutlu dort uclu yildiz: bicak ekseni ve iki yan eksen boyunca ince, uclari sivri serit (xy ve xz duzlemleri). */
    private void star(VertexConsumer vc, PoseStack.Pose pose, float cx, float len, int cell, int light, float alpha) {
        float t = 0.1F;
        float w = 0.32F;
        float e = 0.02F;
        for (int s = -1; s <= 1; s += 2) {
            // bicak yonunde (x): xy duzleminde yassi ve xz duzleminde yassi
            loft(vc, pose, 0, cx, 0, 0, 0, w, 0, 0, 0, t, cx + s * len, 0, 0, 0, e, 0, 0, 0, e, cell, light, 1F, 1F, 1F, alpha);
            loft(vc, pose, 0, cx, 0, 0, 0, t, 0, 0, 0, w, cx + s * len, 0, 0, 0, e, 0, 0, 0, e, cell, light, 1F, 1F, 1F, alpha * 0.8F);
            // yanlara: y ve z yonunde
            loft(vc, pose, 0, cx, 0, 0, w, 0, 0, 0, 0, t, cx, s * len * 0.85F, 0, e, 0, 0, 0, 0, e, cell, light, 1F, 1F, 1F, alpha * 0.9F);
            loft(vc, pose, 0, cx, 0, 0, w, 0, 0, 0, t, 0, cx, 0, s * len * 0.6F, e, 0, 0, 0, e, 0, cell, light, 1F, 1F, 1F, alpha * 0.7F);
        }
    }

    /** Bicak ekseni (X) etrafinda donen, uclari incelen parlak halka (300 derece yay). */
    private void hoop(PoseStack ps, VertexConsumer vc, float x, float radius, float angle, float tilt, int segs,
                      float width, int cell, int light, float inten) {
        ps.pushPose();
        ps.translate(x, 0.0F, 0.0F);
        ps.mulPose(Axis.YP.rotationDegrees(tilt));
        ps.mulPose(Axis.XP.rotationDegrees(angle));
        PoseStack.Pose pose = ps.last();
        double span = Math.toRadians(300.0);
        for (int i = 0; i < segs; i++) {
            double a0 = span * i / segs;
            double a1 = span * (i + 1) / segs;
            float s = (i + 0.5F) / segs;
            float taper = (float) Math.pow(Mth.sin(s * (float) Math.PI), 0.65);
            float w = width * (0.35F + 0.65F * taper);
            float c0y = (float) Math.cos(a0) * radius, c0z = (float) Math.sin(a0) * radius;
            float c1y = (float) Math.cos(a1) * radius, c1z = (float) Math.sin(a1) * radius;
            float rn0y = (float) Math.cos(a0), rn0z = (float) Math.sin(a0);
            float rn1y = (float) Math.cos(a1), rn1z = (float) Math.sin(a1);
            float t = w * 0.45F;
            loft(vc, pose, 0, 0, c0y, c0z, 0, rn0y * w * 0.5F, rn0z * w * 0.5F, t, 0, 0,
                    0, c1y, c1z, 0, rn1y * w * 0.5F, rn1z * w * 0.5F, t, 0, 0,
                    cell, light, inten, inten, inten, 0.35F + 0.6F * taper);
        }
        ps.popPose();
    }

    private void drawShards(VertexConsumer vc, PoseStack ps, double now, int light, float inten, int count, float spread) {
        PoseStack.Pose pose = ps.last();
        for (int i = 0; i < count; i++) {
            double along = ((i * 1.37 + now * 0.05) % 14.0) / 14.0;      // 0..1 bicak boyunca yukari suzulur
            float x = 14.0F + (float) (along * 18.0);
            double a = now * 0.06 + i * 2.4;
            float rad = (3.4F + 0.5F * Mth.sin((float) (now * 0.11 + i))) * spread;
            float y = (float) Math.cos(a) * rad;
            float z = (float) Math.sin(a) * rad;
            float s = 0.32F + 0.2F * ((i * 37) % 10) / 10.0F;
            float fade = Mth.sin((float) (along * Math.PI));
            // sivri kristal kiymik: bicak yonunde uzun elmas
            loft(vc, pose, 1, x - s * 1.8F, y, z, 0.01F, 0, 0, 0, 0, 0.01F, x, y, z, 0, s * 0.55F, 0, 0, 0, s * 0.55F,
                    i % 3 == 0 ? WHITE : CRYS, light, inten, inten, inten, 0.9F * fade);
            loft(vc, pose, 1, x, y, z, 0, s * 0.55F, 0, 0, 0, s * 0.55F, x + s * 1.8F, y, z, 0.01F, 0, 0, 0, 0, 0.01F,
                    i % 3 == 0 ? WHITE : CRYS, light, inten, inten, inten, 0.9F * fade);
        }
    }

    // ------------------------------------------------------------------ dortgen ve prizma cizimi

    private static void drawQuads(VertexConsumer vc, PoseStack.Pose pose, List<float[]> list, int light,
                                  float r, float g, float b, float a) {
        for (float[] q : list) {
            float u = (((int) q[15] % 4) * 4 + 2) / 16.0F;
            float v = (((int) q[15] / 4) * 4 + 2) / 16.0F;
            for (int k = 0; k < 4; k++) {
                vertex(vc, pose, q[k * 3], q[k * 3 + 1], q[k * 3 + 2], q[12], q[13], q[14], u, v, light, r, g, b, a);
            }
        }
    }

    /** Tek bir prizma (kind 0 dikdortgen / 1 elmas) dogrudan cizilir (canli parcalar). */
    private static void loft(VertexConsumer vc, PoseStack.Pose pose, int kind,
                             float c0x, float c0y, float c0z, float a0x, float a0y, float a0z, float b0x, float b0y, float b0z,
                             float c1x, float c1y, float c1z, float a1x, float a1y, float a1z, float b1x, float b1y, float b1z,
                             int cell, int light, float r, float g, float b, float a) {
        sectionCorners(DC, 0, kind, c0x, c0y, c0z, a0x, a0y, a0z, b0x, b0y, b0z);
        sectionCorners(DC, 12, kind, c1x, c1y, c1z, a1x, a1y, a1z, b1x, b1y, b1z);
        float u = ((cell % 4) * 4 + 2) / 16.0F;
        float v = ((cell / 4) * 4 + 2) / 16.0F;
        for (int f = 0; f < 6; f++) {
            if (buildFace(DC, f, DQ, cell)) {
                for (int k = 0; k < 4; k++) {
                    vertex(vc, pose, DQ[k * 3], DQ[k * 3 + 1], DQ[k * 3 + 2], DQ[12], DQ[13], DQ[14], u, v, light, r, g, b, a);
                }
            }
        }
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
