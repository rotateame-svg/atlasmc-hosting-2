package dev.smp;

import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.Set;
import java.util.UUID;

public class DataManager {
    private final AesirSMP plugin;
    private final File file;
    private final YamlConfiguration yml;

    public DataManager(AesirSMP plugin) {
        this.plugin = plugin;
        plugin.getDataFolder().mkdirs();
        file = new File(plugin.getDataFolder(), "data.yml");
        yml = YamlConfiguration.loadConfiguration(file);
    }

    public void save() {
        try { yml.save(file); } catch (IOException e) { plugin.getLogger().warning("data.yml kaydedilemedi: " + e.getMessage()); }
    }

    private String k(UUID u, String key) { return "p." + u + "." + key; }

    public boolean exists(UUID u) { return yml.contains("p." + u); }

    // Para
    public long getMoney(UUID u) { return yml.getLong(k(u, "money"), plugin.getConfig().getLong("economy.start-balance", 0)); }
    public void setMoney(UUID u, long v) { yml.set(k(u, "money"), Math.max(0, v)); }
    public void addMoney(UUID u, long v) { setMoney(u, getMoney(u) + v); }

    // Sayaçlar (kills, deaths, playtime)
    public int getInt(UUID u, String key) { return yml.getInt(k(u, key), 0); }
    public void addInt(UUID u, String key, int v) { yml.set(k(u, key), getInt(u, key) + v); }

    // Homes
    public Set<String> homes(UUID u) {
        ConfigurationSection s = yml.getConfigurationSection(k(u, "homes"));
        return s == null ? Collections.emptySet() : s.getKeys(false);
    }
    public Location getHome(UUID u, String name) { return yml.getLocation(k(u, "homes." + name.toLowerCase())); }
    public void setHome(UUID u, String name, Location l) { yml.set(k(u, "homes." + name.toLowerCase()), l); }
    public void delHome(UUID u, String name) { yml.set(k(u, "homes." + name.toLowerCase()), null); }

    // Depo
    public ItemStack getDepoItem(UUID u, int i) { return yml.getItemStack(k(u, "depo." + i)); }
    public void setDepoItem(UUID u, int i, ItemStack it) { yml.set(k(u, "depo." + i), (it == null || it.getType().isAir()) ? null : it); }
    public YamlConfiguration raw() { return yml; }

    // Bayraklar / lobi
    public boolean getFlag(String key) { return yml.getBoolean(key, false); }
    public void setFlag(String key, boolean v) { yml.set(key, v); }
    public Location getLobbySpawn() { return yml.getLocation("lobby-spawn"); }
    public void setLobbySpawn(Location l) { yml.set("lobby-spawn", l); }

    // Spawn
    public Location getSpawn() { return yml.getLocation("spawn"); }
    public void setSpawn(Location l) { yml.set("spawn", l); }
}
