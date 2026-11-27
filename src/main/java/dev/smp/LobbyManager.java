package dev.smp;

import org.bukkit.*;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.generator.ChunkGenerator;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Lobi dünyası: jar içindeki lobby.zip'ten oluşturulur, boş (void) generator ile yüklenir. */
public class LobbyManager {
    /** Boş dünya: zip'te olmayan yerler void kalır. */
    static class VoidGen extends ChunkGenerator {}

    private final AesirSMP pl;
    public LobbyManager(AesirSMP pl) { this.pl = pl; }

    public String name() { return pl.getConfig().getString("lobby.world-name", "lobby"); }
    public World world() { return Bukkit.getWorld(name()); }
    public boolean isLobby(World w) { return w != null && w.getName().equals(name()); }
    public boolean isBypass(Player p) { return p.hasPermission("aesirsmp.admin"); }

    public Location spawn() {
        World w = world();
        if (w == null) return null;
        Location saved = pl.data().getLobbySpawn();
        if (saved != null && saved.getWorld() != null && isLobby(saved.getWorld())) return saved;
        FileConfiguration c = pl.getConfig();
        return new Location(w, c.getDouble("lobby.spawn.x", 0.5), c.getDouble("lobby.spawn.y", -7), c.getDouble("lobby.spawn.z", 0.5),
                (float) c.getDouble("lobby.spawn.yaw", 0), (float) c.getDouble("lobby.spawn.pitch", 0));
    }

    private World create() {
        return new WorldCreator(name()).environment(World.Environment.NORMAL).generator(new VoidGen()).generateStructures(false).createWorld();
    }

    /** Sunucu açılışında: daha önce kurulduysa dünyayı yükle. */
    public void loadIfInstalled() {
        if (!pl.data().getFlag("lobby.installed")) return;
        World w = create();
        if (w == null) { pl.getLogger().warning("Lobi dünyası yüklenemedi!"); return; }
        setup(w);
        pl.getLogger().info("Lobi dünyası yüklendi: " + w.getName());
    }

    public void setup(World w) {
        FileConfiguration c = pl.getConfig();
        WorldBorder b = w.getWorldBorder();
        b.setCenter(c.getDouble("lobby.border.center-x", 8.5), c.getDouble("lobby.border.center-z", 8.5));
        b.setSize(c.getDouble("lobby.border.size", 200));
        b.setDamageAmount(0);
        b.setDamageBuffer(0);
        b.setWarningDistance(0);
        w.setPVP(false);
        w.setDifficulty(Difficulty.PEACEFUL);
        w.setStorm(false);
        w.setThundering(false);
        w.setTime(6000);
        w.setSpawnFlags(false, false);
        Location s = spawn();
        if (s != null) w.setSpawnLocation(s.getBlockX(), s.getBlockY(), s.getBlockZ());
    }

    /** /dunyaekle */
    public void install(CommandSender s) {
        if (world() != null) { s.sendMessage(AesirSMP.color("&eLobi dünyası zaten yüklü: &f" + name() + " &7(/spawn ile git)")); return; }
        try (InputStream in = pl.getResource("lobby.zip")) {
            if (in == null) { s.sendMessage(AesirSMP.color("&cJar içinde lobby.zip bulunamadı!")); return; }
            s.sendMessage(AesirSMP.color("&7Lobi dünyası oluşturuluyor, bekle..."));

            // 1) Boş dünyayı oluştur ki Paper klasör düzenini kendisi belirlesin
            World tmp = create();
            if (tmp == null) { s.sendMessage(AesirSMP.color("&cDünya oluşturulamadı.")); return; }
            File root = tmp.getWorldFolder();
            if (!Bukkit.unloadWorld(tmp, true)) { s.sendMessage(AesirSMP.color("&cDünya boşaltılamadı.")); return; }

            // 2) region/entities/poi klasörlerini zip'tekilerle değiştir
            File regionDir = findRegion(root);
            File base = regionDir != null ? regionDir.getParentFile() : root;
            for (String d : new String[]{"region", "entities", "poi"}) deleteDir(new File(base, d));
            unzip(in, base);

            // 3) Dünyayı yeniden yükle
            World w = create();
            if (w == null) { s.sendMessage(AesirSMP.color("&cDünya yüklenemedi.")); return; }
            setup(w);
            pl.data().setFlag("lobby.installed", true);
            pl.data().save();

            Location npc = spawn().clone().add(0, 0, 3);
            npc.setYaw(180);
            if (!pl.npcs().exists(w, "lobby")) pl.npcs().spawn(npc, "lobby");

            s.sendMessage(AesirSMP.color("&aLobi dünyası hazır! &7/spawn ile git. Survival NPC'si spawn'ın 3 blok önüne kondu; "
                    + "yerini değiştirmek için &e/npcsil &7ve &e/lobbynpc &7kullan. Spawn için &e/setlobbyspawn"));
        } catch (Exception e) {
            s.sendMessage(AesirSMP.color("&cHata: " + e.getMessage()));
            e.printStackTrace();
        }
    }

    private File findRegion(File root) {
        File direct = new File(root, "region");
        if (direct.isDirectory()) return direct;
        return search(root, 0);
    }

    private File search(File dir, int depth) {
        if (depth > 5) return null;
        File[] fs = dir.listFiles(File::isDirectory);
        if (fs == null) return null;
        for (File f : fs) {
            if (f.getName().equals("region")) return f;
            File r = search(f, depth + 1);
            if (r != null) return r;
        }
        return null;
    }

    private void deleteDir(File f) {
        if (!f.exists()) return;
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteDir(k);
        f.delete();
    }

    private void unzip(InputStream in, File base) throws IOException {
        String basePath = base.getCanonicalPath() + File.separator;
        try (ZipInputStream zis = new ZipInputStream(in)) {
            ZipEntry e;
            while ((e = zis.getNextEntry()) != null) {
                File out = new File(base, e.getName());
                if (!out.getCanonicalPath().startsWith(basePath)) continue; // zip-slip koruması
                if (e.isDirectory()) { out.mkdirs(); continue; }
                out.getParentFile().mkdirs();
                Files.copy(zis, out.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }
}
