package pl.bskrzynia;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Edytor dropów: klik w ekwipunek gracza = dodaj, LPM +5%, Shift+LPM -5%, PPM usuń. */
public final class EditGui implements Listener {
    private static final int SIZE = 54;
    private static final double STEP = 5.0;
    private static final double DEFAULT_CHANCE = 5.0;

    private final BSkrzyniaPlugin plugin;

    public EditGui(BSkrzyniaPlugin plugin) {
        this.plugin = plugin;
    }

    public static final class Holder implements InventoryHolder {
        private final Crate crate;
        private Inventory inventory;

        Holder(Crate crate) {
            this.crate = crate;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    public static void open(Player p, Crate crate) {
        Holder h = new Holder(crate);
        h.inventory = Bukkit.createInventory(h, SIZE, Component.text("Edycja dropow: " + crate.getName()));
        render(h);
        p.openInventory(h.inventory);
    }

    private static void render(Holder h) {
        h.inventory.clear();
        List<Drop> drops = h.crate.getDrops();
        for (int i = 0; i < Math.min(SIZE, drops.size()); i++) {
            h.inventory.setItem(i, view(drops.get(i)));
        }
    }

    private static Component line(String s) {
        return BSkrzyniaPlugin.color(s).decoration(TextDecoration.ITALIC, false);
    }

    private static String fmt(double v) {
        return String.format(Locale.US, "%.1f", v);
    }

    private static ItemStack view(Drop d) {
        ItemStack it = d.getItem().clone();
        it.editMeta(m -> {
            List<Component> lore = m.lore() == null ? new ArrayList<>() : new ArrayList<>(m.lore());
            lore.add(Component.empty());
            lore.add(line("&8» &7Szansa na drop: &a" + fmt(d.getChance()) + "%"));
            lore.add(line("&8» &eLPM: &a+5% &7| &eShift+LPM: &c-5%"));
            lore.add(line("&8» &cPPM: &7Usuń z dropu"));
            m.lore(lore);
        });
        return it;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Holder h)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;

        Inventory clicked = e.getClickedInventory();
        if (clicked == null) return;
        List<Drop> drops = h.crate.getDrops();

        if (clicked == e.getView().getTopInventory()) {
            int slot = e.getSlot();
            if (slot < 0 || slot >= drops.size()) return;
            Drop d = drops.get(slot);
            ClickType ct = e.getClick();
            if (ct == ClickType.RIGHT || ct == ClickType.SHIFT_RIGHT) {
                drops.remove(slot);
                plugin.send(p, "drop-removed");
            } else if (ct == ClickType.SHIFT_LEFT) {
                d.setChance(clamp(d.getChance() - STEP));
                plugin.send(p, "chance-changed");
            } else if (ct == ClickType.LEFT) {
                d.setChance(clamp(d.getChance() + STEP));
                plugin.send(p, "chance-changed");
            } else {
                return;
            }
            render(h);
            return;
        }

        // klik w ekwipunek gracza -> dodaj kopię przedmiotu do dropów
        ItemStack it = e.getCurrentItem();
        if (it == null || it.getType().isAir()) return;
        if (drops.size() >= SIZE) {
            plugin.send(p, "gui-full");
            return;
        }
        for (Drop d : drops) {
            if (d.getItem().isSimilar(it)) {
                plugin.send(p, "drop-exists");
                return;
            }
        }
        drops.add(new Drop(it.clone(), DEFAULT_CHANCE));
        render(h);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Holder) e.setCancelled(true);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (e.getInventory().getHolder() instanceof Holder) plugin.crates().save();
    }

    private static double clamp(double v) {
        return Math.round(Math.max(0, Math.min(100, v)) * 10.0) / 10.0;
    }
}
