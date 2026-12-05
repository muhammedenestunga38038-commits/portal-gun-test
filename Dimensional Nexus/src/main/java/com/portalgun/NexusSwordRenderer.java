package com.portalgun;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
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

/**
 * Nexus Sword'u kodla cizer: gercek 3D kutulardan olusan uzun kristal namlu, sivri kabza, buyuk mor kristal,
 * iki ters donen enerji halkasi, kayan kristal parcaciklari ve ısıma. Item sprite'i gibi capraz (45 derece) durur;
 * boylece vanilla "handheld" display degerleri birinci/ucuncu sahista dogru calisir.
 *
 * Yerel koordinat: +X bicak yonu (kabza sonu x=0, uc x=23), Y genislik, Z kalinlik (merkez 0).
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

    private static final int BLACK = 0, DPURP = 1, MPURP = 2, BPURP = 3, NEON = 4, CRYS = 5, DGRAY = 6,
            STEEL = 7, WHITE = 8, DEEP = 9, CRYS2 = 10, VIOLET = 11;

    private static final float GRIP_X = 6.8F;     // kabzanin tutuldugu nokta (yerel x)
    private static final float PIVOT = 11.5F;     // yerel x ekseninin model merkezine oturdugu nokta

    private static float[] b(float x1, float y1, float z1, float x2, float y2, float z2, int cell) {
        return new float[] {x1, y1, z1, x2, y2, z2, cell};
    }

    // ---- Geometri listeleri: C = merkez, M = Y ekseninde aynalanir (iki yan)
    private static final List<float[]> SOLID_C = new ArrayList<>();
    private static final List<float[]> SOLID_M = new ArrayList<>();
    private static final List<float[]> GLOW_C = new ArrayList<>();
    private static final List<float[]> GLOW_M = new ArrayList<>();
    private static final List<float[]> DETAIL_C = new ArrayList<>();     // kucuk detaylar (3. sahista atlanir)
    private static final List<float[]> BLADE_EDGE_M = new ArrayList<>(); // iz (ghost) icin bicak kenarlari
    private static final List<float[]> BLADE_FULLER_C = new ArrayList<>();

    static {
        // ---------------- bicak: 9 dilim, uca dogru incelir; kenarlarda neon cizgi, ortada ince parlak olukk
        final float bx0 = 11.4F;
        final float seg = 1.2F;
        for (int i = 0; i < 9; i++) {
            float x0 = bx0 + i * seg;
            float x1 = x0 + seg + 0.06F;
            double f = i / 9.0;
            float w = (float) (2.15 * (1.0 - Math.pow(f, 1.7)) + 0.15);
            float t = (float) (0.85 - 0.5 * f);
            SOLID_C.add(b(x0, -(w - 0.5F), -t * 0.9F, x1, w - 0.5F, t * 0.9F, BLACK));          // govde
            SOLID_M.add(b(x0, w - 0.55F, -t * 0.5F, x1, w, t * 0.5F, DPURP));                   // egimli kenar
            float[] edge = b(x0, w - 0.22F, -0.2F, x1, w + 0.1F, 0.2F, NEON);                    // neon kenar
            GLOW_M.add(edge);
            BLADE_EDGE_M.add(edge);
            if (i < 7) {
                float[] fuller = b(x0, -0.15F, -(t * 0.9F + 0.04F), x1, 0.15F, t * 0.9F + 0.04F, BPURP);
                GLOW_C.add(fuller);
                BLADE_FULLER_C.add(fuller);
            }
        }
        SOLID_C.add(b(11.4F, -0.35F, -0.95F, 21.0F, 0.35F, 0.95F, DGRAY));                       // sirt
        SOLID_C.add(b(22.2F, -0.18F, -0.2F, 22.9F, 0.18F, 0.2F, DPURP));                         // sivri uc
        GLOW_C.add(b(22.6F, -0.12F, -0.14F, 23.3F, 0.12F, 0.14F, CRYS));                         // uc kristali
        float[][] facets = {{13.0F, 0.9F}, {15.0F, -0.8F}, {16.9F, 0.5F}, {18.6F, -0.35F}};
        for (float[] fc : facets) {                                                              // gomulu kristal yuzler
            GLOW_C.add(b(fc[0], fc[1] - 0.22F, 0.8F, fc[0] + 0.5F, fc[1] + 0.22F, 1.15F, CRYS2));
            GLOW_C.add(b(fc[0], fc[1] - 0.22F, -1.15F, fc[0] + 0.5F, fc[1] + 0.22F, -0.8F, CRYS2));
        }

        // ---------------- siperlik (karmasik sivri kabza kismi)
        SOLID_C.add(b(9.0F, -2.1F, -1.35F, 11.4F, 2.1F, 1.35F, DGRAY));                          // merkez yuva
        SOLID_C.add(b(9.2F, -2.3F, -1.0F, 11.2F, 2.3F, 1.0F, BLACK));
        SOLID_M.add(b(9.4F, 2.0F, -1.5F, 11.0F, 4.6F, 1.5F, BLACK));                             // kanat
        SOLID_M.add(b(10.0F, 4.2F, -1.25F, 11.8F, 5.6F, 1.25F, DGRAY));                          // yukari kivrilan boynuz
        SOLID_M.add(b(10.8F, 5.2F, -1.0F, 12.8F, 6.4F, 1.0F, DPURP));
        SOLID_M.add(b(12.2F, 5.9F, -0.7F, 13.8F, 6.6F, 0.7F, MPURP));                            // boynuz ucu
        SOLID_M.add(b(8.2F, 2.8F, -1.2F, 9.4F, 4.4F, 1.2F, BLACK));                              // asagi mahmuz
        SOLID_M.add(b(9.6F, 4.4F, -1.35F, 10.8F, 4.7F, 1.35F, STEEL));
        GLOW_M.add(b(9.6F, 2.2F, 1.5F, 10.8F, 4.2F, 1.64F, NEON));                               // kanat isik cizgileri
        GLOW_M.add(b(9.6F, 2.2F, -1.64F, 10.8F, 4.2F, -1.5F, NEON));
        DETAIL_C.add(b(8.6F, -1.5F, -1.05F, 9.0F, 1.5F, 1.05F, STEEL));

        // ---------------- sap
        SOLID_C.add(b(4.4F, -0.95F, -0.95F, 9.0F, 0.95F, 0.95F, BLACK));
        float[] bands = {5.0F, 6.6F, 8.2F};
        for (float x : bands) {
            SOLID_C.add(b(x, -1.08F, -1.08F, x + 0.4F, 1.08F, 1.08F, DPURP));
            GLOW_C.add(b(x + 0.4F, -1.12F, -1.12F, x + 0.52F, 1.12F, 1.12F, BPURP));             // mor isik vurgulari
        }

        // ---------------- topuz
        SOLID_C.add(b(2.6F, -1.5F, -1.5F, 4.4F, 1.5F, 1.5F, DGRAY));
        SOLID_C.add(b(2.0F, -1.0F, -1.0F, 2.6F, 1.0F, 1.0F, STEEL));
        SOLID_C.add(b(1.6F, -0.5F, -0.5F, 2.2F, 0.5F, 0.5F, BLACK));
        SOLID_M.add(b(3.0F, 1.5F, -0.6F, 4.0F, 2.3F, 0.6F, BLACK));
        DETAIL_C.add(b(3.2F, -1.62F, -0.6F, 3.8F, 1.62F, 0.6F, DPURP));
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack ps,
                             MultiBufferSource buffer, int light, int overlay) {
        Minecraft mc = Minecraft.getInstance();
        float partial = mc.getFrameTime();
        double now = mc.level != null ? mc.level.getGameTime() + partial : 0.0;
        boolean first = ctx.firstPerson();
        boolean third = ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        boolean ground = ctx == ItemDisplayContext.GROUND;
        boolean detail = !third;

        double ang = SwordState.ringAngle + SwordState.ringSpeed * partial;
        float pulse = 0.5F + 0.5F * Mth.sin((float) (now * 0.15));
        float castAng = (first || third) ? SwordState.angle(now) : 0.0F;
        float flare = (first || third) ? SwordState.flare(now) : 0.0F;
        float roll = (first || third) ? SwordState.roll(now) : 0.0F;
        float inten = Mth.clamp(0.72F + 0.2F * pulse + 0.25F * flare, 0.0F, 1.0F);
        float swing = (first && mc.player != null) ? mc.player.getAttackAnim(partial) : 0.0F;
        float trail = Mth.sin(swing * (float) Math.PI);

        ps.pushPose();
        ps.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);

        // Ozel saldiri animasyonu: kabzadan kurulur, one savrulur, yerine oturur (model uzayinda, elde sprite duzleminde)
        if (castAng != 0.0F) {
            float gx = 8.0F + (GRIP_X - PIVOT) * 0.7071F;
            ps.translate(gx, gx, 8.0F);
            ps.mulPose(Axis.ZP.rotationDegrees(castAng));
            ps.translate(-gx, -gx, -8.0F);
            float thrust = -castAng * 0.08F;
            ps.translate(thrust * 0.7071F, thrust * 0.7071F, 0.0F);
        }

        // Yerel cerceve: kilic sprite gibi capraz (45 derece), merkeze oturur
        ps.translate(8.0F, 8.0F, 8.0F);
        ps.mulPose(Axis.ZP.rotationDegrees(45.0F));
        ps.scale(0.94F, 0.94F, 0.94F);
        if (roll != 0.0F) {
            ps.mulPose(Axis.XP.rotationDegrees(roll)); // kendi ekseni etrafinda donus
        }
        ps.translate(-PIVOT, 0.0F, 0.0F);

        // ---------------- 1) kati geometri
        VertexConsumer solid = buffer.getBuffer(RenderType.entityCutoutNoCull(PALETTE));
        PoseStack.Pose pose = ps.last();
        drawList(solid, pose, SOLID_C, false, light, 1F, 1F, 1F, 1F);
        drawList(solid, pose, SOLID_M, false, light, 1F, 1F, 1F, 1F);
        drawList(solid, pose, SOLID_M, true, light, 1F, 1F, 1F, 1F);
        if (detail) {
            drawList(solid, pose, DETAIL_C, false, light, 1F, 1F, 1F, 1F);
        }
        // kabza merkezindeki kristal yuva cercevesi
        gem(ps, solid, 10.2F, 2.4F, 1.5F, DEEP, light, 1F, 1F, 1F, 1F);

        // ---------------- 2) parlayan parcalar
        VertexConsumer glow = buffer.getBuffer(RenderType.entityTranslucentEmissive(PALETTE));
        int full = LightTexture.FULL_BRIGHT;
        pose = ps.last();
        drawList(glow, pose, GLOW_C, false, full, inten, inten, inten, 1F);
        drawList(glow, pose, GLOW_M, false, full, inten, inten, inten, 1F);
        drawList(glow, pose, GLOW_M, true, full, inten, inten, inten, 1F);

        // buyuk mor kristal (kabzanin merkezi) + isima
        float gemPulse = 0.85F + 0.15F * pulse + 0.35F * flare;
        gem(ps, glow, 10.2F, 2.4F, 1.5F, BPURP, full, gemPulse, gemPulse, gemPulse, 0.95F);
        gem(ps, glow, 10.2F, 1.6F, 0.9F, WHITE, full, 1F, 1F, 1F, 0.95F);
        float haloHalf = 2.4F + 0.5F * pulse + 1.2F * flare;
        gem(ps, glow, 10.2F, haloHalf * 1.6F, haloHalf, VIOLET, full, 1F, 1F, 1F, 0.2F + 0.15F * flare);
        // topuz kristali
        gem(ps, glow, 0.6F, 2.6F, 0.85F, BPURP, full, gemPulse, gemPulse, gemPulse, 0.95F);
        gem(ps, glow, 0.6F, 1.2F, 0.5F, CRYS, full, 1F, 1F, 1F, 0.95F);

        // iki enerji halkasi: bicak ekseni etrafinda, farkli hiz ve yonde
        float expand = 1.0F + 0.35F * flare;
        ring(ps, glow, 15.0F, 3.0F * expand, (float) (ang % 360.0), 10, 0.55F, 1.4F, 0.34F, NEON, full, inten);
        ring(ps, glow, 17.8F, 2.3F * expand, (float) (-ang * 1.55 % 360.0 + 18.0), 8, 0.5F, 1.2F, 0.3F, BPURP, full, inten);

        // kilicin cevresinde suzulen kucuk mor kristal parcaciklari
        if (detail) {
            drawShards(glow, ps, now, full, inten, ground ? 14 : 9, ground ? 1.6F : 1.0F);
        }

        // savrulurken mor isik izi (hayalet bicak kenarlari)
        if (trail > 0.02F) {
            for (int k = 1; k <= 3; k++) {
                ps.pushPose();
                ps.translate(GRIP_X, 0.0F, 0.0F);
                ps.mulPose(Axis.ZP.rotationDegrees(k * 13.0F * trail));
                ps.translate(-GRIP_X, 0.0F, 0.0F);
                float a = trail * (0.55F - 0.15F * k);
                PoseStack.Pose gp = ps.last();
                drawList(glow, gp, BLADE_EDGE_M, false, full, 1F, 1F, 1F, a);
                drawList(glow, gp, BLADE_EDGE_M, true, full, 1F, 1F, 1F, a);
                drawList(glow, gp, BLADE_FULLER_C, false, full, 1F, 1F, 1F, a);
                ps.popPose();
            }
        }

        // yerdeyken: buyuk yavas nabiz atan hale
        if (ground) {
            float gh = 3.6F + 0.8F * pulse;
            gem(ps, glow, 11.0F, gh * 2.2F, gh, VIOLET, full, 1F, 1F, 1F, 0.14F + 0.08F * pulse);
        }

        ps.popPose();
    }

    /** Kristal: x ekseni etrafinda 45 derece dondurulmus uzun kutu. */
    private void gem(PoseStack ps, VertexConsumer vc, float cx, float len, float half, int cell, int light,
                     float r, float g, float bl, float a) {
        ps.pushPose();
        ps.translate(cx, 0.0F, 0.0F);
        ps.mulPose(Axis.XP.rotationDegrees(45.0F));
        box(vc, ps.last(), b(-len / 2.0F, -half, -half, len / 2.0F, half, half, cell), false, light, r, g, bl, a);
        ps.popPose();
    }

    private void drawShards(VertexConsumer vc, PoseStack ps, double now, int light, float inten, int count, float spread) {
        PoseStack.Pose pose = ps.last();
        for (int i = 0; i < count; i++) {
            double along = ((i * 1.37 + now * 0.05) % 14.0) / 14.0;      // 0..1 bicak boyunca yukari suzulur
            float x = 7.0F + (float) (along * 15.0);
            double a = now * 0.06 + i * 2.4;
            float rad = (2.4F + 0.5F * Mth.sin((float) (now * 0.11 + i))) * spread;
            float y = (float) Math.cos(a) * rad;
            float z = (float) Math.sin(a) * rad;
            float s = 0.2F + 0.12F * ((i * 37) % 10) / 10.0F;
            float fade = Mth.sin((float) (along * Math.PI));
            box(vc, pose, b(x - s, y - s, z - s, x + s, y + s, z + s, i % 3 == 0 ? WHITE : CRYS), false, light,
                    inten, inten, inten, 0.9F * fade);
        }
    }

    private static void drawList(VertexConsumer vc, PoseStack.Pose pose, List<float[]> list, boolean mirrorY,
                                 int light, float r, float g, float bl, float a) {
        for (float[] e : list) {
            box(vc, pose, e, mirrorY, light, r, g, bl, a);
        }
    }

    /** Bicak ekseni (X) etrafinda donen halka. */
    private static void ring(PoseStack ps, VertexConsumer vc, float x, float radius, float angle, int segs,
                             float axial, float tang, float rad, int cell, int light, float inten) {
        ps.pushPose();
        ps.translate(x, 0.0F, 0.0F);
        ps.mulPose(Axis.XP.rotationDegrees(angle));
        float[] seg = b(-axial / 2.0F, radius - rad / 2.0F, -tang / 2.0F, axial / 2.0F, radius + rad / 2.0F, tang / 2.0F, cell);
        for (int i = 0; i < segs; i++) {
            ps.pushPose();
            ps.mulPose(Axis.XP.rotationDegrees(360.0F * i / segs));
            box(vc, ps.last(), seg, false, light, inten, inten, inten, 0.9F);
            ps.popPose();
        }
        ps.popPose();
    }

    private static void box(VertexConsumer vc, PoseStack.Pose pose, float[] e, boolean mirrorY, int light,
                            float r, float g, float b, float a) {
        float x1 = e[0], y1 = e[1], z1 = e[2], x2 = e[3], y2 = e[4], z2 = e[5];
        int cell = (int) e[6];
        if (mirrorY) {
            float ny1 = -y2;
            float ny2 = -y1;
            y1 = ny1;
            y2 = ny2;
        }
        float u = ((cell % 4) * 4 + 2) / 16.0F;
        float v = ((cell / 4) * 4 + 2) / 16.0F;
        quad(vc, pose, x1, y2, z1, x2, y2, z1, x2, y2, z2, x1, y2, z2, 0, 1, 0, u, v, light, r, g, b, a);
        quad(vc, pose, x1, y1, z2, x2, y1, z2, x2, y1, z1, x1, y1, z1, 0, -1, 0, u, v, light, r, g, b, a);
        quad(vc, pose, x2, y1, z1, x2, y1, z2, x2, y2, z2, x2, y2, z1, 1, 0, 0, u, v, light, r, g, b, a);
        quad(vc, pose, x1, y1, z2, x1, y1, z1, x1, y2, z1, x1, y2, z2, -1, 0, 0, u, v, light, r, g, b, a);
        quad(vc, pose, x2, y1, z2, x1, y1, z2, x1, y2, z2, x2, y2, z2, 0, 0, 1, u, v, light, r, g, b, a);
        quad(vc, pose, x1, y1, z1, x2, y1, z1, x2, y2, z1, x1, y2, z1, 0, 0, -1, u, v, light, r, g, b, a);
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
