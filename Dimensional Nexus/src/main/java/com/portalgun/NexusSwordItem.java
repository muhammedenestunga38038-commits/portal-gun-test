package com.portalgun;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.jetbrains.annotations.Nullable;

/**
 * Nexus Sword: efsanevi boyutsal kilic.
 * - Sol tik: normal saldiri (mor isik izi + vurus efektleri + sesler)
 * - Sag tik: Nexus Dalgasi (sunucuda islenen enerji dalgasi, bekleme suresi var)
 */
public class NexusSwordItem extends SwordItem {
    public NexusSwordItem(Properties properties) {
        super(NexusTier.INSTANCE, 3, -2.2F, properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            if (player.isShiftKeyDown() && level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.portalgun.shield_cooldown"), true);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (player.isShiftKeyDown()) {
            // Boyutsal Kalkan: Shift + sag tik basili tutma (NexusShield). Normal sag tik Nexus Dalgasi olarak kaldi.
            player.startUsingItem(hand);
            if (level instanceof ServerLevel serverLevel) {
                NexusShield.onStart(serverLevel, player);
            }
            return InteractionResultHolder.consume(stack);
        }
        if (level instanceof ServerLevel serverLevel) {
            // Sunucu yetkili: dalga, hasar ve bekleme suresi yalnizca burada islenir
            NexusWaveEntity.cast(serverLevel, player);
            player.getCooldowns().addCooldown(this, NexusConfig.waveCooldownTicks());
            stack.hurtAndBreak(2, player, p -> p.broadcastBreakEvent(hand));
            if (player instanceof ServerPlayer sp) {
                NexusCombo.markAbility(sp); // bu savurma sol tik kombosuna sayilmaz
            }
            player.swing(hand, true);
        } else {
            SwordState.cast(level.getGameTime()); // sadece animasyon
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    /** Kalkan en fazla bu kadar tik acik kalir (esya kullanma suresi). Dalga ve yetenekler etkilenmez. */
    @Override
    public int getUseDuration(ItemStack stack) {
        return NexusConfig.shieldMaxTicks();
    }

    /**
     * Savurma (sunucu): savurma sesi ve sol tik kombosu (NexusCombo: Circular -> Cross -> Energy Ring). Anime kesis
     * efektleri sunucudan gelen paketle gosterilir (NexusStrikeFx); Z ve sag tik savurmalari kombo disinda kalir.
     */
    @Override
    public boolean onEntitySwing(ItemStack stack, LivingEntity entity) {
        Level level = entity.level();
        if (!level.isClientSide) {
            level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), ModSounds.NEXUS_SWING.get(),
                    SoundSource.PLAYERS, 0.8F, 0.92F + level.random.nextFloat() * 0.16F);
            if (entity instanceof ServerPlayer player) {
                NexusCombo.onAttackSwing(player);
            }
        }
        return false;
    }

    /** Vurus: yalnizca ses (gorsel kesis efektleri NexusStrikeFx'te; hasar vanilla saldiri yolundan, degismedi). */
    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        boolean result = super.hurtEnemy(stack, target, attacker);
        if (target.level() instanceof ServerLevel sl) {
            sl.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.NEXUS_HIT.get(),
                    SoundSource.PLAYERS, 0.9F, 0.95F + sl.random.nextFloat() * 0.1F);
        }
        return result;
    }

    /** Yerdeyken: parlayan kıvılcimlar (istemci). Donme/parlama modelde ve esya varliginin kendi donusunde. */
    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        Level level = entity.level();
        if (level.isClientSide && level.random.nextInt(4) == 0) {
            level.addParticle(NexusFx.NEON, entity.getX() + (level.random.nextDouble() - 0.5) * 0.5,
                    entity.getY() + 0.25 + level.random.nextDouble() * 0.4,
                    entity.getZ() + (level.random.nextDouble() - 0.5) * 0.5, 0.0, 0.025, 0.0);
        }
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.portalgun.sword.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tooltip.add(Component.translatable("tooltip.portalgun.sword.special",
                NexusConfig.waveCooldownTicks() / 20).withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("tooltip.portalgun.sword.damage",
                String.format("%.1f", NexusConfig.waveDamage() / 2.0)).withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.translatable("tooltip.portalgun.sword.z",
                Component.translatable("ability.portalgun.z.name"),
                String.format("%.1f", NexusConfig.slashDamage() / 2.0),
                NexusConfig.slashCooldownTicks() / 20).withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("tooltip.portalgun.sword.shield",
                Math.round(NexusConfig.shieldReduction() * 100.0), NexusConfig.shieldCooldownTicks() / 20).withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("tooltip.portalgun.sword.locked").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return NexusSwordRenderer.getInstance();
            }

            /**
             * 3. sahis kol pozlari: Boyutsal Kalkan (iki kol one acik, ozel durus) ve Z enerji yuklenirken (kol yukari);
             * aksi halde vanilla kilic tutusu.
             */
            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack itemStack) {
                float partial = net.minecraft.client.Minecraft.getInstance().getFrameTime();
                if (NexusShieldFx.raise(entity, partial) > 0.001F) {
                    return ClientSwordPose.GUARD;
                }
                double now = entity.level().getGameTime() + partial;
                return SwordState.windupProgress(entity.getId(), now) >= 0.0F ? ClientSwordPose.WINDUP : null;
            }
        });
    }
}
