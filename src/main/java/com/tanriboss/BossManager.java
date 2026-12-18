package com.tanriboss;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Firework;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.WitherSkeleton;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntConsumer;

public final class BossManager implements Listener {

    public enum Skill {
        METEOR("☄ Meteor Yağmuru"),
        SHATTER("⛰ Yer Yarılması"),
        PILLAR("✦ Tanrısal Işık Sütunu"),
        SHOCKWAVE("◎ Şok Dalgası"),
        LIGHTNING("⚡ Yıldırım Fırtınası"),
        BLACKHOLE("● Kara Delik"),
        SUMMON("☠ Hizmetkârları Çağır");

        public final String label;

        Skill(String label) {
            this.label = label;
        }
    }

    private static final double MAX_HP = 1000;

    private final TanriBossPlugin plugin;
    private final Random rnd = new Random();
    private final Set<Entity> fx = new HashSet<>();
    private final Set<UUID> minions = new HashSet<>();
    private final List<BlockDisplay> aura = new ArrayList<>();

    private WitherSkeleton boss;
    private BossBar bar;
    private BukkitTask aiTask;
    private long tick, nextSkill, busyUntil;
    private int phase = 1;
    private boolean active;
    private Skill lastSkill;

    public BossManager(TanriBossPlugin plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------------ //
    //  Genel API
    // ------------------------------------------------------------------ //

    public boolean isActive() {
        return alive() && active;
    }

    public Location groundPublic(Location l) {
        return ground(l);
    }

    public Player anyPlayer() {
        if (!alive()) return null;
        return nearestPlayer();
    }

    private boolean alive() {
        return boss != null && boss.isValid() && !boss.isDead();
    }

    public void spawn(Location loc) {
        remove();
        World w = loc.getWorld();
        phase = 1;
        tick = 0;
        nextSkill = 0;
        busyUntil = 0;
        active = false;
        lastSkill = null;

        boss = w.spawn(loc, WitherSkeleton.class, e -> {
            e.customName(Component.text("☠ Kadim Tanrı ☠", NamedTextColor.GOLD, TextDecoration.BOLD));
            e.setCustomNameVisible(true);
            e.setPersistent(false);
            e.setRemoveWhenFarAway(false);
            e.setCanPickupItems(false);
            attr(e, Attribute.MAX_HEALTH, MAX_HP);
            attr(e, Attribute.ATTACK_DAMAGE, 12);
            attr(e, Attribute.SCALE, 2.5);
            attr(e, Attribute.KNOCKBACK_RESISTANCE, 1.0);
            attr(e, Attribute.MOVEMENT_SPEED, 0.28);
            attr(e, Attribute.FOLLOW_RANGE, 64);
            attr(e, Attribute.ARMOR, 10);
            e.setHealth(MAX_HP);
            e.getEquipment().setItemInMainHand(new ItemStack(Material.NETHERITE_SWORD));
            e.getEquipment().setHelmet(new ItemStack(Material.GOLDEN_HELMET));
            e.getEquipment().setItemInMainHandDropChance(0f);
            e.getEquipment().setHelmetDropChance(0f);
            e.setAI(false);
            e.setInvulnerable(true);
        });

        bar = Bukkit.createBossBar("§6§l☠ Kadim Tanrı §7— §cFaz 1", BarColor.PURPLE, BarStyle.SEGMENTED_10);
        bar.setProgress(1.0);

        startAI();
        intro(loc.clone());
    }

    public void remove() {
        if (aiTask != null) aiTask.cancel();
        aiTask = null;
        if (boss != null && boss.isValid()) boss.remove();
        boss = null;
        active = false;
        killMinions();
        cleanupFx();
        aura.clear();
        if (bar != null) {
            bar.removeAll();
            bar = null;
        }
    }

    // ------------------------------------------------------------------ //
    //  Intro / AI döngüsü / fazlar
    // ------------------------------------------------------------------ //

    private void intro(Location c) {
        World w = c.getWorld();
        w.playSound(c, Sound.ENTITY_ENDER_DRAGON_GROWL, 5f, 0.5f);
        for (Player p : nearby(c, 100)) {
            p.showTitle(Title.title(
                    Component.text("KADİM TANRI UYANIYOR", NamedTextColor.GOLD, TextDecoration.BOLD),
                    Component.text("Dayanabilecek misin?", NamedTextColor.GRAY),
                    Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(3), Duration.ofMillis(800))));
        }

        repeat(100, t -> {
            if (t % 2 == 0) {
                for (int k = 0; k < 3; k++) {
                    double ang = t * 0.35 + k * 2.094;
                    double r = 9 - t * 0.07;
                    Location l = ground(c.clone().add(Math.cos(ang) * r, 0, Math.sin(ang) * r));
                    spike(l, rnd.nextBoolean() ? Material.BLACKSTONE : Material.GILDED_BLACKSTONE,
                            1.1f, 2f + rnd.nextFloat() * 3f, tilt(), 6, 14, 8);
                }
            }
            w.spawnParticle(Particle.SOUL_FIRE_FLAME, c, 8, 3, 0.5, 3, 0.05);
            if (t % 30 == 0) {
                w.strikeLightningEffect(c.clone().add(rnd.nextGaussian() * 4, 0, rnd.nextGaussian() * 4));
            }
            if (t % 10 == 0) w.playSound(c, Sound.ENTITY_WARDEN_HEARTBEAT, 3f, 0.6f);
        }, () -> {
            active = true;
            boss.setAI(true);
            boss.setInvulnerable(false);
            createAura();
            w.playSound(c, Sound.ENTITY_WITHER_SPAWN, 5f, 0.7f);
            w.spawnParticle(Particle.EXPLOSION_EMITTER, c.clone().add(0, 2, 0), 3, 2, 1, 2, 0);
            nextSkill = tick + 40;
        });
    }

