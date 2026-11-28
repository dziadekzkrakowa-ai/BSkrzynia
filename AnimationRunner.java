package pl.bskrzynia;

import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Firework;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Animacja otwierania skrzynki: przedmioty z dropu krążą przed graczem (zależnie od typu animacji),
 * potem zostaje wylosowany przedmiot, który leci do gracza i trafia do ekwipunku.
 */
public final class AnimationRunner extends BukkitRunnable {
    private static final int DURATION = 80; // faza główna (ticki)
    private static final int FLY = 14;      // lot nagrody do gracza (ticki)

    private final BSkrzyniaPlugin plugin;
    private final Player player;
    private final Crate crate;
    private final AnimationType type;
    private final World world;
    private final Location center;
    private final Vector fwd;
    private final Vector right;
    private final List<ItemDisplay> displays = new ArrayList<>();
    private final Drop winner;
    private ItemDisplay winnerDisplay;
    private Location winnerStart;
    private int tick;
    private boolean awarded;

    public AnimationRunner(BSkrzyniaPlugin plugin, Player player, Crate crate) {
        this.plugin = plugin;
        this.player = player;
        this.crate = crate;
        this.type = crate.getAnimation();
        this.world = player.getWorld();

        Vector dir = player.getLocation().getDirection().setY(0);
        if (dir.lengthSquared() < 1.0E-4) dir = new Vector(0, 0, 1);
        dir.normalize();
        this.fwd = dir;
        this.right = new Vector(-dir.getZ(), 0, dir.getX());
        this.center = player.getLocation().add(dir.clone().multiply(3.5)).add(0, 1.6, 0);

        this.winner = crate.pickWinner();
        List<Drop> pool = new ArrayList<>(crate.getDrops());
        pool.remove(winner);
        Collections.shuffle(pool);
        List<Drop> shown = new ArrayList<>(pool.subList(0, Math.min(pool.size(), 7)));
        shown.add(winner);
        Collections.shuffle(shown);

        for (Drop d : shown) {
            ItemDisplay disp = world.spawn(center, ItemDisplay.class, e -> {
                e.setItemStack(d.getItem().clone());
                e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                e.setBillboard(Display.Billboard.CENTER);
                e.setBrightness(new Display.Brightness(15, 15));
                e.setTeleportDuration(2);
                e.setPersistent(false);
                e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                        new Vector3f(0.9f, 0.9f, 0.9f), new Quaternionf()));
            });
            displays.add(disp);
            if (d == winner) winnerDisplay = disp;
        }
    }

    public void start() {
        plugin.track(this);
        runTaskTimer(plugin, 0L, 1L);
    }

    /** Wywoływane przy wyłączaniu pluginu - nagroda nie przepada. */
    public void abort() {
        try {
            cancel();
        } catch (IllegalStateException ignored) {
        }
        removeDisplays();
        award();
    }

    @Override
    public void run() {
        if (tick < DURATION) {
            mainPhase();
        } else if (tick < DURATION + FLY) {
            flyPhase();
        } else {
            finish();
            return;
        }
        tick++;
    }

    // ------------------------------------------------------------ fazy

    private void mainPhase() {
        int n = displays.size();
        for (int i = 0; i < n; i++) {
            Location pos = place(i, n, tick);
            displays.get(i).teleport(pos);
            if (tick % 2 == 0) particle(trail(), pos, 2, 0.08);
        }
        extras();
        if (tick % 4 == 0) {
            world.playSound(center, Sound.BLOCK_NOTE_BLOCK_HAT, 0.5f, 0.8f + 1.2f * tick / DURATION);
        }
    }

    private void flyPhase() {
        if (tick == DURATION) {
            for (ItemDisplay d : displays) {
                if (d != winnerDisplay) {
                    particle(Particle.CLOUD, d.getLocation(), 6, 0.15);
                    d.remove();
                }
            }
            winnerStart = winnerDisplay.getLocation();
            world.playSound(center, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.2f);
        }
        double f = (tick - DURATION + 1) / (double) FLY;
        double e = f * f * (3 - 2 * f);
        Location target = (player.isOnline() ? player.getEyeLocation() : center.clone()).add(0, -0.4, 0);
        Vector delta = target.toVector().subtract(winnerStart.toVector()).multiply(e);
        Location loc = winnerStart.clone().add(delta);
        winnerDisplay.teleport(loc);
        particle(Particle.END_ROD, loc, 3, 0.05);
    }

    private void finish() {
        cancel();
        plugin.untrack(this);
        Location at = player.isOnline() ? player.getLocation().add(0, 1, 0) : center;
        particle(Particle.HAPPY_VILLAGER, at, 20, 0.5);
        particle(Particle.TOTEM_OF_UNDYING, at, 30, 0.5);
        world.playSound(at, Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.3f);
        removeDisplays();
        award();
    }

    private void removeDisplays() {
        for (ItemDisplay d : displays) {
            if (d != null && d.isValid()) d.remove();
        }
    }

    private void award() {
        if (awarded) return;
        awarded = true;
        ItemStack it = winner.getItem().clone();
        if (player.isOnline()) {
            player.getInventory().addItem(it).values()
                    .forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
        } else {
            world.dropItemNaturally(center, it);
        }
        plugin.broadcast("won", "{player}", player.getName(), "{item}", it.getType().name(),
                "{name}", crate.getName());
    }

    // ------------------------------------------------------------ pozycje

    private Location place(int i, int n, int t) {
        double p = Math.min(1.0, t / (double) DURATION);
        double a = (Math.PI * 2 * i) / n;

        Vector o = switch (type) {
            case SHUFFLE -> {
                double g = a + t * 0.3;
                yield new Vector(Math.cos(g) * 1.6, Math.sin(t * 0.25 + i) * 0.3, Math.sin(g) * 1.6);
            }
            case HELIX -> {
                double g = t * 0.3 + a;
                yield new Vector(Math.cos(g) * 1.2, ((double) i / n) * 2.4 - 1.2 + Math.sin(t * 0.1) * 0.15,
                        Math.sin(g) * 1.2);
            }
            case GALAXY -> {
                int ring = i % 3;
                double r = 0.7 + ring * 0.7;
                double g = t * (0.22 - ring * 0.05) + a;
                yield new Vector(Math.cos(g) * r, Math.sin(t * 0.12 + i) * 0.35, Math.sin(g) * r);
            }
            case BLACKHOLE -> {
                double r = 3.0 * (1 - p) + 0.15;
                double g = t * 0.45 + a;
                yield new Vector(Math.cos(g) * r, Math.sin(g * 2) * 0.3 * (1 - p), Math.sin(g) * r);
            }
            case PORTAL -> {
                double g = t * 0.2 + a;
                yield right.clone().multiply(Math.cos(g) * 1.7).add(new Vector(0, Math.sin(g) * 1.7, 0));
            }
            case CLOCKWORK -> right.clone().multiply(Math.sin(a) * 1.7).add(new Vector(0, Math.cos(a) * 1.7, 0));
            case DRAGON -> {
                double s = t * 0.18 - i * 0.55;
                yield right.clone().multiply(Math.cos(s) * 2.2)
                        .add(fwd.clone().multiply(Math.sin(2 * s) * 0.9))
                        .add(new Vector(0, Math.sin(s) * 0.6, 0));
            }
            case EXPLOSION -> {
                double r = 2.6 * Math.sin(Math.PI * p);
                yield new Vector(Math.cos(a) * r, Math.sin(a * 2) * r * 0.5, Math.sin(a) * r);
            }
            case FIREWORKS -> new Vector(Math.cos(a) * 1.8 * p, p * 3.2 - 0.8 + (i % 2) * 0.3, Math.sin(a) * 1.8 * p);
            case LIGHTNING -> {
                double g = a + t * 0.12;
                yield new Vector(Math.cos(g) * 1.6, Math.sin(t * 0.3 + i) * 0.2, Math.sin(g) * 1.6);
            }
            case METEOR -> {
                int span = Math.max(20, DURATION - n * 3 - 8);
                double pp = Math.max(0, Math.min(1, (t - i * 3) / (double) span));
                double fall = 1 - pp;
                yield new Vector(Math.cos(a) * 1.5, 0, Math.sin(a) * 1.5)
                        .add(right.clone().multiply(fall * 4))
                        .add(new Vector(0, fall * 9 - 0.8, 0));
            }
            case BEAM -> {
                double g = t * 0.25 + a;
                yield new Vector(Math.cos(g) * 0.35, (i - (n - 1) / 2.0) * 0.55 + Math.sin(t * 0.2 + i) * 0.15,
                        Math.sin(g) * 0.35);
            }
        };
        return center.clone().add(o);
    }

    private Particle trail() {
        return switch (type) {
            case BEAM -> Particle.END_ROD;
            case BLACKHOLE -> Particle.SMOKE;
            case CLOCKWORK -> Particle.CRIT;
            case DRAGON -> Particle.WITCH;
            case EXPLOSION -> Particle.CLOUD;
            case FIREWORKS -> Particle.FIREWORK;
            case GALAXY -> Particle.ENCHANT;
            case HELIX -> Particle.SOUL_FIRE_FLAME;
            case LIGHTNING -> Particle.ELECTRIC_SPARK;
            case METEOR -> Particle.FLAME;
            case PORTAL -> Particle.PORTAL;
            case SHUFFLE -> Particle.HAPPY_VILLAGER;
        };
    }

    /** Efekty dodatkowe specyficzne dla danej animacji. */
    private void extras() {
        switch (type) {
            case BEAM -> {
                if (tick % 2 == 0) {
                    for (double y = -2; y <= 3; y += 0.35) {
                        particle(Particle.END_ROD, center.clone().add(0, y, 0), 1, 0.02);
                    }
                }
            }
            case LIGHTNING -> {
                if (tick == 25 || tick == 50 || tick == DURATION - 1) world.strikeLightningEffect(center);
            }
            case CLOCKWORK -> {
                double ang = tick * 0.35;
                for (double r = 0.2; r <= 1.7; r += 0.25) {
                    Location l = center.clone()
                            .add(right.clone().multiply(Math.sin(ang) * r))
                            .add(0, Math.cos(ang) * r, 0);
                    particle(Particle.CRIT, l, 1, 0);
                }
            }
            case BLACKHOLE -> particle(Particle.PORTAL, center, 8, 0.6);
            case EXPLOSION -> {
                if (tick == DURATION - 1) world.spawnParticle(Particle.EXPLOSION_EMITTER, center, 1);
            }
            case METEOR -> {
                if (tick == DURATION - 1) particle(Particle.EXPLOSION, center, 1, 0);
            }
            case FIREWORKS -> {
                if (tick == DURATION - 1) spawnFirework();
            }
            default -> {
            }
        }
    }

    private void spawnFirework() {
        Firework fw = world.spawn(center, Firework.class, f -> {
            FireworkMeta m = f.getFireworkMeta();
            m.addEffect(FireworkEffect.builder()
                    .with(FireworkEffect.Type.BALL_LARGE)
                    .withColor(Color.LIME, Color.YELLOW)
                    .withFade(Color.WHITE)
                    .build());
            f.setFireworkMeta(m);
            f.setPersistent(false);
        });
        fw.detonate();
    }

    private void particle(Particle p, Location l, int count, double off) {
        try {
            world.spawnParticle(p, l, count, off, off, off, 0.0);
        } catch (IllegalArgumentException ignored) {
            // cząsteczka wymagająca dodatkowych danych - pomijamy, żeby nie przerwać animacji
        }
    }
}
