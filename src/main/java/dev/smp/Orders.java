package dev.smp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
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

/**
 * /order: alım emirleri. Oyuncu "şu eşyadan şu kadar, adedi şu fiyata alırım" der (para baştan bloke edilir),
 * diğer oyuncular menüden tıklayıp envanterindekini satar. Sipariş limiti rank'a göre.
 */
public class Orders implements Listener {
    static class Holder implements InventoryHolder {
        Inventory inv; int page; final List<Integer> ids = new ArrayList<>();
        @Override public Inventory getInventory() { return inv; }
    }

    private final AesirSMP pl;
    public Orders(AesirSMP pl) { this.pl = pl; }

    private YamlConfiguration y() { return pl.data().raw(); }
    private String b(int id) { return "orders.list." + id; }

    private List<Integer> allIds() {
        List<Integer> l = new ArrayList<>();
        ConfigurationSection s = y().getConfigurationSection("orders.list");
        if (s != null) for (String k : s.getKeys(false)) l.add(Integer.parseInt(k));
        Collections.sort(l);
        return l;
    }

    private List<Integer> mine(UUID u) {
        List<Integer> l = new ArrayList<>();
        for (int id : allIds()) if (u.toString().equals(y().getString(b(id) + ".owner"))) l.add(id);
        return l;
    }

    private int activeCount(UUID u) {
        int c = 0;
        for (int id : mine(u)) if (y().getInt(b(id) + ".remaining") > 0) c++;
        return c;
    }

    private static String nice(Material m) { return m.name().toLowerCase().replace('_', ' '); }

    public void command(Player p, String[] a) {
        UUID u = p.getUniqueId();
        String sub = a.length > 0 ? a[0].toLowerCase() : "";
        switch (sub) {
            case "olustur", "create" -> {
                if (a.length < 4) { pl.msg(p, "&cKullanım: /order olustur <eşya> <miktar> <adet fiyatı>"); return; }
                Material m = Material.matchMaterial(a[1]);
                if (m == null || !m.isItem() || m.isAir()) { pl.msg(p, "&cGeçersiz eşya."); return; }
                int amount; long price;
                try { amount = Integer.parseInt(a[2]); price = Long.parseLong(a[3]); }
                catch (NumberFormatException e) { pl.msg(p, "&cMiktar ve fiyat sayı olmalı."); return; }
                if (amount <= 0 || amount > 100000 || price <= 0 || price > 10_000_000L) { pl.msg(p, "&cMiktar 1-100000, fiyat 1-10.000.000 olmalı."); return; }
                int limit = pl.ranks().of(p).order();
                if (!RankManager.allows(limit, activeCount(u))) {
                    pl.msg(p, "&cOrder limitin doldu! &7(" + RankManager.show(limit) + ") Rank'ını yükselterek artırabilirsin.");
                    return;
                }
                long total = amount * price;
                if (pl.data().getMoney(u) < total) { pl.msg(p, "&cYeterli paran yok. Gereken: &6" + total); return; }
                pl.data().addMoney(u, -total);
                int id = y().getInt("orders.next-id", 1);
                y().set("orders.next-id", id + 1);
                y().set(b(id) + ".owner", u.toString());
                y().set(b(id) + ".name", p.getName());
                y().set(b(id) + ".material", m.name());
                y().set(b(id) + ".remaining", amount);
                y().set(b(id) + ".collected", 0);
                y().set(b(id) + ".price", price);
                pl.msg(p, "&aOrder #" + id + " oluşturuldu: &f" + amount + "x " + nice(m) + " &7(adet &6" + price + "&7, toplam &6" + total + " &7bloke edildi)");
            }
            case "liste", "list" -> {
                List<Integer> l = mine(u);
                if (l.isEmpty()) { pl.msg(p, "&7Orderın yok."); return; }
                for (int id : l)
                    pl.msg(p, "&e#" + id + " &f" + nice(Material.valueOf(y().getString(b(id) + ".material"))) + " &7kalan: &f" + y().getInt(b(id) + ".remaining")
                            + " &7toplanan: &a" + y().getInt(b(id) + ".collected") + " &7adet: &6" + y().getLong(b(id) + ".price"));
            }
            case "al", "claim" -> claim(p);
            case "iptal", "cancel" -> {
                if (a.length < 2) { pl.msg(p, "&cKullanım: /order iptal <id>"); return; }
                int id;
                try { id = Integer.parseInt(a[1].replace("#", "")); } catch (NumberFormatException e) { pl.msg(p, "&cGeçersiz id."); return; }
                if (!y().contains(b(id)) || !u.toString().equals(y().getString(b(id) + ".owner"))) { pl.msg(p, "&cBu sana ait bir order değil."); return; }
                int rem = y().getInt(b(id) + ".remaining");
                long refund = rem * y().getLong(b(id) + ".price");
                pl.data().addMoney(u, refund);
                y().set(b(id) + ".remaining", 0);
                if (y().getInt(b(id) + ".collected") == 0) y().set(b(id), null);
                pl.msg(p, "&aOrder iptal edildi, &6" + refund + " &aiade edildi. &7(Toplanan eşyalar için /order al)");
            }
            default -> open(p, 0);
        }
    }

