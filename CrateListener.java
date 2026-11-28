package pl.bskrzynia;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class CrateListener implements Listener {
    private final BSkrzyniaPlugin plugin;

    public CrateListener(BSkrzyniaPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;

        ItemStack inHand = e.getItem();
        Crate crate = plugin.crates().fromItem(inHand);
        if (crate == null) return;

        e.setCancelled(true);
        Player p = e.getPlayer();

        if (!crate.isEnabled()) {
            plugin.send(p, "crate-disabled", "{name}", crate.getName());
            return;
        }
        if (crate.getDrops().isEmpty()) {
            plugin.send(p, "crate-empty");
            return;
        }

        inHand.setAmount(inHand.getAmount() - 1);
        new AnimationRunner(plugin, p, crate).start();
    }
}
