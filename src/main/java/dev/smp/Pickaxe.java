package dev.smp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.TileState;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** "Nethirite" Kristal Kazma: baktığın yüzeye dik 9x9'luk alanı kırar. Eğilirken (shift) tek blok kırar. */
public class Pickaxe implements Listener {
    private final AesirSMP pl;
    private final NamespacedKey key;
    private final Set<UUID> active = new HashSet<>();

    public Pickaxe(AesirSMP pl) { this.pl = pl; this.key = new NamespacedKey(pl, "kristal_kazma"); }

    public ItemStack create() {
        ItemStack it = new ItemStack(Material.NETHERITE_PICKAXE);
        ItemMeta im = it.getItemMeta();
        im.displayName(AesirSMP.comp(pl.getConfig().getString("pickaxe.name", "&d&lNethirite")).decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        for (String s : pl.getConfig().getStringList("pickaxe.lore")) lore.add(AesirSMP.comp(s).decoration(TextDecoration.ITALIC, false));
        im.lore(lore);
        im.setUnbreakable(true);
        im.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
        im.addEnchant(Enchantment.EFFICIENCY, 5, true);
        im.addEnchant(Enchantment.FORTUNE, 3, true);
        im.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(im);
        return it;
    }

    public boolean is(ItemStack it) {
        return it != null && it.getType() != Material.AIR && it.hasItemMeta()
                && it.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        UUID u = p.getUniqueId();
        if (active.contains(u) || p.isSneaking()) return;
        ItemStack tool = p.getInventory().getItemInMainHand();
        if (!is(tool)) return;

        BlockFace face = p.getTargetBlockFace(8);
        if (face == null) face = BlockFace.UP;
        int half = (pl.getConfig().getInt("pickaxe.size", 9) - 1) / 2;
        Block center = e.getBlock();

        for (int a = -half; a <= half; a++) {
            for (int c = -half; c <= half; c++) {
                if (a == 0 && c == 0) continue;
                Block b = switch (face) {
                    case UP, DOWN -> center.getRelative(a, 0, c);
                    case NORTH, SOUTH -> center.getRelative(a, c, 0);
                    default -> center.getRelative(0, c, a);
                };
                if (!canBreak(b)) continue;
                BlockBreakEvent ev = new BlockBreakEvent(b, p);
                active.add(u);
                try { Bukkit.getPluginManager().callEvent(ev); } finally { active.remove(u); }
                if (ev.isCancelled()) continue;
                if (ev.isDropItems()) b.breakNaturally(tool); else b.setType(Material.AIR);
            }
        }
    }

    private boolean canBreak(Block b) {
        Material m = b.getType();
        if (m.isAir() || b.isLiquid() || m.getHardness() < 0 || m == Material.SPAWNER) return false;
        return !(b.getState() instanceof TileState); // sandık, fırın vb. kırılmaz
    }
}
