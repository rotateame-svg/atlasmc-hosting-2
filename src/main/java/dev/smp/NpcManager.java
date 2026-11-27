package dev.smp;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.persistence.PersistentDataType;

/** Citizens gerektirmeyen basit NPC'ler (AI'sız, ölümsüz, PDC ile işaretli). Tipler: "lobby", "rtp". */
public class NpcManager {
    private final AesirSMP pl;
    private final NamespacedKey key;

    public NpcManager(AesirSMP pl) { this.pl = pl; this.key = new NamespacedKey(pl, "npc"); }

    public String typeOf(Entity e) { return e.getPersistentDataContainer().get(key, PersistentDataType.STRING); }

    public boolean exists(World w, String type) {
        for (Entity e : w.getEntities()) if (type.equals(typeOf(e))) return true;
        return false;
    }

    public Entity spawn(Location loc, String type) {
        EntityType et;
        try { et = EntityType.valueOf(pl.getConfig().getString("npc.entity-type", "VILLAGER").toUpperCase()); }
        catch (IllegalArgumentException ex) { et = EntityType.VILLAGER; }
        Entity e;
        try { e = loc.getWorld().spawnEntity(loc, et); }
        catch (Exception ex) { e = loc.getWorld().spawnEntity(loc, EntityType.VILLAGER); }

        e.getPersistentDataContainer().set(key, PersistentDataType.STRING, type);
        e.setInvulnerable(true);
        e.setSilent(true);
        e.setPersistent(true);
        e.customName(AesirSMP.comp(pl.getConfig().getString(type.equals("rtp") ? "npc.rtp-name" : "npc.lobby-name", "NPC")));
        e.setCustomNameVisible(true);
        if (e instanceof LivingEntity le) {
            le.setAI(false);
            le.setRemoveWhenFarAway(false);
            le.setCollidable(false);
        }
        return e;
    }

    /** Yakındaki en yakın NPC'yi siler, silinen sayısını döner. */
    public int removeNearest(Location loc, double radius) {
        Entity best = null; double bd = Double.MAX_VALUE;
        for (Entity e : loc.getWorld().getNearbyEntities(loc, radius, radius, radius)) {
            if (typeOf(e) == null) continue;
            double d = e.getLocation().distanceSquared(loc);
            if (d < bd) { bd = d; best = e; }
        }
        if (best == null) return 0;
        best.remove();
        return 1;
    }
}
