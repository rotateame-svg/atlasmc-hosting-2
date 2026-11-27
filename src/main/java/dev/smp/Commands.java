
package dev.smp;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

public class Commands implements TabExecutor {

    private final AesirSMP pl;
    private final Map<UUID, UUID> tpaReq = new HashMap<>();
    private final Map<UUID, Long> tpaTime = new HashMap<>();

    public Commands(AesirSMP pl) {
        this.pl = pl;
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String l, String[] a) {

        String cmd = c.getName().toLowerCase();

        if (cmd.equals("smpreload")) {
            pl.reloadConfig();
            s.sendMessage(AesirSMP.color("&aConfig yenilendi."));
            return true;
        }

        if (cmd.equals("ecoadmin")) return eco(s, a);

        if (cmd.equals("dunyaekle")) {
            pl.lobby().install(s);
            return true;
        }

        if (!(s instanceof Player p)) {
            s.sendMessage("Bu komut sadece oyuncular içindir.");
            return true;
        }

        UUID u = p.getUniqueId();
        DataManager d = pl.data();

        switch (cmd) {

            case "spawn" -> {
                Location sp = pl.lobby().spawn();

                if (sp == null) sp = d.getSpawn();

                if (sp == null) {
                    pl.msg(p, "&cSpawn ayarlanmamış. (/dunyaekle veya /setspawn)");
                    return true;
                }

                tp(p, sp);
            }

            case "setspawn" -> {
                d.setSpawn(p.getLocation());
                pl.msg(p, "&aSpawn ayarlandı.");
            }

            case "sethome" -> {
                String name = a.length > 0 ? a[0].toLowerCase() : "home";
                int max = pl.getConfig().getInt("homes.max", 3);

                if (!d.homes(u).contains(name)
                        && d.homes(u).size() >= max
                        && !p.hasPermission("aesirsmp.homes.unlimited")) {

                    pl.msg(p, "&cEn fazla &e" + max + " &chome ayarlayabilirsin.");
                    return true;
                }

                d.setHome(u, name, p.getLocation());
                pl.msg(p, "&aHome &e" + name + " &aayarlandı.");
            }

            case "home" -> {
                String name = a.length > 0 ? a[0].toLowerCase() : "home";
                Location h = d.getHome(u, name);

                if (h == null) {
                    pl.msg(p, "&cHome bulunamadı. &7/homes");
                    return true;
                }

                tp(p, h);
            }

            case "delhome" -> {
                if (a.length < 1) {
                    pl.msg(p, "&cKullanım: /delhome <isim>");
                    return true;
                }

                if (d.getHome(u, a[0]) == null) {
                    pl.msg(p, "&cHome bulunamadı.");
                    return true;
                }

                d.delHome(u, a[0]);
                pl.msg(p, "&aHome silindi.");
            }

            case "homes" -> {
                pl.msg(p, "&eHome'ların: &f" +
                        (d.homes(u).isEmpty() ? "yok" : String.join(", ", d.homes(u))));
            }

            case "tpa" -> {
                if (a.length < 1) {
                    pl.msg(p, "&cKullanım: /tpa <oyuncu>");
                    return true;
                }

                Player t = Bukkit.getPlayerExact(a[0]);

                if (t == null || t == p) {
                    pl.msg(p, "&cOyuncu bulunamadı.");
                    return true;
                }

                tpaReq.put(t.getUniqueId(), u);
                tpaTime.put(t.getUniqueId(), System.currentTimeMillis());

                pl.msg(p, "&e" + t.getName() + " &7oyuncusuna istek gönderildi.");
                pl.msg(t, "&e" + p.getName() + " &7sana ışınlanmak istiyor. &a/tpaccept &7veya &c/tpdeny");
            }

            case "tpaccept" -> {
                Player from = pending(p);

                if (from == null) {
                    pl.msg(p, "&cBekleyen istek yok.");
                    return true;
                }

                tpaReq.remove(u);
                tpaTime.remove(u);

                pl.msg(p, "&aİstek kabul edildi.");
                tp(from, p.getLocation());
            }

            case "tpdeny" -> {
                Player from = pending(p);

                if (from == null) {
                    pl.msg(p, "&cBekleyen istek yok.");
                    return true;
                }

                tpaReq.remove(u);
                tpaTime.remove(u);

                pl.msg(p, "&cİstek reddedildi.");
                pl.msg(from, "&c" + p.getName() + " isteğini reddetti.");
            }

            case "rtp" -> pl.rtp().openMenu(p);

            case "depo" -> pl.depo().open(p);

            case "ah" -> pl.ah().command(p, a);

            case "order" -> pl.orders().command(p, a);

            case "kazma" -> {
                Player t = a.length > 0 ? Bukkit.getPlayerExact(a[0]) : p;

                if (t == null) {
                    pl.msg(p, "&cOyuncu bulunamadı.");
                    return true;
                }

                t.getInventory().addItem(pl.pickaxe().create());
                pl.msg(p, "&aKristal Kazma verildi: &f" + t.getName());
            }

            case "rtpnc" -> {
                Location loc = p.getLocation();
                loc.setYaw(loc.getYaw() + 180);

                pl.npcs().spawn(loc, "rtp");
                pl.msg(p, "&aRTP NPC'si oluşturuldu.");
            }

            case "lobbynpc" -> {
                Location loc = p.getLocation();
                loc.setYaw(loc.getYaw() + 180);

                pl.npcs().spawn(loc, "lobby");
                pl.msg(p, "&aSurvival NPC'si oluşturuldu.");
            }

            case "npcsil" -> {
                pl.msg(p,
                        pl.npcs().removeNearest(p.getLocation(), 5) > 0
                                ? "&aNPC silindi."
                                : "&c5 blok içinde NPC yok.");
            }

            case "setlobbyspawn" -> {
                if (!pl.lobby().isLobby(p.getWorld())) {
                    pl.msg(p, "&cLobi dünyasında olmalısın.");
                    return true;
                }

                d.setLobbySpawn(p.getLocation());
                d.save();

                pl.msg(p, "&aLobi spawn noktası ayarlandı.");
            }

            case "bal" -> {
                Player t = (a.length > 0 && p.hasPermission("aesirsmp.admin"))
                        ? Bukkit.getPlayerExact(a[0])
                        : p;

                if (t == null) {
                    pl.msg(p, "&cOyuncu bulunamadı.");
                    return true;
                }

                pl.msg(p, "&6Bakiye: &f" +
                        String.format(Locale.GERMANY, "%,d", d.getMoney(t.getUniqueId())));
            }

            case "pay" -> {
                if (a.length < 2) {
                    pl.msg(p, "&cKullanım: /pay <oyuncu> <miktar>");
                    return true;
                }

                Player t = Bukkit.getPlayerExact(a[0]);

                if (t == null || t == p) {
                    pl.msg(p, "&cOyuncu bulunamadı.");
                    return true;
                }

                long amt;

                try {
                    amt = Long.parseLong(a[1]);
                } catch (NumberFormatException ex) {
                    pl.msg(p, "&cGeçersiz miktar.");
                    return true;
                }

                if (amt <= 0) {
                    pl.msg(p, "&cMiktar 0'dan büyük olmalı.");
                    return true;
                }

                if (d.getMoney(u) < amt) {
                    pl.msg(p, "&cYeterli paran yok.");
                    return true;
                }

                d.addMoney(u, -amt);
                d.addMoney(t.getUniqueId(), amt);

                pl.msg(p, "&e" + t.getName() + " &7oyuncusuna &6" + amt + " &7gönderdin.");
                pl.msg(t, "&e" + p.getName() + " &7sana &6" + amt + " &7gönderdi.");
            }
        }

        return true;
    }

