package dev.smp;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

/**
 * LuckPerms bağlantısı: oyuncunun LuckPerms grubu Bukkit'te "group.<grup>" yetkisi olarak görünür.
 * config.yml -> ranks.order sırasıyla (yüksekten düşüğe) ilk eşleşen rank geçerli olur.
 * Limit -1 = sınırsız.
 */
public class RankManager {
    public record Rank(String key, int depo, int ah, int order) {}

    private final AesirSMP pl;
    public RankManager(AesirSMP pl) { this.pl = pl; }

    public Rank of(Player p) {
        FileConfiguration c = pl.getConfig();
        String chosen = "default";
        if (p.hasPermission("aesirsmp.unlimited")) {
            chosen = "kurucu";
        } else {
            for (String k : c.getStringList("ranks.order")) {
                String group = c.getString("ranks." + k + ".group", k);
                if (k.equals("default") || p.hasPermission("group." + group)) { chosen = k; break; }
            }
        }
        String b = "ranks." + chosen + ".";
        return new Rank(chosen, c.getInt(b + "depo-slots", 5), c.getInt(b + "ah-limit", 3), c.getInt(b + "order-limit", 3));
    }

    public int depoSlots(Player p) {
        int n = of(p).depo();
        return n < 0 ? 54 : Math.min(54, n);
    }

    public static boolean allows(int limit, int current) { return limit < 0 || current < limit; }
    public static String show(int limit) { return limit < 0 ? "∞" : String.valueOf(limit); }
}