    private void claim(Player p) {
        UUID u = p.getUniqueId();
        int total = 0;
        for (int id : mine(u)) {
            int c = y().getInt(b(id) + ".collected");
            if (c > 0) {
                Material m = Material.valueOf(y().getString(b(id) + ".material"));
                int left = c;
                while (left > 0) {
                    int t = Math.min(left, m.getMaxStackSize());
                    for (ItemStack rest : p.getInventory().addItem(new ItemStack(m, t)).values())
                        p.getWorld().dropItemNaturally(p.getLocation(), rest);
                    left -= t;
                }
                total += c;
                y().set(b(id) + ".collected", 0);
            }
            if (y().getInt(b(id) + ".remaining") == 0) y().set(b(id), null);
        }
        pl.msg(p, total > 0 ? "&a" + total + " adet eşya teslim aldın." : "&7Teslim alınacak eşya yok.");
    }

    public void open(Player p, int page) {
        List<Integer> ids = new ArrayList<>();
        for (int id : allIds()) if (y().getInt(b(id) + ".remaining") > 0) ids.add(id);
        int pages = Math.max(1, (ids.size() + 44) / 45);
        page = Math.max(0, Math.min(page, pages - 1));
        Holder h = new Holder();
        h.page = page;
        Inventory inv = Bukkit.createInventory(h, 54, AesirSMP.comp("&6&lOrderlar &8» &7Sayfa " + (page + 1) + "/" + pages));
        h.inv = inv;
        for (int i = 0; i < 45; i++) {
            int idx = page * 45 + i;
            if (idx >= ids.size()) break;
            int id = ids.get(idx);
            Material m = Material.valueOf(y().getString(b(id) + ".material"));
            int rem = y().getInt(b(id) + ".remaining");
            long price = y().getLong(b(id) + ".price");
            ItemStack it = new ItemStack(m, Math.max(1, Math.min(64, rem)));
            ItemMeta im = it.getItemMeta();
            im.displayName(line("&e" + nice(m) + " &7x" + rem));
            im.lore(List.of(line("&7Alıcı: &f" + y().getString(b(id) + ".name", "?")), line("&7Adet fiyatı: &6" + price),
                    line("&7Kalan toplam: &6" + (rem * price)), Component.empty(), line("&aTıkla: envanterindekileri sat")));
            it.setItemMeta(im);
            inv.setItem(i, it);
            h.ids.add(id);
        }
        if (page > 0) inv.setItem(45, nav(Material.ARROW, "&e◀ Önceki sayfa"));
        if (page < pages - 1) inv.setItem(53, nav(Material.ARROW, "&eSonraki sayfa ▶"));
        inv.setItem(49, nav(Material.PAPER, "&6Order limitin: &f" + activeCount(p.getUniqueId()) + "/" + RankManager.show(pl.ranks().of(p).order())));
        p.openInventory(inv);
    }

    private Component line(String s) { return AesirSMP.comp(s).decoration(TextDecoration.ITALIC, false); }

    private ItemStack nav(Material m, String name) {
        ItemStack it = new ItemStack(m);
        ItemMeta im = it.getItemMeta();
        im.displayName(line(name));
        it.setItemMeta(im);
        return it;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder(false) instanceof Holder h)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != e.getInventory()) return;
        int s = e.getSlot();
        if (s == 45 && h.page > 0) { Bukkit.getScheduler().runTask(pl, () -> open(p, h.page - 1)); return; }
        if (s == 53) { Bukkit.getScheduler().runTask(pl, () -> open(p, h.page + 1)); return; }
        if (s >= 45 || s >= h.ids.size()) return;
        int id = h.ids.get(s);
        Bukkit.getScheduler().runTask(pl, () -> { fill(p, id); open(p, h.page); });
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) { if (e.getInventory().getHolder(false) instanceof Holder) e.setCancelled(true); }

    /** Oyuncu envanterindeki (özel isim/büyüsü olmayan) eşyaları order'a satar. */
    private void fill(Player p, int id) {
        if (!y().contains(b(id))) { pl.msg(p, "&cBu order artık yok."); return; }
        UUID u = p.getUniqueId();
        UUID owner = UUID.fromString(y().getString(b(id) + ".owner"));
        if (owner.equals(u)) { pl.msg(p, "&cKendi orderını dolduramazsın."); return; }
        Material m = Material.valueOf(y().getString(b(id) + ".material"));
        int remaining = y().getInt(b(id) + ".remaining");
        long price = y().getLong(b(id) + ".price");
        ItemStack[] c = p.getInventory().getStorageContents();
        int have = 0;
        for (ItemStack it : c) if (it != null && it.getType() == m && !it.hasItemMeta()) have += it.getAmount();
        int sold = Math.min(have, remaining);
        if (sold <= 0) { pl.msg(p, "&cEnvanterinde satılabilir &f" + nice(m) + " &cyok."); return; }
        int need = sold;
        for (int i = 0; i < c.length && need > 0; i++) {
            ItemStack it = c[i];
            if (it == null || it.getType() != m || it.hasItemMeta()) continue;
            int t = Math.min(need, it.getAmount());
            if (t == it.getAmount()) c[i] = null; else it.setAmount(it.getAmount() - t);
            need -= t;
        }
        p.getInventory().setStorageContents(c);
        long pay = sold * price;
        pl.data().addMoney(u, pay);
        y().set(b(id) + ".remaining", remaining - sold);
        y().set(b(id) + ".collected", y().getInt(b(id) + ".collected") + sold);
        pl.msg(p, "&a" + sold + "x " + nice(m) + " sattın! &6+" + pay);
        Player op = Bukkit.getPlayer(owner);
        if (op != null) pl.msg(op, "&e" + p.getName() + " &7orderını doldurdu: &f" + sold + "x " + nice(m) + " &7(/order al)");
    }
}
