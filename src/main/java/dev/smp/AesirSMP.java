package dev.smp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class AesirSMP extends JavaPlugin {
    private DataManager data;
    private BoardManager board;
    private LobbyManager lobby;
    private NpcManager npcs;
    private Rtp rtp;
    private RankManager ranks;
    private Depo depo;
    private AuctionHouse ah;
    private Orders orders;
    private Pickaxe pickaxe;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        data = new DataManager(this);
        board = new BoardManager(this);
        lobby = new LobbyManager(this);
        npcs = new NpcManager(this);
        rtp = new Rtp(this);
        ranks = new RankManager(this);
        depo = new Depo(this);
        ah = new AuctionHouse(this);
        orders = new Orders(this);
        pickaxe = new Pickaxe(this);
        getServer().getPluginManager().registerEvents(new Listeners(this), this);
        getServer().getPluginManager().registerEvents(new LobbyListener(this), this);
        getServer().getPluginManager().registerEvents(rtp, this);
        for (org.bukkit.event.Listener l : new org.bukkit.event.Listener[]{depo, ah, orders, pickaxe}) getServer().getPluginManager().registerEvents(l, this);

        Commands cmds = new Commands(this);
        for (String name : getDescription().getCommands().keySet()) {
            PluginCommand pc = getCommand(name);
            if (pc != null) { pc.setExecutor(cmds); pc.setTabCompleter(cmds); }
        }

        for (Player p : Bukkit.getOnlinePlayers()) board.create(p);

        // Lobi dünyası (daha önce /dunyaekle yapıldıysa) ilk tick'te yüklenir; lobide hep gündüz
        Bukkit.getScheduler().runTask(this, () -> lobby.loadIfInstalled());
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            org.bukkit.World lw = lobby.world();
            if (lw != null) lw.setTime(6000);
        }, 200L, 200L);

        // Her saniye: oyun süresi + scoreboard güncelle
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                data.addInt(p.getUniqueId(), "playtime", 1);
                board.update(p);
            }
        }, 20L, 20L);
        // Otomatik kayıt (5 dk)
        Bukkit.getScheduler().runTaskTimer(this, () -> data.save(), 6000L, 6000L);
    }

    @Override
    public void onDisable() {
        // Açık depoları kapat ki içerik kaydedilsin
        for (Player p : Bukkit.getOnlinePlayers())
            if (p.getOpenInventory().getTopInventory().getHolder(false) instanceof Depo.Holder) p.closeInventory();
        if (data != null) data.save();
    }

    public DataManager data() { return data; }
    public BoardManager board() { return board; }

    public LobbyManager lobby() { return lobby; }
    public NpcManager npcs() { return npcs; }
    public Rtp rtp() { return rtp; }
    public RankManager ranks() { return ranks; }
    public Depo depo() { return depo; }
    public AuctionHouse ah() { return ah; }
    public Orders orders() { return orders; }
    public Pickaxe pickaxe() { return pickaxe; }

    public static String color(String s) { return ChatColor.translateAlternateColorCodes('&', s); }
    public static Component comp(String s) { return LegacyComponentSerializer.legacySection().deserialize(color(s)); }
    public void msg(Player p, String s) { p.sendMessage(color(getConfig().getString("prefix", "") + s)); }
}
