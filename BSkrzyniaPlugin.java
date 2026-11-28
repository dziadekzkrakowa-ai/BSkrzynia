package pl.bskrzynia;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

public final class BSkrzyniaPlugin extends JavaPlugin {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private final Set<AnimationRunner> active = new HashSet<>();
    private CrateManager crates;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        crates = new CrateManager(this);
        crates.load();

        CrateCommand command = new CrateCommand(this);
        PluginCommand pc = getCommand("bskrzynia");
        if (pc != null) {
            pc.setExecutor(command);
            pc.setTabCompleter(command);
        }
        getServer().getPluginManager().registerEvents(new CrateListener(this), this);
        getServer().getPluginManager().registerEvents(new EditGui(this), this);
    }

    @Override
    public void onDisable() {
        for (AnimationRunner r : new ArrayList<>(active)) r.abort();
        active.clear();
        if (crates != null) crates.save();
    }

    public void reload() {
        reloadConfig();
        crates.load();
    }

    public CrateManager crates() {
        return crates;
    }

    void track(AnimationRunner r) {
        active.add(r);
    }

    void untrack(AnimationRunner r) {
        active.remove(r);
    }

    // ------------------------------------------------------------ wiadomości

    public static Component color(String s) {
        return LEGACY.deserialize(s);
    }

    public Component msg(String key, String... kv) {
        String s = getConfig().getString("messages." + key, "&cBrak wiadomości: " + key);
        for (int i = 0; i + 1 < kv.length; i += 2) s = s.replace(kv[i], kv[i + 1]);
        return LEGACY.deserialize(s);
    }

    public void send(CommandSender to, String key, String... kv) {
        to.sendMessage(msg(key, kv));
    }

    public void broadcast(String key, String... kv) {
        Bukkit.broadcast(msg(key, kv));
    }
}
