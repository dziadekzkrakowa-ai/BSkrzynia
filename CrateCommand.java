package pl.bskrzynia;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.stream.Collectors;

public final class CrateCommand implements CommandExecutor, TabCompleter {
    private static final String PERM = "bskrzynia.admin";
    private static final List<String> SUBS =
            List.of("create", "delete", "edit", "give", "giveall", "on", "off", "animation", "reload");

    private final BSkrzyniaPlugin plugin;

    public CrateCommand(BSkrzyniaPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (!s.hasPermission(PERM)) {
            plugin.send(s, "no-permission");
            return true;
        }
        if (a.length == 0) {
            help(s);
            return true;
        }
        switch (a[0].toLowerCase(Locale.ROOT)) {
            case "create" -> create(s, a);
            case "delete" -> delete(s, a);
            case "edit" -> edit(s, a);
            case "give" -> give(s, a);
            case "giveall" -> giveAll(s, a);
            case "on" -> toggle(s, a, true);
            case "off" -> toggle(s, a, false);
            case "animation" -> animation(s, a);
            case "reload" -> {
                plugin.reload();
                plugin.send(s, "reloaded");
            }
            default -> help(s);
        }
        return true;
    }

    private void help(CommandSender s) {
        String[][] lines = {
                {"create <nazwa>", "Tworzy nową skrzynkę z przedmiotu"},
                {"delete <nazwa>", "Usuwa istniejącą skrzynkę"},
                {"edit <nazwa>", "Edytuje dropy ze skrzynki"},
                {"give <gracz> <nazwa> [ilość]", "Daje skrzynkę graczowi"},
                {"giveall <nazwa> [ilość]", "Daje skrzynkę wszystkim graczom"},
                {"on/off <nazwa>", "Włącza/wyłącza skrzynkę"},
                {"animation <nazwa> <typ>", "Zmienia animację skrzynki"},
                {"reload", "Przeładowuje config"}
        };
        for (String[] l : lines) {
            s.sendMessage(BSkrzyniaPlugin.color("&e/bskrzynia " + l[0] + " &8- &7" + l[1]));
        }
    }

    private void usage(CommandSender s, String u) {
        s.sendMessage(BSkrzyniaPlugin.color("&cUżycie: /bskrzynia " + u));
    }

    private Crate crateOrError(CommandSender s, String name) {
        Crate crate = plugin.crates().get(name);
        if (crate == null) plugin.send(s, "unknown-crate", "{name}", name);
        return crate;
    }