    private boolean eco(CommandSender s, String[] a) {

        if (a.length < 3) {
            s.sendMessage("Kullanım: /ecoadmin <give|take|set> <oyuncu> <miktar>");
            return true;
        }

        Player t = Bukkit.getPlayerExact(a[1]);

        if (t == null) {
            s.sendMessage("Oyuncu bulunamadı.");
            return true;
        }

        long amt;

        try {
            amt = Long.parseLong(a[2]);
        } catch (NumberFormatException e) {
            s.sendMessage("Geçersiz miktar.");
            return true;
        }

        UUID u = t.getUniqueId();

        switch (a[0].toLowerCase()) {

            case "give" -> pl.data().addMoney(u, amt);

            case "take" -> pl.data().addMoney(u, -amt);

            case "set" -> pl.data().setMoney(u, amt);

            default -> {
                s.sendMessage("give / take / set");
                return true;
            }
        }

        s.sendMessage("Tamam. Yeni bakiye: " + pl.data().getMoney(u));
        return true;
    }

    private Player pending(Player target) {

        UUID from = tpaReq.get(target.getUniqueId());
        Long time = tpaTime.get(target.getUniqueId());

        if (from == null || time == null) return null;

        if (System.currentTimeMillis() - time >
                pl.getConfig().getInt("teleport.tpa-expire", 60) * 1000L) {

            tpaReq.remove(target.getUniqueId());
            tpaTime.remove(target.getUniqueId());

            return null;
        }

        return Bukkit.getPlayer(from);
    }

    private void tp(Player p, Location dest) {

        int delay = pl.getConfig().getInt("teleport.delay", 3);

        if (delay <= 0 || p.hasPermission("aesirsmp.bypass")) {
            p.teleport(dest);
            return;
        }

        Location start = p.getLocation();

        pl.msg(p, "&7Işınlanıyorsun, &e" + delay + "sn &7kıpırdama...");

        new BukkitRunnable() {

            int t = delay;

            @Override
            public void run() {

                if (!p.isOnline()) {
                    cancel();
                    return;
                }

                Location now = p.getLocation();

                if (now.getWorld() != start.getWorld()
                        || now.distanceSquared(start) > 0.5) {

                    pl.msg(p, "&cHareket ettin, ışınlanma iptal.");
                    cancel();
                    return;
                }

                if (--t <= 0) {
                    p.teleport(dest);
                    pl.msg(p, "&aIşınlandın!");
                    cancel();
                }
            }

        }.runTaskTimer(pl, 20L, 20L);
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] a) {

        if (s instanceof Player p
                && a.length == 1
                && (c.getName().equals("home") || c.getName().equals("delhome"))) {

            return new ArrayList<>(pl.data().homes(p.getUniqueId()));
        }

        if (c.getName().equals("ecoadmin") && a.length == 1) {
            return List.of("give", "take", "set");
        }

        if (c.getName().equals("ah") && a.length == 1) {
            return List.of("sat");
        }

        if (c.getName().equals("order") && a.length == 1) {
            return List.of("olustur", "liste", "al", "iptal");
        }

        return null;
    }
}
