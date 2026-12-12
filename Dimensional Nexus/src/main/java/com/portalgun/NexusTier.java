package com.portalgun;

import net.minecraft.world.item.Items;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * Nexus Sword malzemesi. Esya ipucunda gorunen saldiri hasari 11 = oyuncu tabani 1 + ATTACK_DAMAGE_BONUS 7 +
 * NexusSwordItem'daki 3. Saldiri hizi 1.8 = 4.0 + NexusSwordItem'daki -2.2. Dayaniklilik 4500. Buradan ayarlanir.
 */
public final class NexusTier implements Tier {
    public static final NexusTier INSTANCE = new NexusTier();

    private static final int DURABILITY = 4500;
    private static final float MINING_SPEED = 9.0F;
    private static final float ATTACK_DAMAGE_BONUS = 7.0F;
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
