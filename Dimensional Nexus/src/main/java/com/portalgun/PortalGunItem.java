package com.portalgun;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

public class PortalGunItem extends Item {
    public static final String TAG_OVERDRIVE = "Overdrive";

    public PortalGunItem(Properties properties) {
        super(properties);
    }

    public static boolean isHolding(Player player) {
        return player.getMainHandItem().getItem() instanceof PortalGunItem
                || player.getOffhandItem().getItem() instanceof PortalGunItem;
    }

    /** Oyuncunun elindeki silah (ana el once). Yoksa ItemStack.EMPTY. */
    public static ItemStack heldGun(Player player) {
        ItemStack main = player.getMainHandItem();
        if (main.getItem() instanceof PortalGunItem) {
            return main;
        }
        ItemStack off = player.getOffhandItem();
        if (off.getItem() instanceof PortalGunItem) {
            return off;
        }
        return ItemStack.EMPTY;
    }

    public static boolean isOverdrive(ItemStack stack) {
        return stack.hasTag() && stack.getTag().getBoolean(TAG_OVERDRIVE);
    }

    /** Sunucuda portal atar (sag tik, sol tik ve paket buradan gecer). */
    public static void shoot(ServerPlayer player, int color) {
        ItemStack stack = heldGun(player);
        if (stack.isEmpty()) {
            return;
        }
        Item gun = stack.getItem();
        if (player.getCooldowns().isOnCooldown(gun)) {
            return;
        }
        boolean overdrive = isOverdrive(stack);
        PortalEntity.PlaceResult result = PortalEntity.place((ServerLevel) player.level(), player, color, overdrive);
        if (result == PortalEntity.PlaceResult.MISS) {
            player.displayClientMessage(Component.translatable("message.portalgun.no_surface"), true);
        } else if (result == PortalEntity.PlaceResult.INVALID) {
            player.displayClientMessage(Component.translatable("message.portalgun.invalid"), true);
        } else {
            player.displayClientMessage(Component.translatable("message.portalgun.portals_active",
                    PortalRegistry.count(player.getUUID())), true);
        }
        player.getCooldowns().addCooldown(gun, overdrive ? 2 : 6);
        // Yakindaki oyuncular da geri tepme animasyonunu gorsun
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new FireEffectPacket(player.getId()));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        int color = player.isShiftKeyDown() ? PortalEntity.ORANGE : PortalEntity.BLUE;
        if (player instanceof ServerPlayer sp) {
            shoot(sp, color);
        } else if (level.isClientSide()) {
            GunState.fired(level.getGameTime(), color); // sadece animasyon icin
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return false; // yaratici modda blok kirmasin
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.portalgun.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tooltip.add(Component.translatable("tooltip.portalgun.blue").withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.translatable("tooltip.portalgun.orange").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("tooltip.portalgun.overdrive_key").withStyle(ChatFormatting.GRAY));
        if (isOverdrive(stack)) {
            tooltip.add(Component.translatable("tooltip.portalgun.overdrive_active").withStyle(ChatFormatting.RED));
        }
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return PortalGunRenderer.getInstance();
            }

            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
                return ClientArmPose.BLASTER; // iki elle tutus (3. sahis)
            }
        });
    }
}
