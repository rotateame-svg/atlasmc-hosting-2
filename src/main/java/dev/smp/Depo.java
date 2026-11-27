package dev.smp;

import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.UUID;

/** /depo: rank'a göre açık slot sayısı değişen kişisel depo. Kilitli slotlar kırmızı camla gösterilir. */
public class Depo implements Listener {
    static class Holder implements InventoryHolder {
        Inventory inv; int allowed; UUID owner;
        @Override public Inventory getInventory() { return inv; }
    }

    private final AesirSMP pl;
    public Depo(AesirSMP pl) { this.pl = pl; }

    public void open(Player p) {
        int n = pl.ranks().depoSlots(p);
        Holder h = new Holder();
        h.allowed = n;
        h.owner = p.getUniqueId();
        Inventory inv = Bukkit.createInventory(h, 54, AesirSMP.comp("&6&lDepo &8» &e" + n + "&7/54 slot"));
        h.inv = inv;
        ItemStack lock = lockItem();
        for (int i = 0; i < 54; i++) inv.setItem(i, i < n ? pl.data().getDepoItem(h.owner, i) : lock);
        p.openInventory(inv);
    }

    private ItemStack lockItem() {
        ItemStack it = new ItemStack(Material.RED_STAINED_GLASS_PANE);
        ItemMeta im = it.getItemMeta();
        im.displayName(AesirSMP.comp("&cKilitli").decoration(TextDecoration.ITALIC, false));
        im.lore(List.of(AesirSMP.comp("&7Rank'ını yükselterek aç").decoration(TextDecoration.ITALIC, false)));
        it.setItemMeta(im);
        return it;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder(false) instanceof Holder h)) return;
        if (e.getAction() == InventoryAction.COLLECT_TO_CURSOR) { e.setCancelled(true); return; }
        int raw = e.getRawSlot();
        if (raw >= h.allowed && raw < 54) e.setCancelled(true);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (!(e.getInventory().getHolder(false) instanceof Holder h)) return;
        for (int raw : e.getRawSlots()) if (raw >= h.allowed && raw < 54) { e.setCancelled(true); return; }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder(false) instanceof Holder h)) return;
        // Sadece açık slotları kaydet; rank düşse bile kilitli slottaki eşyalar silinmez
        for (int i = 0; i < h.allowed; i++) pl.data().setDepoItem(h.owner, i, h.inv.getItem(i));
    }
}
