package dev.smp;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.player.*;
import org.bukkit.event.weather.WeatherChangeEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Lobi koruması + NPC tıklamaları. Sadece aesirsmp.admin (op) yetkisi olanlar lobide bir şey yapabilir. */
public class LobbyListener implements Listener {
    private final AesirSMP pl;
    private final Map<UUID, Long> npcCd = new HashMap<>();

    public LobbyListener(AesirSMP pl) { this.pl = pl; }

    private boolean lobby(World w) { return pl.lobby().isLobby(w); }
    private boolean bypass(Player p) { return pl.lobby().isBypass(p); }

    // ---------- NPC ----------
    @EventHandler(priority = EventPriority.HIGH)
    public void onNpcClick(PlayerInteractEntityEvent e) {
        Player p = e.getPlayer();
        String type = pl.npcs().typeOf(e.getRightClicked());
        if (type != null) {
            e.setCancelled(true);
            if (e.getHand() != EquipmentSlot.HAND) return;
            long now = System.currentTimeMillis();
            Long last = npcCd.get(p.getUniqueId());
            if (last != null && now - last < 1000) return;
            npcCd.put(p.getUniqueId(), now);
            if (type.equals("rtp")) {
                pl.rtp().openMenu(p);
            } else {
                World w = pl.rtp().worldFor(World.Environment.NORMAL);
                if (w == null) { pl.msg(p, "&cSurvival dünyası bulunamadı."); return; }
                pl.rtp().teleportRandom(p, w, pl.getConfig().getInt("rtp.lobby-npc-radius", 3000), false);
            }
            return;
        }
        if (lobby(p.getWorld()) && !bypass(p)) e.setCancelled(true);
    }

    @EventHandler
    public void onAnyDamage(EntityDamageEvent e) {
        if (pl.npcs().typeOf(e.getEntity()) != null || lobby(e.getEntity().getWorld())) e.setCancelled(true); // NPC koruması + PvP kapalı
    }

