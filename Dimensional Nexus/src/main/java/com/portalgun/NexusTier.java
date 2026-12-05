package com.portalgun;

import net.minecraft.world.item.Items;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * Nexus Sword malzemesi. Yakin dovus hasari: (ATTACK_DAMAGE_BONUS + NexusSwordItem'daki 3) = 8 hasar (4 kalp),
 * saldiri hizi NexusSwordItem'da -2.2. Buradan kolayca ayarlanir.
 */
public final class NexusTier implements Tier {
    public static final NexusTier INSTANCE = new NexusTier();

    private static final int DURABILITY = 3200;
    private static final float MINING_SPEED = 9.0F;
    private static final float ATTACK_DAMAGE_BONUS = 5.0F;
    private static final int LEVEL = 4;
    private static final int ENCHANTABILITY = 22;

    private NexusTier() {
    }

    @Override
    public int getUses() {
        return DURABILITY;
    }

    @Override
    public float getSpeed() {
        return MINING_SPEED;
    }

    @Override
    public float getAttackDamageBonus() {
        return ATTACK_DAMAGE_BONUS;
    }

    @Override
    public int getLevel() {
        return LEVEL;
    }

    @Override
    public int getEnchantmentValue() {
        return ENCHANTABILITY;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.of(Items.AMETHYST_SHARD);
    }
}