    private void startAI() {
        aiTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (!alive()) {
                    cancel();
                    return;
                }
                tick++;
                if (tick % 10 == 0) updateBar();
                updateAura();
                if (tick % 4 == 0) {
                    boss.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME,
                            boss.getLocation().add(0, 3, 0), 4, 1.2, 2, 1.2, 0.02);
                }
                if (!active) return;

                double ratio = boss.getHealth() / MAX_HP;
                int np = ratio <= 0.25 ? 3 : ratio <= 0.5 ? 2 : 1;
                if (np > phase) phaseUp(np);

                if (tick % 20 == 0) {
                    Player t = nearestPlayer();
                    if (t != null) boss.setTarget(t);
                }

                if (tick >= busyUntil && tick >= nextSkill) {
                    Player t = nearestPlayer();
                    if (t == null) return;
                    Skill s = chooseSkill();
                    int dur = cast(s, t);
                    busyUntil = tick + dur;
                    nextSkill = busyUntil + cooldown();
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private int cooldown() {
        int base = phase == 1 ? 70 : phase == 2 ? 45 : 25;
        return base + rnd.nextInt(20);
    }

    private Skill chooseSkill() {
        List<Skill> pool = new ArrayList<>(List.of(Skill.METEOR, Skill.SHATTER, Skill.PILLAR, Skill.SHOCKWAVE));
        if (phase >= 2) pool.addAll(List.of(Skill.LIGHTNING, Skill.SUMMON, Skill.BLACKHOLE));
        if (phase >= 3) pool.addAll(List.of(Skill.BLACKHOLE, Skill.METEOR, Skill.PILLAR));
        if (minions.size() >= 6) pool.removeIf(s -> s == Skill.SUMMON);
        List<Skill> filtered = new ArrayList<>(pool);
        filtered.removeIf(s -> s == lastSkill);
        if (filtered.isEmpty()) filtered = pool;
        return filtered.get(rnd.nextInt(filtered.size()));
    }

    private void phaseUp(int np) {
        phase = np;
        Material am = np == 2 ? Material.REDSTONE_BLOCK : Material.CRYING_OBSIDIAN;
        for (BlockDisplay d : aura) d.setBlock(am.createBlockData());
        bar.setColor(np == 2 ? BarColor.RED : BarColor.WHITE);
        attr(boss, Attribute.ATTACK_DAMAGE, 12 + 6 * (np - 1));
        attr(boss, Attribute.MOVEMENT_SPEED, 0.28 + 0.05 * (np - 1));

        Location c = boss.getLocation();
        World w = c.getWorld();
        for (Player p : nearby(c, 100)) {
            p.showTitle(Title.title(
                    Component.text("FAZ " + np, np == 2 ? NamedTextColor.RED : NamedTextColor.WHITE, TextDecoration.BOLD),
                    Component.text(np == 2 ? "Tanrı öfkeleniyor!" : "Tanrı gerçek gücünü gösteriyor!", NamedTextColor.GRAY),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(600))));
        }
        w.playSound(c, Sound.ENTITY_ENDER_DRAGON_GROWL, 5f, 0.5f);
        w.strikeLightningEffect(c);

        boss.setAI(false);
        for (int i = 0; i < 16; i++) {
            double ang = i * Math.PI * 2 / 16;
            Location l = ground(c.clone().add(Math.cos(ang) * 6, 0, Math.sin(ang) * 6));
            spike(l, Material.OBSIDIAN, 1.3f, 3f + rnd.nextFloat() * 2f, tilt(), 5, 14, 8);
        }
        hurtNear(c, 9, dmg(10), 2.0, false);
        w.spawnParticle(Particle.EXPLOSION_EMITTER, c.clone().add(0, 2, 0), 4, 3, 1, 3, 0);

        busyUntil = tick + 50;
        nextSkill = busyUntil + 20;
        later(50, () -> {
            if (alive() && active) boss.setAI(true);
        });
    }

