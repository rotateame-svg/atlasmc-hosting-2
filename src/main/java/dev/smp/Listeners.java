package dev.smp;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

public class Listeners implements Listener {
    private final AesirSMP plugin;
    public Listeners(AesirSMP plugin) { this.plugin = plugin; }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        boolean first = !plugin.data().exists(p.getUniqueId());
        if (first) {
            plugin.data().setMoney(p.getUniqueId(), plugin.getConfig().getLong("economy.start-balance", 0));
            Location sp = plugin.lobby().spawn();
            if (sp == null) sp = plugin.data().getSpawn();
            if (sp != null) p.teleport(sp);
        }
        plugin.board().create(p);
        e.joinMessage(AesirSMP.comp(plugin.getConfig().getString("messages.join", "").replace("%player%", p.getName())));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.board().remove(e.getPlayer());
        e.quitMessage(AesirSMP.comp(plugin.getConfig().getString("messages.quit", "").replace("%player%", e.getPlayer().getName())));
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player v = e.getEntity();
        plugin.data().addInt(v.getUniqueId(), "deaths", 1);
        Player k = v.getKiller();
        if (k != null && !k.equals(v)) {
            plugin.data().addInt(k.getUniqueId(), "kills", 1);
            long reward = plugin.getConfig().getLong("economy.kill-reward", 0);
            if (reward > 0) {
                plugin.data().addMoney(k.getUniqueId(), reward);
                plugin.msg(k, "&a" + v.getName() + " &7öldürdün! &6+" + reward + " para");
            }
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        if (!e.isBedSpawn() && !e.isAnchorSpawn()) {
            Location sp = plugin.lobby().spawn();
            if (sp == null) sp = plugin.data().getSpawn();
            if (sp != null) e.setRespawnLocation(sp);
        }
    }
}
