package pl.bskrzynia;

import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class Crate {
    private final String name;
    private final ItemStack item;
    private boolean enabled = true;
    private AnimationType animation;
    private final List<Drop> drops = new ArrayList<>();

    public Crate(String name, ItemStack item, AnimationType animation) {
        this.name = name;
        this.item = item;
        this.animation = animation;
    }

    public String getName() {
        return name;
    }

    public ItemStack getItem() {
        return item;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public AnimationType getAnimation() {
        return animation;
    }

    public void setAnimation(AnimationType animation) {
        this.animation = animation;
    }

    public List<Drop> getDrops() {
        return drops;
    }

    /** Losuje nagrodę z uwzględnieniem szans (wagi). */
    public Drop pickWinner() {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        double total = 0;
        for (Drop d : drops) total += Math.max(0, d.getChance());
        if (total <= 0) return drops.get(rnd.nextInt(drops.size()));
        double r = rnd.nextDouble() * total;
        for (Drop d : drops) {
            r -= Math.max(0, d.getChance());
            if (r < 0) return d;
        }
        return drops.get(drops.size() - 1);
    }
}
