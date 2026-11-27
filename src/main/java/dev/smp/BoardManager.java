package dev.smp;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Sadece sidebar scoreboard. TAB listesine/isim etiketlerine DOKUNMAZ. */
public class BoardManager {
    private static final String OBJ = "aesirsmp";
    private final AesirSMP plugin;

    public BoardManager(AesirSMP plugin) { this.plugin = plugin; }

    public void create(Player p) {
        Scoreboard sb = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective o = sb.registerNewObjective(OBJ, Criteria.DUMMY, AesirSMP.comp(plugin.getConfig().getString("scoreboard.title", "SMP")));
        o.setDisplaySlot(DisplaySlot.SIDEBAR);
        List<String> lines = plugin.getConfig().getStringList("scoreboard.lines");
        int n = Math.min(lines.size(), 15);
        for (int i = 0; i < n; i++) {
            Team t = sb.registerNewTeam("l" + i);
            String entry = ChatColor.values()[i] + "" + ChatColor.RESET;
            t.addEntry(entry);
            o.getScore(entry).setScore(n - i);
        }
        p.setScoreboard(sb);
        update(p);
    }

    public void remove(Player p) {
        p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
    }

    public void update(Player p) {
        Scoreboard sb = p.getScoreboard();
        if (sb.getObjective(OBJ) == null) { create(p); return; }
        List<String> lines = plugin.getConfig().getStringList("scoreboard.lines");
        int n = Math.min(lines.size(), 15);
        for (int i = 0; i < n; i++) {
            Team t = sb.getTeam("l" + i);
            if (t == null) { create(p); return; }
            t.prefix(AesirSMP.comp(replace(lines.get(i), p)));
        }
    }

    private String replace(String s, Player p) {
        UUID u = p.getUniqueId();
        DataManager d = plugin.data();
        return s.replace("%player%", p.getName())
                .replace("%money%", String.format(Locale.GERMANY, "%,d", d.getMoney(u)))
                .replace("%kills%", String.valueOf(d.getInt(u, "kills")))
                .replace("%deaths%", String.valueOf(d.getInt(u, "deaths")))
                .replace("%playtime%", time(d.getInt(u, "playtime")))
                .replace("%ping%", String.valueOf(p.getPing()))
                .replace("%online%", String.valueOf(Bukkit.getOnlinePlayers().size()))
                .replace("%max%", String.valueOf(Bukkit.getMaxPlayers()))
                .replace("%world%", p.getWorld().getName())
                .replace("%x%", String.valueOf(p.getLocation().getBlockX()))
                .replace("%y%", String.valueOf(p.getLocation().getBlockY()))
                .replace("%z%", String.valueOf(p.getLocation().getBlockZ()));
    }

    public static String time(int sec) {
        int h = sec / 3600, m = (sec % 3600) / 60;
        return h + "sa " + m + "dk";
    }
}