    // ---------- Bloklar ----------
    @EventHandler public void onBreak(BlockBreakEvent e) { if (lobby(e.getBlock().getWorld()) && !bypass(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void onPlace(BlockPlaceEvent e) { if (lobby(e.getBlock().getWorld()) && !bypass(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void onInteract(PlayerInteractEvent e) { if (lobby(e.getPlayer().getWorld()) && !bypass(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void onBucketE(PlayerBucketEmptyEvent e) { if (lobby(e.getPlayer().getWorld()) && !bypass(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void onBucketF(PlayerBucketFillEvent e) { if (lobby(e.getPlayer().getWorld()) && !bypass(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void onStand(PlayerArmorStandManipulateEvent e) { if (lobby(e.getPlayer().getWorld()) && !bypass(e.getPlayer())) e.setCancelled(true); }

    @EventHandler
    public void onHanging(HangingBreakEvent e) {
        if (!lobby(e.getEntity().getWorld())) return;
        if (e instanceof HangingBreakByEntityEvent b && b.getRemover() instanceof Player p && bypass(p)) return;
        e.setCancelled(true);
    }

    // ---------- Eşya kullanımı (pearl, wind charge, tnt, ok, yemek...) ----------
    @EventHandler
    public void onLaunch(ProjectileLaunchEvent e) {
        if (!lobby(e.getEntity().getWorld())) return;
        if (e.getEntity().getShooter() instanceof Player p && bypass(p)) return;
        e.setCancelled(true);
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent e) {
        if (!lobby(e.getFrom().getWorld()) || bypass(e.getPlayer())) return;
        PlayerTeleportEvent.TeleportCause c = e.getCause();
        if (c == PlayerTeleportEvent.TeleportCause.ENDER_PEARL || c == PlayerTeleportEvent.TeleportCause.CHORUS_FRUIT) e.setCancelled(true);
    }

    @EventHandler public void onConsume(PlayerItemConsumeEvent e) { if (lobby(e.getPlayer().getWorld()) && !bypass(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void onDrop(PlayerDropItemEvent e) { if (lobby(e.getPlayer().getWorld()) && !bypass(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void onPickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player p && lobby(p.getWorld()) && !bypass(p)) e.setCancelled(true);
    }
    @EventHandler public void onFood(FoodLevelChangeEvent e) { if (lobby(e.getEntity().getWorld())) e.setCancelled(true); }

    // ---------- Patlama / doğa ----------
    @EventHandler public void onExplode(EntityExplodeEvent e) { if (lobby(e.getEntity().getWorld())) e.setCancelled(true); }
    @EventHandler public void onBlockExplode(BlockExplodeEvent e) { if (lobby(e.getBlock().getWorld())) e.setCancelled(true); }
    @EventHandler public void onPrime(ExplosionPrimeEvent e) { if (lobby(e.getEntity().getWorld())) e.setCancelled(true); }
    @EventHandler public void onBurn(BlockBurnEvent e) { if (lobby(e.getBlock().getWorld())) e.setCancelled(true); }
    @EventHandler public void onIgnite(BlockIgniteEvent e) { if (lobby(e.getBlock().getWorld())) e.setCancelled(true); }
    @EventHandler public void onSpread(BlockSpreadEvent e) { if (lobby(e.getBlock().getWorld())) e.setCancelled(true); }
    @EventHandler public void onFade(BlockFadeEvent e) { if (lobby(e.getBlock().getWorld())) e.setCancelled(true); }
    @EventHandler public void onForm(BlockFormEvent e) { if (lobby(e.getBlock().getWorld())) e.setCancelled(true); }
    @EventHandler public void onGrow(BlockGrowEvent e) { if (lobby(e.getBlock().getWorld())) e.setCancelled(true); }
    @EventHandler public void onDecay(LeavesDecayEvent e) { if (lobby(e.getBlock().getWorld())) e.setCancelled(true); }
    @EventHandler public void onFlow(BlockFromToEvent e) { if (lobby(e.getBlock().getWorld())) e.setCancelled(true); }
    @EventHandler public void onChangeBlock(EntityChangeBlockEvent e) { if (lobby(e.getBlock().getWorld())) e.setCancelled(true); }

    @EventHandler
    public void onSpawn(CreatureSpawnEvent e) {
        if (!lobby(e.getEntity().getWorld())) return;
        CreatureSpawnEvent.SpawnReason r = e.getSpawnReason();
        if (r == CreatureSpawnEvent.SpawnReason.CUSTOM || r == CreatureSpawnEvent.SpawnReason.COMMAND || r == CreatureSpawnEvent.SpawnReason.SPAWNER_EGG) return;
        e.setCancelled(true);
    }

    @EventHandler
    public void onWeather(WeatherChangeEvent e) { if (lobby(e.getWorld()) && e.toWeatherState()) e.setCancelled(true); }

    // ---------- Void'e düşeni geri al ----------
    @EventHandler
    public void onMove(PlayerMoveEvent e) {
        Location to = e.getTo();
        World w = to.getWorld();
        if (to.getY() >= w.getMinHeight() || !lobby(w)) return;
        Location s = pl.lobby().spawn();
        if (s != null) e.setTo(s);
    }

    // ---------- Oyun modu ----------
    @EventHandler
    public void onJoin(PlayerJoinEvent e) { if (lobby(e.getPlayer().getWorld())) enter(e.getPlayer()); }

    @EventHandler
    public void onChanged(PlayerChangedWorldEvent e) {
        Player p = e.getPlayer();
        if (lobby(p.getWorld())) enter(p);
        else if (lobby(e.getFrom()) && p.getGameMode() == GameMode.ADVENTURE) p.setGameMode(GameMode.SURVIVAL);
    }

    private void enter(Player p) {
        if (!bypass(p) && p.getGameMode() == GameMode.SURVIVAL) p.setGameMode(GameMode.ADVENTURE);
        p.setFoodLevel(20);
    }
}
