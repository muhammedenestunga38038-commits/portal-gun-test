package com.portalgun;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class PortalGunItem extends Item {
    public PortalGunItem(Properties properties) {
        super(properties);
    }

    public static boolean isHolding(Player player) {
        return player.getMainHandItem().getItem() instanceof PortalGunItem
                || player.getOffhandItem().getItem() instanceof PortalGunItem;
    }

    /** Sunucuda portal atar (sag tik, sol tik ve paket buradan gecer). */
    public static void shoot(ServerPlayer player, int color) {
        if (!isHolding(player)) {
            return;
        }
        Item gun = PortalGunMod.PORTAL_GUN.get();
        if (player.getCooldowns().isOnCooldown(gun)) {
            return;
        }
        boolean ok = PortalEntity.place((ServerLevel) player.level(), player, color);
        if (!ok) {
            player.displayClientMessage(Component.translatable("message.portalgun.invalid"), true);
        }
        player.getCooldowns().addCooldown(gun, 6);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            shoot(sp, player.isShiftKeyDown() ? PortalEntity.ORANGE : PortalEntity.BLUE);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return false; // yaratici modda blok kirmasin
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true; // mor "portal enerjisi" parlamasi
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.portalgun.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tooltip.add(Component.translatable("tooltip.portalgun.blue").withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.translatable("tooltip.portalgun.orange").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