    private void updateBar() {
        if (bar == null) return;
        bar.setTitle("§6§l☠ Kadim Tanrı §7— §cFaz " + phase);
        bar.setProgress(Math.max(0, Math.min(1, boss.getHealth() / MAX_HP)));
        Location bl = boss.getLocation();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getWorld().equals(bl.getWorld()) && p.getLocation().distanceSquared(bl) < 80 * 80) {
                bar.addPlayer(p);
            } else {
                bar.removePlayer(p);
            }
        }
    }

    private void createAura() {
        for (int i = 0; i < 6; i++) {
            aura.add(display(boss.getLocation().add(0, 6.5, 0), Material.GOLD_BLOCK, 0.8f, 0.8f, 0.8f));
        }
    }

    private void updateAura() {
        if (aura.isEmpty() || !alive()) return;
        Location b = boss.getLocation();
        for (int i = 0; i < aura.size(); i++) {
            BlockDisplay d = aura.get(i);
            if (!d.isValid()) continue;
            double a = tick * 0.07 + i * Math.PI / 3;
            d.teleport(b.clone().add(Math.cos(a) * 3.4, 6.2 + Math.sin(tick * 0.1 + i) * 0.3, Math.sin(a) * 3.4));
        }
    }

    // ------------------------------------------------------------------ //
    //  Skill seçimi ve çalıştırma
    // ------------------------------------------------------------------ //

    public int cast(Skill s, Player target) {
        if (!alive()) return 0;
        lastSkill = s;
        face(target);
        boss.setAI(false);
        for (Player p : nearby(boss.getLocation(), 80)) {
            p.sendActionBar(Component.text(s.label, NamedTextColor.GOLD, TextDecoration.BOLD));
        }
        boss.getWorld().playSound(boss.getLocation(), Sound.ENTITY_WITHER_AMBIENT, 4f, 0.5f);

        int dur = switch (s) {
            case METEOR -> meteor();
            case SHATTER -> shatter(target);
            case PILLAR -> pillar();
            case SHOCKWAVE -> shockwave();
            case LIGHTNING -> lightning();
            case BLACKHOLE -> blackHole();
            case SUMMON -> summon();
        };

        later(dur, () -> {
            if (alive() && active) boss.setAI(true);
        });
        return dur;
    }

    private void face(Player t) {
        Location bl = boss.getLocation();
        Vector d = t.getLocation().toVector().subtract(bl.toVector());
        if (d.lengthSquared() < 0.001) return;
        bl.setDirection(d);
        boss.setRotation(bl.getYaw(), bl.getPitch());
    }

    // ---- 1) Meteor Yağmuru ----------------------------------------------

    private int meteor() {
        Collection<Player> ps = players(55);
        if (ps.isEmpty()) return 20;
        int n = 5 + phase * 3;
        for (int i = 0; i < n; i++) {
            Player p = pick(ps);
            Location raw = p.getLocation().add(rnd.nextGaussian() * 4, 0, rnd.nextGaussian() * 4);
            later(i * 5L, () -> {
                if (alive()) dropMeteor(ground(raw));
            });
        }
        return n * 5 + 40;
    }

    private void dropMeteor(Location g) {
        final int fall = 28;
        World w = g.getWorld();
        BlockDisplay m = display(g.clone().add(0, fall, 0), Material.MAGMA_BLOCK, 3f, 3f, 3f);
        Quaternionf end = new Quaternionf().rotationXYZ(rnd.nextFloat() * 3, rnd.nextFloat() * 3, rnd.nextFloat() * 3);
        later(2, () -> morph(m, tf(0, -fall, 0, 3f, 3f, 3f, end), fall));

        repeat(30, t -> {
            if (t % 2 == 0) {
                ringDust(g.clone().add(0, 0.15, 0), 4.5, 28, Color.RED);
                ringDust(g.clone().add(0, 0.15, 0), 4.5 * (1.0 - t / 30.0), 16, Color.ORANGE);
            }
            double y = fall - fall * Math.max(0, t - 2) / (double) fall;
            Location tr = g.clone().add(0, y + 1.5, 0);
            w.spawnParticle(Particle.FLAME, tr, 6, 0.8, 0.8, 0.8, 0.02);
            w.spawnParticle(Particle.LARGE_SMOKE, tr, 3, 0.8, 0.8, 0.8, 0.01);
        }, () -> impact(g, m));
    }

    private void impact(Location g, BlockDisplay m) {
        m.remove();
        fx.remove(m);
        World w = g.getWorld();
        w.spawnParticle(Particle.EXPLOSION_EMITTER, g, 1);
        w.spawnParticle(Particle.FLAME, g, 60, 1.5, 0.5, 1.5, 0.15);
        w.playSound(g, Sound.ENTITY_GENERIC_EXPLODE, 3f, 0.7f);
        hurtNear(g, 4.5, dmg(16), 1.1, true);
        debris(g, Material.MAGMA_BLOCK, 10, 0.3f);
        debris(g, Material.BLACKSTONE, 8, 0.3f);
    }

    // ---- 2) Yer Yarılması -----------------------------------------------

    private int shatter(Player target) {
        Location o = boss.getLocation().clone();
        Vector dir = target.getLocation().toVector().subtract(o.toVector()).setY(0);
        if (dir.lengthSquared() < 0.01) dir = new Vector(1, 0, 0);
        dir.normalize();

        int lines = phase == 1 ? 1 : phase == 2 ? 3 : 5;
        for (int li = 0; li < lines; li++) {
            double ang = Math.toRadians((li - (lines - 1) / 2.0) * 18);
            final Vector fd = dir.clone().rotateAroundY(ang);
            repeat(24, t -> {
                double dist = 2.5 + t;
                Location g = ground(o.clone().add(fd.clone().multiply(dist)));
                Material m = g.clone().add(0, -1, 0).getBlock().getType();
                if (!m.isSolid() || !m.isBlock()) m = Material.DEEPSLATE;
                for (int k = 0; k < 3; k++) {
                    Location sl = g.clone().add(rnd.nextGaussian() * 0.5, 0, rnd.nextGaussian() * 0.5);
                    spike(sl, m, 0.8f + rnd.nextFloat() * 0.5f, 1.5f + rnd.nextFloat() * 1.8f, tilt(), 3, 6, 6);
                }
                g.getWorld().spawnParticle(Particle.BLOCK, g, 20, 0.8, 0.3, 0.8, 0, m.createBlockData());
                if (t % 3 == 0) g.getWorld().playSound(g, Sound.BLOCK_DEEPSLATE_BREAK, 2f, 0.6f);
                hurtNear(g.clone().add(0, 1, 0), 2.0, dmg(10), 0.4, false);
            }, null);
        }
        return 60;
    }

    // ---- 3) Tanrısal Işık Sütunu ----------------------------------------

    private int pillar() {
        for (Player p : players(55)) lightPillar(ground(p.getLocation()));
        for (int i = 0; i < phase * 2; i++) {
            lightPillar(ground(boss.getLocation().add(rnd.nextGaussian() * 8, 0, rnd.nextGaussian() * 8)));
        }
        return 85;
    }

    private void lightPillar(Location g) {
        World w = g.getWorld();
        repeat(45, t -> {
            double r = 3.5 - 2.5 * t / 45.0;
            ring(g.clone().add(0, 0.1, 0), r, 24, Particle.END_ROD);
            if (t % 5 == 0) ring(g.clone().add(0, 0.1, 0), 3.5, 28, Particle.END_ROD);
            if (t % 15 == 0) w.playSound(g, Sound.BLOCK_BEACON_AMBIENT, 2f, 1.5f);
        }, () -> {
            BlockDisplay outer = display(g, Material.LIGHT_BLUE_STAINED_GLASS, 6f, 70f, 6f);
            BlockDisplay inner = display(g, Material.SEA_LANTERN, 2f, 70f, 2f);
            later(6, () -> {
                morph(outer, tf(0, 0, 0, 0.3f, 70f, 0.3f, new Quaternionf()), 14);
                morph(inner, tf(0, 0, 0, 0.1f, 70f, 0.1f, new Quaternionf()), 14);
            });
            removeLater(outer, 24);
            removeLater(inner, 24);
            w.strikeLightningEffect(g);
            w.playSound(g, Sound.BLOCK_BEACON_ACTIVATE, 3f, 1.4f);
            w.playSound(g, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 3f, 1.2f);
            w.spawnParticle(Particle.END_ROD, g.clone().add(0, 1, 0), 80, 1.5, 3, 1.5, 0.2);
            hurtNear(g.clone().add(0, 2, 0), 3.6, dmg(22), 1.0, false);
            for (Player p : w.getNearbyPlayers(g, 3.6)) {
                if (vulnerable(p)) p.addPotionEffect(new org.bukkit.potion.PotionEffect(
                        org.bukkit.potion.PotionEffectType.BLINDNESS, 60, 0));
            }
        });
    }

    // ---- 4) Şok Dalgası -------------------------------------------------

    private int shockwave() {
        final Location c = boss.getLocation().clone();
        final World w = c.getWorld();
        for (Player p : players(40)) {
            p.sendActionBar(Component.text("⚠ ZIPLA! ⚠", NamedTextColor.RED, TextDecoration.BOLD));
        }
        repeat(16, t -> {
            ring(c.clone().add(0, 0.2, 0), 8 - t * 0.4, 30, Particle.CRIT);
            if (t % 4 == 0) w.playSound(c, Sound.BLOCK_ANVIL_LAND, 2f, 0.5f);
        }, () -> {
            w.playSound(c, Sound.ENTITY_WARDEN_SONIC_BOOM, 4f, 0.8f);
            doRing(c);
        });
        return 16 + 30 + 10;
    }

    private void doRing(Location c) {
        final int n = 32;
        final World w = c.getWorld();
        Material[] mats = {Material.SMOOTH_BASALT, Material.BLACKSTONE, Material.MAGMA_BLOCK, Material.DEEPSLATE_BRICKS};
        List<BlockDisplay> ringD = new ArrayList<>();
        for (int i = 0; i < n; i++) ringD.add(display(c.clone(), mats[i % mats.length], 1.6f, 1.8f, 1.6f));
        Set<UUID> hit = new HashSet<>();

        repeat(30, t -> {
            double r = 2 + t * 0.6;
            for (int i = 0; i < n; i++) {
                double a = i * Math.PI * 2 / n;
                Location l = ground(c.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r));
                ringD.get(i).teleport(l);
            }
            if (t % 3 == 0) {
                double a = rnd.nextDouble() * Math.PI * 2;
                Location l = ground(c.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r));
                debris(l, Material.BLACKSTONE, 3, 0.2f);
                w.spawnParticle(Particle.EXPLOSION, l, 1);
            }
            for (Player p : players(40)) {
                Location pl = p.getLocation();
                double dist = Math.hypot(pl.getX() - c.getX(), pl.getZ() - c.getZ());
                if (Math.abs(dist - r) < 1.8 && pl.getY() - c.getY() < 0.8 && hit.add(p.getUniqueId())) {
                    p.damage(dmg(16), boss);
                    Vector v = new Vector(pl.getX() - c.getX(), 0, pl.getZ() - c.getZ());
                    if (v.lengthSquared() > 0.01) v.normalize().multiply(1.4);
                    v.setY(0.6);
                    p.setVelocity(v);
                }
            }
        }, () -> {
            for (BlockDisplay d : ringD) {
                d.remove();
                fx.remove(d);
            }
        });
    }

    // ---- 5) Yıldırım Fırtınası ------------------------------------------

    private int lightning() {
        int n = 10 + phase * 6;
        for (int i = 0; i < n; i++) {
            later(i * 4L, () -> {
                if (!alive()) return;
                Collection<Player> ps = players(55);
                if (ps.isEmpty()) return;
                Player p = pick(ps);
                Location raw = p.getLocation().add(rnd.nextGaussian() * 4, 0, rnd.nextGaussian() * 4);
                strike(ground(raw));
            });
        }
        return n * 4 + 25;
    }

    private void strike(Location g) {
        World w = g.getWorld();
        repeat(16, t -> {
            if (t % 2 == 0) ringDust(g.clone().add(0, 0.15, 0), 2.8, 20, Color.YELLOW);
        }, () -> {
            w.strikeLightningEffect(g);
            w.spawnParticle(Particle.ELECTRIC_SPARK, g.clone().add(0, 1, 0), 40, 1, 1.5, 1, 0.3);
            hurtNear(g, 3.2, dmg(14), 0.9, true);
            debris(g, Material.COPPER_BLOCK, 6, 0.2f);
        });
    }

    // ---- 6) Kara Delik --------------------------------------------------

    private int blackHole() {
        final Location c = boss.getLocation().clone().add(0, 8, 0);
        final World w = c.getWorld();
        final int orbN = 12;
        Material[] mats = {Material.OBSIDIAN, Material.CRYING_OBSIDIAN, Material.BLACK_CONCRETE, Material.PURPLE_CONCRETE};

        BlockDisplay core = display(c, Material.BLACK_CONCRETE, 0.2f, 0.2f, 0.2f);
        List<BlockDisplay> orbs = new ArrayList<>();
        for (int i = 0; i < orbN; i++) orbs.add(display(c, mats[i % mats.length], 0.8f, 0.8f, 0.8f));

        w.playSound(c, Sound.BLOCK_PORTAL_TRIGGER, 4f, 0.5f);

        repeat(100, t -> {
            if (t % 5 == 0) {
                float s = Math.min(5f, 0.5f + t * 0.15f);
                Quaternionf q = new Quaternionf().rotationXYZ(t * 0.12f, t * 0.17f, t * 0.09f);
                morph(core, tf(0, -s / 2, 0, s, s, s, q), 5);
            }
            double rad = 6 - t * 0.03;
            for (int i = 0; i < orbN; i++) {
                double a = t * 0.25 + i * Math.PI * 2 / orbN;
                orbs.get(i).teleport(c.clone().add(Math.cos(a) * rad, Math.sin(a * 2 + i) * 1.5 - 0.4, Math.sin(a) * rad));
            }
            w.spawnParticle(Particle.PORTAL, c, 25, 4, 4, 4, 0.5);
            w.spawnParticle(Particle.REVERSE_PORTAL, c, 10, 2, 2, 2, 0.1);

            for (Player p : players(30)) {
                Vector pull = c.toVector().subtract(p.getLocation().toVector());
                if (pull.lengthSquared() < 0.01) continue;
                pull.normalize().multiply(0.09);
                p.setVelocity(p.getVelocity().add(pull));
            }
            if (t % 10 == 0) hurtNear(c, 9, dmg(4), 0, false);
            if (t % 20 == 0) w.playSound(c, Sound.ENTITY_WARDEN_HEARTBEAT, 4f, 0.5f);
        }, () -> {
            core.remove();
            fx.remove(core);
            for (BlockDisplay d : orbs) {
                d.remove();
                fx.remove(d);
            }
            w.spawnParticle(Particle.EXPLOSION_EMITTER, c, 5, 3, 3, 3, 0);
            w.playSound(c, Sound.ENTITY_GENERIC_EXPLODE, 5f, 0.5f);
            w.playSound(c, Sound.ENTITY_WARDEN_SONIC_BOOM, 5f, 0.6f);
            hurtNear(c, 16, dmg(22), 1.8, false);
            debris(c, Material.OBSIDIAN, 20, 8f);
            debris(c, Material.CRYING_OBSIDIAN, 12, 8f);
        });
        return 110;
    }

    // ---- 7) Hizmetkârları çağır -----------------------------------------

    private int summon() {
        minions.removeIf(id -> {
            Entity e = Bukkit.getEntity(id);
            return e == null || !e.isValid();
        });
        int n = phase == 2 ? 3 : 5;
        for (int i = 0; i < n; i++) {
            double ang = i * Math.PI * 2 / n;
            Location l = ground(boss.getLocation().add(Math.cos(ang) * 6, 0, Math.sin(ang) * 6));
            spike(l, Material.BLACKSTONE, 1.4f, 3f, tilt(), 6, 10, 8);
            later(10, () -> {
                if (alive()) spawnMinion(l);
            });
        }
        boss.getWorld().playSound(boss.getLocation(), Sound.ENTITY_EVOKER_PREPARE_SUMMON, 4f, 0.6f);
        return 45;
    }

    private void spawnMinion(Location l) {
        WitherSkeleton m = l.getWorld().spawn(l, WitherSkeleton.class, e -> {
            e.customName(Component.text("Tanrının Hizmetkârı", NamedTextColor.DARK_GRAY));
            e.setPersistent(false);
            e.setRemoveWhenFarAway(true);
            e.getEquipment().setItemInMainHand(new ItemStack(Material.STONE_SWORD));
            e.getEquipment().setItemInMainHandDropChance(0f);
            attr(e, Attribute.MAX_HEALTH, 40);
            e.setHealth(40);
        });
        minions.add(m.getUniqueId());
        l.getWorld().spawnParticle(Particle.SOUL, l.clone().add(0, 1, 0), 20, 0.4, 0.8, 0.4, 0.05);
    }

    private void killMinions() {
        for (UUID id : minions) {
            Entity e = Bukkit.getEntity(id);
            if (e != null) e.remove();
        }
        minions.clear();
    }

    // ------------------------------------------------------------------ //
    //  Ölüm
    // ------------------------------------------------------------------ //

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        UUID id = e.getEntity().getUniqueId();

        if (boss != null && id.equals(boss.getUniqueId())) {
            e.getDrops().clear();
            e.setDroppedExp(8000);

            ItemStack blade = new ItemStack(Material.NETHERITE_SWORD);
            ItemMeta im = blade.getItemMeta();
            im.displayName(Component.text("Tanrı Kılıcı", NamedTextColor.GOLD, TextDecoration.BOLD)
                    .decoration(TextDecoration.ITALIC, false));
            im.addEnchant(Enchantment.SHARPNESS, 7, true);
            im.addEnchant(Enchantment.UNBREAKING, 5, true);
            im.addEnchant(Enchantment.FIRE_ASPECT, 2, true);
            blade.setItemMeta(im);
            e.getDrops().add(blade);
            e.getDrops().add(new ItemStack(Material.NETHER_STAR, 3));
            e.getDrops().add(new ItemStack(Material.NETHERITE_INGOT, 8));
            e.getDrops().add(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 4));

            Location l = e.getEntity().getLocation().clone();
            Player killer = e.getEntity().getKiller();
            for (Player p : nearby(l, 120)) {
                p.sendMessage(Component.text("☠ Kadim Tanrı yenildi!"
                        + (killer != null ? " Son vuruş: " + killer.getName() : ""), NamedTextColor.GOLD, TextDecoration.BOLD));
            }

            if (aiTask != null) aiTask.cancel();
            aiTask = null;
            active = false;
            killMinions();
            cleanupFx();
            aura.clear();
            if (bar != null) {
                bar.removeAll();
                bar = null;
            }
            boss = null;
            deathAnimation(l);
        } else if (minions.remove(id)) {
            e.getDrops().clear();
            e.setDroppedExp(20);
        }
    }

    private void deathAnimation(Location l) {
        World w = l.getWorld();
        Material[] mats = {Material.GOLD_BLOCK, Material.OBSIDIAN, Material.BLACKSTONE, Material.MAGMA_BLOCK, Material.CRYING_OBSIDIAN};
        w.playSound(l, Sound.ENTITY_WITHER_DEATH, 5f, 0.6f);

        repeatRaw(90, t -> {
            if (t % 2 == 0) {
                debris(l.clone().add(rnd.nextGaussian() * 2, 1, rnd.nextGaussian() * 2), mats[rnd.nextInt(mats.length)], 3, 0f);
            }
            if (t % 3 == 0) {
                double ang = rnd.nextDouble() * Math.PI * 2;
                double r = 2 + t * 0.08;
                Location s = ground(l.clone().add(Math.cos(ang) * r, 0, Math.sin(ang) * r));
                spike(s, mats[rnd.nextInt(mats.length)], 1f, 2f + rnd.nextFloat() * 3f, tilt(), 5, 8, 8);
            }
            if (t % 15 == 0) w.strikeLightningEffect(l.clone().add(rnd.nextGaussian() * 5, 0, rnd.nextGaussian() * 5));
            w.spawnParticle(Particle.SOUL, l.clone().add(0, t * 0.1, 0), 5, 0.5, 0.5, 0.5, 0.02);
        }, () -> {
            w.spawnParticle(Particle.EXPLOSION_EMITTER, l.clone().add(0, 3, 0), 6, 3, 2, 3, 0);
            w.playSound(l, Sound.ENTITY_GENERIC_EXPLODE, 5f, 0.5f);
            w.playSound(l, Sound.UI_TOAST_CHALLENGE_COMPLETE, 5f, 1f);
            Firework fw = w.spawn(l.clone().add(0, 2, 0), Firework.class, f -> {
                FireworkMeta meta = f.getFireworkMeta();
                meta.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.BALL_LARGE)
                        .withColor(Color.YELLOW, Color.ORANGE).withFade(Color.WHITE).flicker(true).trail(true).build());
                f.setFireworkMeta(meta);
            });
            fw.detonate();
        });
    }

    // ------------------------------------------------------------------ //
    //  Blok animasyon yardımcıları
    // ------------------------------------------------------------------ //

    /** Taban-merkezi (ox,oy,oz) olan, q ile döndürülmüş, ölçeklenmiş blok dönüşümü. */
    private Transformation tf(float ox, float oy, float oz, float sx, float sy, float sz, Quaternionf q) {
        Vector3f half = new Vector3f(sx / 2f, sy / 2f, sz / 2f);
        q.transform(half);
        Vector3f t = new Vector3f(ox - half.x, oy + sy / 2f - half.y, oz - half.z);
        return new Transformation(t, q, new Vector3f(sx, sy, sz), new Quaternionf());
    }

    private BlockDisplay display(Location l, Material m, float sx, float sy, float sz) {
        BlockDisplay d = l.getWorld().spawn(l, BlockDisplay.class, e -> {
            e.setBlock(m.createBlockData());
            e.setTransformation(tf(0, 0, 0, sx, sy, sz, new Quaternionf()));
            e.setBrightness(new Display.Brightness(15, 15));
            e.setPersistent(false);
            e.setTeleportDuration(1);
        });
        fx.add(d);
        return d;
    }

    private void morph(Display d, Transformation t, int ticks) {
        if (d == null || !d.isValid()) return;
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(ticks);
        d.setTransformation(t);
    }

    /** Yerden yükselen, bekleyen ve geri batan blok dikeni. */
    private void spike(Location l, Material m, float size, float height, Quaternionf tilt, int up, int stay, int down) {
        BlockDisplay d = display(l, m, size, height, size);
        d.setTransformation(tf(0, -height, 0, size, height, size, tilt));
        later(2, () -> morph(d, tf(0, 0, 0, size, height, size, tilt), up));
        later(2 + up + stay, () -> morph(d, tf(0, -height, 0, size, height, size, tilt), down));
        removeLater(d, 2 + up + stay + down + 2);
    }

    /** Havaya fırlayıp düşen blok parçaları. */
    private void debris(Location l, Material m, int count, float fall) {
        for (int i = 0; i < count; i++) {
            final float s = 0.25f + rnd.nextFloat() * 0.4f;
            final float dx = (rnd.nextFloat() - 0.5f) * 7f;
            final float dz = (rnd.nextFloat() - 0.5f) * 7f;
            final float h = 2f + rnd.nextFloat() * 4f;
            final Quaternionf q1 = new Quaternionf().rotationXYZ(rnd.nextFloat() * 6, rnd.nextFloat() * 6, rnd.nextFloat() * 6);
            final Quaternionf q2 = new Quaternionf().rotationXYZ(rnd.nextFloat() * 6, rnd.nextFloat() * 6, rnd.nextFloat() * 6);
            BlockDisplay d = display(l.clone().add(0, 0.3, 0), m, s, s, s);
            later(1, () -> morph(d, tf(dx * 0.5f, h, dz * 0.5f, s, s, s, q1), 7));
            later(8, () -> morph(d, tf(dx, -fall, dz, s, s, s, q2), 9));
            removeLater(d, 18);
        }
    }

    private Quaternionf tilt() {
        return new Quaternionf().rotationXYZ((rnd.nextFloat() - 0.5f) * 0.5f, rnd.nextFloat() * 3f, (rnd.nextFloat() - 0.5f) * 0.5f);
    }

    private void removeLater(Entity e, int ticks) {
        later(ticks, () -> {
            e.remove();
            fx.remove(e);
        });
    }

    private void cleanupFx() {
        for (Entity e : new ArrayList<>(fx)) {
            if (e.isValid()) e.remove();
        }
        fx.clear();
    }

    // ------------------------------------------------------------------ //
    //  Genel yardımcılar
    // ------------------------------------------------------------------ //

    private BukkitTask later(long ticks, Runnable r) {
        return Bukkit.getScheduler().runTaskLater(plugin, r, Math.max(0, ticks));
    }

    /** Boss yaşadığı sürece her tick çalışır; boss ölürse sessizce durur. */
    private void repeat(int duration, IntConsumer each, Runnable end) {
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (!alive()) {
                    cancel();
                    return;
                }
                if (t >= duration) {
                    cancel();
                    if (end != null) end.run();
                    return;
                }
                each.accept(t++);
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** Boss durumundan bağımsız (ölüm animasyonu için). */
    private void repeatRaw(int duration, IntConsumer each, Runnable end) {
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (t >= duration) {
                    cancel();
                    if (end != null) end.run();
                    return;
                }
                each.accept(t++);
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void attr(LivingEntity e, Attribute a, double v) {
        var inst = e.getAttribute(a);
        if (inst != null) inst.setBaseValue(v);
    }

    private double dmg(double base) {
        return base * (1 + 0.25 * (phase - 1));
    }

    private boolean vulnerable(Player p) {
        GameMode gm = p.getGameMode();
        return (gm == GameMode.SURVIVAL || gm == GameMode.ADVENTURE) && !p.isDead();
    }

    private Collection<Player> players(double r) {
        return boss.getWorld().getNearbyPlayers(boss.getLocation(), r, this::vulnerable);
    }

    private Collection<Player> nearby(Location l, double r) {
        return l.getWorld().getNearbyPlayers(l, r);
    }

    private Player nearestPlayer() {
        if (!alive()) return null;
        Location bl = boss.getLocation();
        Player best = null;
        double bd = Double.MAX_VALUE;
        for (Player p : players(64)) {
            double d = p.getLocation().distanceSquared(bl);
            if (d < bd) {
                bd = d;
                best = p;
            }
        }
        return best;
    }

    private Player pick(Collection<Player> c) {
        return new ArrayList<>(c).get(rnd.nextInt(c.size()));
    }

    private void hurtNear(Location c, double r, double dmg, double kb, boolean fire) {
        for (Player p : c.getWorld().getNearbyPlayers(c, r)) {
            if (!vulnerable(p)) continue;
            p.damage(dmg, boss);
            if (fire) p.setFireTicks(80);
            if (kb > 0) {
                Vector v = p.getLocation().toVector().subtract(c.toVector()).setY(0);
                if (v.lengthSquared() > 0.01) v.normalize().multiply(kb);
                v.setY(0.45);
                p.setVelocity(v);
            }
        }
    }

    /** Verilen konumun altındaki ilk katı bloğun üstünü döndürür. */
    private Location ground(Location l) {
        Location g = l.clone().add(0, 3, 0);
        int min = g.getWorld().getMinHeight();
        for (int i = 0; i < 18 && g.getBlockY() > min; i++) {
            if (!g.getBlock().isPassable()) break;
            g.add(0, -1, 0);
        }
        g.setY(g.getBlockY() + 1);
        return g;
    }

    private void ring(Location c, double r, int pts, Particle p) {
        World w = c.getWorld();
        for (int i = 0; i < pts; i++) {
            double a = i * 2 * Math.PI / pts;
            w.spawnParticle(p, c.getX() + Math.cos(a) * r, c.getY(), c.getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
    }

    private void ringDust(Location c, double r, int pts, Color col) {
        World w = c.getWorld();
        Particle.DustOptions opt = new Particle.DustOptions(col, 1.6f);
        for (int i = 0; i < pts; i++) {
            double a = i * 2 * Math.PI / pts;
            w.spawnParticle(Particle.DUST, c.getX() + Math.cos(a) * r, c.getY(), c.getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0, opt);
        }
    }
}
