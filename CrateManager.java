package pl.bskrzynia;

import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.logging.Level;

public final class CrateManager {
    private final BSkrzyniaPlugin plugin;
    private final File file;
    private final NamespacedKey key;
    private final Map<String, Crate> crates = new LinkedHashMap<>();

    public CrateManager(BSkrzyniaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "crates.yml");
        this.key = new NamespacedKey(plugin, "crate");
    }

    public AnimationType defaultAnimation() {
        AnimationType t = AnimationType.fromString(plugin.getConfig().getString("default-animation", "SHUFFLE"));
        return t != null ? t : AnimationType.SHUFFLE;
    }

    // ------------------------------------------------------------ storage

    public void load() {
        crates.clear();
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = y.getConfigurationSection("crates");
        if (root == null) return;
        for (String name : root.getKeys(false)) {
            ConfigurationSection c = root.getConfigurationSection(name);
            if (c == null) continue;
            try {
                AnimationType anim = AnimationType.fromString(c.getString("animation"));
                Crate crate = new Crate(name, decode(c.getString("item", "")), anim != null ? anim : defaultAnimation());
                crate.setEnabled(c.getBoolean("enabled", true));
                for (Map<?, ?> m : c.getMapList("drops")) {
                    Object enc = m.get("item");
                    Object ch = m.get("chance");
                    double chance = ch instanceof Number n ? n.doubleValue() : 5.0;
                    crate.getDrops().add(new Drop(decode(String.valueOf(enc)), chance));
                }
                crates.put(name.toLowerCase(Locale.ROOT), crate);
            } catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Nie udało się wczytać skrzynki " + name, ex);
            }
        }
    }

    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Crate crate : crates.values()) {
            String base = "crates." + crate.getName();
            y.set(base + ".item", encode(crate.getItem()));
            y.set(base + ".enabled", crate.isEnabled());
            y.set(base + ".animation", crate.getAnimation().name());
            List<Map<String, Object>> list = new ArrayList<>();
            for (Drop d : crate.getDrops()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("item", encode(d.getItem()));
                m.put("chance", d.getChance());
                list.add(m);
            }
            y.set(base + ".drops", list);
        }
        try {
            plugin.getDataFolder().mkdirs();
            y.save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Nie udało się zapisać crates.yml", e);
        }
    }

    private static String encode(ItemStack item) {
        return Base64.getEncoder().encodeToString(item.serializeAsBytes());
    }

    private static ItemStack decode(String s) {
        return ItemStack.deserializeBytes(Base64.getDecoder().decode(s));
    }

    // ------------------------------------------------------------ API

    public Crate get(String name) {
        return name == null ? null : crates.get(name.toLowerCase(Locale.ROOT));
    }

    public Collection<Crate> all() {
        return crates.values();
    }

    public List<String> names() {
        List<String> out = new ArrayList<>();
        for (Crate c : crates.values()) out.add(c.getName());
        return out;
    }

    public Crate create(String name, ItemStack template) {
        ItemStack item = template.clone();
        item.setAmount(1);
        Crate crate = new Crate(name, item, defaultAnimation());
        crates.put(name.toLowerCase(Locale.ROOT), crate);
        save();
        return crate;
    }

    public void delete(Crate crate) {
        crates.remove(crate.getName().toLowerCase(Locale.ROOT));
        save();
    }

    /** Zwraca skrzynkę, do której należy przedmiot (po tagu PDC), albo null. */
    public Crate fromItem(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) return null;
        String id = stack.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        return id == null ? null : crates.get(id);
    }

    public ItemStack createKeyItem(Crate crate, int amount) {
        ItemStack it = crate.getItem().clone();
        it.setAmount(Math.max(1, amount));
        it.editMeta(m -> m.getPersistentDataContainer()
                .set(key, PersistentDataType.STRING, crate.getName().toLowerCase(Locale.ROOT)));
        return it;
    }

    public void giveKeys(Player p, Crate crate, int amount) {
        int left = amount;
        while (left > 0) {
            ItemStack it = createKeyItem(crate, 1);
            int size = Math.min(left, it.getMaxStackSize());
            it.setAmount(size);
            left -= size;
            p.getInventory().addItem(it).values()
                    .forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
        }
    }
}
