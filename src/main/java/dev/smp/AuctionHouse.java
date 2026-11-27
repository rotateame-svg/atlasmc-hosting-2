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

/** /ah: açık artırma yerine basit pazar. Satış limiti rank'a göre. */
public class AuctionHouse implements Listener {
    static class Holder implements InventoryHolder {
        Inventory inv; int page; final List<Integer> ids = new ArrayList<>();
        @Override public Inventory getInventory() { return inv; }
    }

    private final AesirSMP pl;
    public AuctionHouse(AesirSMP pl) { this.pl = pl; }

    private YamlConfiguration y() { return pl.data().raw(); }

    private List<Integer> allIds() {
        List<Integer> l = new ArrayList<>();
        ConfigurationSection s = y().getConfigurationSection("ah.listings");
        if (s != null) for (String k : s.getKeys(false)) l.add(Integer.parseInt(k));
        Collections.sort(l);
        return l;
    }

    private int countOf(UUID u) {
        int c = 0;
        for (int id : allIds()) if (u.toString().equals(y().getString("ah.listings." + id + ".seller"))) c++;
        return c;
    }

    public void command(Player p, String[] a) {
        if (a.length >= 1 && (a[0].equalsIgnoreCase("sat") || a[0].equalsIgnoreCase("sell"))) {
            if (a.length < 2) { pl.msg(p, "&cKullanım: /ah sat <fiyat> &7(elindeki eşyayı satar)"); return; }
            long price;
            try { price = Long.parseLong(a[1]); } catch (NumberFormatException e) { pl.msg(p, "&cGeçersiz fiyat."); return; }
            if (price <= 0 || price > 1_000_000_000L) { pl.msg(p, "&cFiyat 1 ile 1.000.000.000 arasında olmalı."); return; }
            ItemStack hand = p.getInventory().getItemInMainHand();
            if (hand.getType().isAir()) { pl.msg(p, "&cElinde eşya yok."); return; }
            int limit = pl.ranks().of(p).ah();
            if (!RankManager.allows(limit, countOf(p.getUniqueId()))) {
                pl.msg(p, "&cSatış limitin doldu! &7(" + RankManager.show(limit) + " ilan) Rank'ını yükselterek artırabilirsin.");
                return;
            }
            int id = y().getInt("ah.next-id", 1);
            y().set("ah.next-id", id + 1);
            String base = "ah.listings." + id;
            y().set(base + ".seller", p.getUniqueId().toString());
            y().set(base + ".name", p.getName());
            y().set(base + ".price", price);
            y().set(base + ".item", hand.clone());
            p.getInventory().setItemInMainHand(null);
            pl.msg(p, "&aEşyan &6" + price + " &aparaya pazara konuldu. &7(" + countOf(p.getUniqueId()) + "/" + RankManager.show(limit) + ")");
            return;
        }
        open(p, 0);
    }

    public void open(Player p, int page) {
        List<Integer> ids = allIds();
        int pages = Math.max(1, (ids.size() + 44) / 45);
        page = Math.max(0, Math.min(page, pages - 1));
        Holder h = new Holder();
        h.page = page;
        Inventory inv = Bukkit.createInventory(h, 54, AesirSMP.comp("&6&lPazar &8» &7Sayfa " + (page + 1) + "/" + pages));
        h.inv = inv;
        for (int i = 0; i < 45; i++) {
            int idx = page * 45 + i;
            if (idx >= ids.size()) break;
            int id = ids.get(idx);
            String base = "ah.listings." + id;
            ItemStack it = y().getItemStack(base + ".item");
            if (it == null) continue;
            it = it.clone();
            List<Component> lore = it.lore() != null ? new ArrayList<>(it.lore()) : new ArrayList<>();
            lore.add(Component.empty());
            lore.add(line("&7Satıcı: &f" + y().getString(base + ".name", "?")));
            lore.add(line("&7Fiyat: &6" + y().getLong(base + ".price")));
            lore.add(line(y().getString(base + ".seller", "").equals(p.getUniqueId().toString()) ? "&eTıkla: ilanı geri al" : "&aTıkla: satın al"));
            it.lore(lore);
            inv.setItem(i, it);
            h.ids.add(id);
        }
        if (page > 0) inv.setItem(45, nav(Material.ARROW, "&e◀ Önceki sayfa"));
        if (page < pages - 1) inv.setItem(53, nav(Material.ARROW, "&eSonraki sayfa ▶"));
        inv.setItem(49, nav(Material.PAPER, "&6Satış limitin: &f" + countOf(p.getUniqueId()) + "/" + RankManager.show(pl.ranks().of(p).ah())));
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
        Bukkit.getScheduler().runTask(pl, () -> { buy(p, id); open(p, h.page); });
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) { if (e.getInventory().getHolder(false) instanceof Holder) e.setCancelled(true); }

    private void buy(Player p, int id) {
        String base = "ah.listings." + id;
        if (!y().contains(base)) { pl.msg(p, "&cBu ilan artık yok."); return; }
        UUID u = p.getUniqueId();
        UUID seller = UUID.fromString(y().getString(base + ".seller"));
        long price = y().getLong(base + ".price");
        ItemStack item = y().getItemStack(base + ".item");
        if (item == null) { y().set(base, null); return; }
        if (p.getInventory().firstEmpty() == -1) { pl.msg(p, "&cEnvanterin dolu."); return; }
        if (seller.equals(u)) {
            p.getInventory().addItem(item);
            y().set(base, null);
            pl.msg(p, "&aİlanını geri aldın.");
            return;
        }
        if (pl.data().getMoney(u) < price) { pl.msg(p, "&cYeterli paran yok."); return; }
        pl.data().addMoney(u, -price);
        pl.data().addMoney(seller, price);
        p.getInventory().addItem(item);
        y().set(base, null);
        pl.msg(p, "&aSatın aldın! &7-" + price);
        Player sp = Bukkit.getPlayer(seller);
        if (sp != null) pl.msg(sp, "&e" + p.getName() + " &7ilanını satın aldı: &6+" + price);
    }
}
