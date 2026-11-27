package dev.smp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;
import java.util.function.Consumer;

/** RTP menüsü (Normal / Nether / End) + güvenli rastgele konum bulucu. */
public class Rtp implements Listener {
    static class Menu implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private static final Set<Material> BAD = EnumSet.of(Material.MAGMA_BLOCK, Material.CACTUS, Material.CAMPFIRE,
            Material.SOUL_CAMPFIRE, Material.FIRE, Material.SOUL_FIRE, Material.LAVA, Material.WATER, Material.POWDER_SNOW,
            Material.SWEET_BERRY_BUSH, Material.WITHER_ROSE, Material.POINTED_DRIPSTONE, Material.BEDROCK);

    private final AesirSMP pl;
    private final Random rnd = new Random();
    private final Set<UUID> busy = new HashSet<>();
    private final Map<UUID, Long> cd = new HashMap<>();

    public Rtp(AesirSMP pl) { this.pl = pl; }

    // ---------- Menü ----------
    public void openMenu(Player p) {
        Menu h = new Menu();
        Inventory inv = Bukkit.createInventory(h, 27, AesirSMP.comp(pl.getConfig().getString("menu.title", "RTP")));
        h.inv = inv;
        ItemStack fill = item(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < 27; i++) inv.setItem(i, fill);
        inv.setItem(11, item(Material.GRASS_BLOCK, "&a&lNormal Dünya", "&7Yarıçap: &f" + radius(World.Environment.NORMAL), "", "&eTıkla ve ışınlan!"));
        inv.setItem(13, item(Material.NETHERRACK, "&c&lNether", "&7Yarıçap: &f" + radius(World.Environment.NETHER), "", "&eTıkla ve ışınlan!"));
        inv.setItem(15, item(Material.END_STONE, "&d&lEnd", "&7Yarıçap: &f" + radius(World.Environment.THE_END), "", "&eTıkla ve ışınlan!"));
        p.openInventory(inv);
    }

    private ItemStack item(Material m, String name, String... lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta im = it.getItemMeta();
        im.displayName(AesirSMP.comp(name).decoration(TextDecoration.ITALIC, false));
        List<Component> l = new ArrayList<>();
        for (String s : lore) l.add(AesirSMP.comp(s).decoration(TextDecoration.ITALIC, false));
        im.lore(l);
        it.setItemMeta(im);
        return it;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder(false) instanceof Menu)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() != e.getInventory()) return;
        World.Environment env = switch (e.getSlot()) {
            case 11 -> World.Environment.NORMAL;
            case 13 -> World.Environment.NETHER;
            case 15 -> World.Environment.THE_END;
            default -> null;
        };
        if (env == null) return;
        p.closeInventory();
        World w = worldFor(env);
        if (w == null) { pl.msg(p, "&cBu dünya sunucuda bulunamadı."); return; }
        teleportRandom(p, w, radius(env), true);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder(false) instanceof Menu) e.setCancelled(true);
    }

    // ---------- Dünya / yarıçap ----------
    public World worldFor(World.Environment env) {
        String key = switch (env) {
            case NETHER -> "worlds.nether";
            case THE_END -> "worlds.end";
            default -> "worlds.overworld";
        };
        World w = Bukkit.getWorld(pl.getConfig().getString(key, ""));
        if (w != null) return w;
        for (World o : Bukkit.getWorlds()) if (o.getEnvironment() == env && !pl.lobby().isLobby(o)) return o;
        return null;
    }

    public int radius(World.Environment env) {
        return switch (env) {
            case NETHER -> pl.getConfig().getInt("rtp.nether-radius", 1000);
            case THE_END -> pl.getConfig().getInt("rtp.end-radius", 80);
            default -> pl.getConfig().getInt("rtp.overworld-radius", 3000);
        };
    }

    // ---------- Işınlama ----------
    public void teleportRandom(Player p, World w, int radius, boolean useCooldown) {
        UUID u = p.getUniqueId();
        if (busy.contains(u)) return;
        if (useCooldown && !p.hasPermission("aesirsmp.bypass")) {
            long cdMs = pl.getConfig().getInt("rtp.cooldown", 30) * 1000L;
            Long last = cd.get(u);
            if (last != null && System.currentTimeMillis() - last < cdMs) {
                pl.msg(p, "&cBeklemelisin: &e" + ((cdMs - (System.currentTimeMillis() - last)) / 1000 + 1) + "sn");
                return;
            }
        }
        busy.add(u);
        pl.msg(p, "&7Güvenli bir yer aranıyor...");
        find(w, radius, 25, loc -> {
            busy.remove(u);
            if (!p.isOnline()) return;
            if (loc == null) { pl.msg(p, "&cUygun yer bulunamadı, tekrar dene."); return; }
            if (useCooldown) cd.put(u, System.currentTimeMillis());
            p.teleportAsync(loc).thenAccept(ok -> {
                if (ok) pl.msg(p, "&aIşınlandın! &7(" + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ() + ")");
            });
        });
    }

    private void find(World w, int radius, int tries, Consumer<Location> done) {
        if (tries <= 0) { done.accept(null); return; }
        int x, z;
        if (w.getEnvironment() == World.Environment.THE_END) {
            double a = rnd.nextDouble() * Math.PI * 2, d = Math.sqrt(rnd.nextDouble()) * radius;
            x = (int) (Math.cos(a) * d); z = (int) (Math.sin(a) * d);
        } else {
            x = rnd.nextInt(radius * 2 + 1) - radius;
            z = rnd.nextInt(radius * 2 + 1) - radius;
        }
        final int fx = x, fz = z;
        w.getChunkAtAsync(fx >> 4, fz >> 4).thenAccept(ch -> Bukkit.getScheduler().runTask(pl, () -> {
            Location loc = null;
            try { loc = safe(w, fx, fz); } catch (Exception ignored) {}
            if (loc != null) done.accept(loc); else find(w, radius, tries - 1, done);
        })).exceptionally(ex -> { Bukkit.getScheduler().runTask(pl, () -> find(w, radius, tries - 1, done)); return null; });
    }

    private boolean ok(Block g) { return g.getType().isSolid() && !g.isLiquid() && !BAD.contains(g.getType()); }
    private boolean free(Block b) { return b.isPassable() && !b.isLiquid(); }

    private Location safe(World w, int x, int z) {
        int y = -1;
        if (w.getEnvironment() == World.Environment.NETHER) {
            for (int yy = 120; yy > 32; yy--) {
                if (ok(w.getBlockAt(x, yy, z)) && free(w.getBlockAt(x, yy + 1, z)) && free(w.getBlockAt(x, yy + 2, z))) { y = yy; break; }
            }
            if (y < 0) return null;
        } else {
            y = w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            if (y <= w.getMinHeight()) return null;
            if (!ok(w.getBlockAt(x, y, z)) || !free(w.getBlockAt(x, y + 1, z)) || !free(w.getBlockAt(x, y + 2, z))) return null;
        }
        Location loc = new Location(w, x + 0.5, y + 1, z + 0.5);
        return w.getWorldBorder().isInside(loc) ? loc : null;
    }
}
