package pl.bskrzynia;

import org.bukkit.inventory.ItemStack;

public final class Drop {
    private final ItemStack item;
    private double chance;

    public Drop(ItemStack item, double chance) {
        this.item = item;
        this.chance = chance;
    }

    public ItemStack getItem() {
        return item;
    }

    public double getChance() {
        return chance;
    }

    public void setChance(double chance) {
        this.chance = chance;
    }
}