    private void create(CommandSender s, String[] a) {
        if (!(s instanceof Player p)) {
            plugin.send(s, "player-only");
            return;
        }
        if (a.length < 2) {
            usage(s, "create <nazwa>");
            return;
        }
        String name = a[1];
        if (!name.matches("[A-Za-z0-9_\\-]{1,32}")) {
            plugin.send(s, "invalid-name");
            return;
        }
        if (plugin.crates().get(name) != null) {
            plugin.send(s, "crate-exists", "{name}", name);
            return;
        }
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) {
            plugin.send(s, "hold-item");
            return;
        }
        plugin.crates().create(name, hand);
        plugin.send(s, "created", "{name}", name);
    }

    private void delete(CommandSender s, String[] a) {
        if (a.length < 2) {
            usage(s, "delete <nazwa>");
            return;
        }
        Crate crate = crateOrError(s, a[1]);
        if (crate == null) return;
        plugin.crates().delete(crate);
        plugin.send(s, "deleted", "{name}", crate.getName());
    }

    private void edit(CommandSender s, String[] a) {
        if (!(s instanceof Player p)) {
            plugin.send(s, "player-only");
            return;
        }
        if (a.length < 2) {
            usage(s, "edit <nazwa>");
            return;
        }
        Crate crate = crateOrError(s, a[1]);
        if (crate == null) return;
        EditGui.open(p, crate);
    }

    private int parseAmount(String[] a, int idx) {
        if (a.length <= idx) return 1;
        try {
            int n = Integer.parseInt(a[idx]);
            return n >= 1 && n <= 2304 ? n : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void give(CommandSender s, String[] a) {
        if (a.length < 3) {
            usage(s, "give <gracz> <nazwa> [ilość]");
            return;
        }
        Player target = Bukkit.getPlayerExact(a[1]);
        if (target == null) {
            plugin.send(s, "player-offline", "{name}", a[1]);
            return;
        }
        Crate crate = crateOrError(s, a[2]);
        if (crate == null) return;
        int amount = parseAmount(a, 3);
        if (amount < 1) {
            plugin.send(s, "invalid-amount");
            return;
        }
        plugin.crates().giveKeys(target, crate, amount);
        plugin.send(s, "given", "{amount}", String.valueOf(amount), "{name}", crate.getName(),
                "{player}", target.getName());
        plugin.send(target, "received", "{amount}", String.valueOf(amount), "{name}", crate.getName());
    }

    private void giveAll(CommandSender s, String[] a) {
        if (a.length < 2) {
            usage(s, "giveall <nazwa> [ilość]");
            return;
        }
        Crate crate = crateOrError(s, a[1]);
        if (crate == null) return;
        int amount = parseAmount(a, 2);
        if (amount < 1) {
            plugin.send(s, "invalid-amount");
            return;
        }
        Collection<? extends Player> online = Bukkit.getOnlinePlayers();
        for (Player t : online) {
            plugin.crates().giveKeys(t, crate, amount);
            plugin.send(t, "received", "{amount}", String.valueOf(amount), "{name}", crate.getName());
        }
        plugin.send(s, "given-all", "{amount}", String.valueOf(amount), "{name}", crate.getName(),
                "{count}", String.valueOf(online.size()));
    }

    private void toggle(CommandSender s, String[] a, boolean on) {
        if (a.length < 2) {
            usage(s, (on ? "on" : "off") + " <nazwa>");
            return;
        }
        Crate crate = crateOrError(s, a[1]);
        if (crate == null) return;
        crate.setEnabled(on);
        plugin.crates().save();
        plugin.send(s, on ? "enabled" : "disabled-set", "{name}", crate.getName());
    }

    private void animation(CommandSender s, String[] a) {
        if (a.length < 3) {
            usage(s, "animation <nazwa> <typ>");
            return;
        }
        Crate crate = crateOrError(s, a[1]);
        if (crate == null) return;
        AnimationType type = AnimationType.fromString(a[2]);
        if (type == null) {
            String list = Arrays.stream(AnimationType.values()).map(Enum::name).collect(Collectors.joining(", "));
            plugin.send(s, "animation-unknown", "{list}", list);
            return;
        }
        crate.setAnimation(type);
        plugin.crates().save();
        plugin.send(s, "animation-changed", "{name}", crate.getName(), "{animation}", type.name());
    }

    // ------------------------------------------------------------ tab

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String alias, String[] a) {
        if (!s.hasPermission(PERM)) return List.of();
        List<String> out = new ArrayList<>();
        if (a.length == 1) {
            out.addAll(SUBS);
        } else {
            String sub = a[0].toLowerCase(Locale.ROOT);
            if (a.length == 2) {
                switch (sub) {
                    case "delete", "edit", "giveall", "on", "off", "animation" -> out.addAll(plugin.crates().names());
                    case "give" -> Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
                    default -> { }
                }
            } else if (a.length == 3) {
                switch (sub) {
                    case "give" -> out.addAll(plugin.crates().names());
                    case "animation" -> Arrays.stream(AnimationType.values()).forEach(t -> out.add(t.name()));
                    case "giveall" -> out.addAll(List.of("1", "16", "64"));
                    default -> { }
                }
            } else if (a.length == 4 && sub.equals("give")) {
                out.addAll(List.of("1", "16", "64"));
            }
        }
        String last = a[a.length - 1].toLowerCase(Locale.ROOT);
        return out.stream().filter(x -> x.toLowerCase(Locale.ROOT).startsWith(last)).sorted().collect(Collectors.toList());
    }
}
