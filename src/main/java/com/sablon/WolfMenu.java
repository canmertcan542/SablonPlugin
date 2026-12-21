package com.sablon;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityTameEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public class WolfMenu implements TabExecutor, Listener {

    private static class WolfHolder implements InventoryHolder {
        final String type; // main, confirm, collar
        WolfHolder(String type) { this.type = type; }
        @Override
        public Inventory getInventory() { return null; }
    }

    private static final int MAX_WOLVES = 20;

    private final JavaPlugin plugin;
    private final Fun fun;
    private final Set<UUID> bypass = new HashSet<>();

    public WolfMenu(JavaPlugin plugin, Fun fun) {
        this.plugin = plugin;
        this.fun = fun;
    }

    public void register() {
        PluginCommand c = plugin.getCommand("kurt");
        if (c != null) {
            c.setExecutor(this);
            c.setTabCompleter(this);
        }
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, () -> aggroTick(), 40L, 20L);
    }

    private void msg(CommandSender s, String text, NamedTextColor color) {
        s.sendMessage(Component.text("[Kurt] ", NamedTextColor.GOLD).append(Component.text(text, color)));
    }

    // ------------------------------------------------------------ veri

    private String key(UUID id, String sub) {
        return "kurt." + id + "." + sub;
    }

    private boolean flag(UUID id, String sub) {
        return fun.data.getBoolean(key(id, sub), false);
    }

    private void setFlag(UUID id, String sub, boolean v) {
        fun.data.set(key(id, sub), v);
        fun.save();
    }

    private List<String> trustedList(UUID owner) {
        return new ArrayList<>(fun.data.getStringList(key(owner, "guven")));
    }

    private boolean trusted(UUID owner, UUID other) {
        return fun.data.getStringList(key(owner, "guven")).contains(other.toString());
    }

    private List<Wolf> owned(Player p) {
        return ownedBy(p.getUniqueId());
    }

    private List<Wolf> ownedBy(UUID owner) {
        List<Wolf> list = new ArrayList<>();
        for (World w : Bukkit.getWorlds()) {
            for (Wolf wolf : w.getEntitiesByClass(Wolf.class)) {
                if (!wolf.isTamed()) continue;
                if (!owner.equals(wolf.getOwnerUniqueId())) continue;
                if (fun.isEvcil(wolf.getUniqueId())) continue;
                list.add(wolf);
            }
        }
        return list;
    }

    private boolean safeSpot(Location l) {
        org.bukkit.block.Block feet = l.getBlock();
        org.bukkit.block.Block head = feet.getRelative(0, 1, 0);
        org.bukkit.block.Block below = feet.getRelative(0, -1, 0);
        return feet.isPassable() && !feet.isLiquid() && head.isPassable() && !head.isLiquid()
                && !below.isPassable() && !below.isLiquid();
    }

    // Kurtları merkez etrafındaki 5x5 alana, güvenli noktalara dağıtarak ışınlar
    private int spreadTp(List<Wolf> wolves, Location center) {
        if (wolves.isEmpty()) return 0;
        List<Location> spots = new ArrayList<>();
        int[] dys = {0, 1, -1, 2, -2};
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy : dys) {
                    Location l = new Location(center.getWorld(),
                            center.getBlockX() + dx + 0.5, center.getBlockY() + dy, center.getBlockZ() + dz + 0.5,
                            center.getYaw(), 0f);
                    if (safeSpot(l)) {
                        spots.add(l);
                        break;
                    }
                }
            }
        }
        java.util.Collections.shuffle(spots);
        if (spots.isEmpty()) spots.add(center);
        int ok = 0;
        int i = 0;
        for (Wolf w : wolves) {
            Location dest = spots.get(i % spots.size());
            i++;
            if (tp(w, dest)) ok++;
        }
        return ok;
    }

    private boolean tp(Wolf w, Location dest) {
        UUID id = w.getUniqueId();
        bypass.add(id);
        try {
            return w.teleport(dest);
        } finally {
            bypass.remove(id);
        }
    }

    // ------------------------------------------------------------ komut

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Bu komut sadece oyuncular içindir.");
            return true;
        }
        if (args.length == 0) {
            openMain(p);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("guven") || sub.equals("guvensil")) {
            if (args.length < 2) {
                msg(p, "Kullanım: /kurt " + sub + " <oyuncu>", NamedTextColor.RED);
                return true;
            }
            OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[1]);
            if (target == null) {
                msg(p, "Bu oyuncu bulunamadı (sunucuya hiç girmemiş olabilir).", NamedTextColor.RED);
                return true;
            }
            List<String> list = trustedList(p.getUniqueId());
            String id = target.getUniqueId().toString();
            if (sub.equals("guven")) {
                if (!list.contains(id)) list.add(id);
                msg(p, args[1] + " güvenilenler listene eklendi. Kurtların ona saldırmaz.", NamedTextColor.GREEN);
            } else {
                list.remove(id);
                msg(p, args[1] + " güvenilenler listenden çıkarıldı.", NamedTextColor.GRAY);
            }
            fun.data.set(key(p.getUniqueId(), "guven"), list);
            fun.save();
            return true;
        }
        msg(p, "Kullanım: /kurt  veya  /kurt guven <oyuncu>  veya  /kurt guvensil <oyuncu>", NamedTextColor.RED);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.add("guven");
            out.add("guvensil");
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("guven") || args[0].equalsIgnoreCase("guvensil"))) {
            for (Player pl : Bukkit.getOnlinePlayers()) out.add(pl.getName());
        }
        String last = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(x -> !x.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }

    // ------------------------------------------------------------ menüler

    private ItemStack item(Material m, String name, TextColor color, String... lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Component.text(name, color).decoration(TextDecoration.ITALIC, false));
        if (lore.length > 0) {
            List<Component> l = new ArrayList<>();
            for (String line : lore) {
                l.add(Component.text(line, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
            }
            meta.lore(l);
        }
        it.setItemMeta(meta);
        return it;
    }

    private String state(boolean on) {
        return on ? "AÇIK" : "KAPALI";
    }

    private void openMain(Player p) {
        Inventory inv = Bukkit.createInventory(new WolfHolder("main"), 54,
                Component.text("Kurt yönetimi", NamedTextColor.DARK_PURPLE));
        fillMain(inv, p);
        p.openInventory(inv);
    }

    private void fillMain(Inventory inv, Player p) {
        inv.clear();
        UUID id = p.getUniqueId();
        List<Wolf> wolves = owned(p);
        long sitting = wolves.stream().filter(Wolf::isSitting).count();

        String homeLine = "Ev noktası: ayarlı değil";
        if (fun.data.contains(key(id, "home.world"))) {
            homeLine = "Ev noktası: " + fun.data.getString(key(id, "home.world")) + " "
                    + (int) fun.data.getDouble(key(id, "home.x")) + ", "
                    + (int) fun.data.getDouble(key(id, "home.y")) + ", "
                    + (int) fun.data.getDouble(key(id, "home.z"));
        }
        List<String> names = new ArrayList<>();
        for (String u : trustedList(id)) {
            String n = Bukkit.getOfflinePlayer(UUID.fromString(u)).getName();
            names.add(n == null ? "?" : n);
        }
        inv.setItem(4, item(Material.BONE, "Kurtların: " + wolves.size() + " / " + MAX_WOLVES, NamedTextColor.YELLOW,
                "Oturan: " + sitting,
                homeLine,
                "Sadece yüklü bölgedeki kurtlar sayılır."));

        boolean aggro = flag(id, "saldir");
        inv.setItem(10, item(Material.IRON_SWORD, "Oyunculara saldırsın: " + state(aggro),
                aggro ? NamedTextColor.GREEN : NamedTextColor.RED,
                "Açıkken yakındaki oyunculara saldırırlar.",
                "Sen ve güvenilenler hariç.",
                "Güvenilen eklemek: /kurt guven <oyuncu>"));
        boolean noTp = flag(id, "tpkapali");
        inv.setItem(11, item(Material.ENDER_PEARL, "Kendiliğinden ışınlanma: " + state(!noTp),
                noTp ? NamedTextColor.RED : NamedTextColor.GREEN,
                "Kapalıyken uzaklaşan kurtlar sana",
                "ışınlanmaz, yürüyerek gelir."));
        inv.setItem(12, item(Material.OAK_STAIRS, "Hepsi otursun", NamedTextColor.YELLOW));
        inv.setItem(13, item(Material.LEAD, "Hepsi kalksın", NamedTextColor.YELLOW));
        inv.setItem(14, item(Material.ENDER_EYE, "Hepsini bana ışınla", NamedTextColor.AQUA));
        inv.setItem(15, item(Material.COMPASS, "Hepsini eve ışınla", NamedTextColor.AQUA,
                "Önce ev noktasını ayarlamalısın."));
        inv.setItem(16, item(Material.LODESTONE, "Ev noktasını buraya koy", NamedTextColor.AQUA,
                "Şu an durduğun yer ev olur."));

        inv.setItem(28, item(Material.SPECTRAL_ARROW, "Kurtları parlat (10 sn)", NamedTextColor.YELLOW,
                "Nerede olduklarını görmek için."));
        inv.setItem(30, item(Material.RED_DYE, "Tasma rengi", NamedTextColor.YELLOW,
                "Hepsinin tasmasını aynı renk yapar."));
        inv.setItem(31, item(Material.WRITABLE_BOOK, "Güvenilenler (" + names.size() + ")", NamedTextColor.YELLOW,
                names.isEmpty() ? new String[]{"Kimse yok."} : new String[]{String.join(", ", names)}));

        inv.setItem(49, item(Material.TNT, "Tüm kurtları kaldır", NamedTextColor.RED,
                "Önce onay ister. Geri alınamaz!"));
        inv.setItem(53, item(Material.BARRIER, "Kapat", NamedTextColor.GRAY));
    }

    private void openConfirm(Player p) {
        Inventory inv = Bukkit.createInventory(new WolfHolder("confirm"), 27,
                Component.text("Emin misin?", NamedTextColor.DARK_RED));
        int n = owned(p).size();
        inv.setItem(11, item(Material.LIME_CONCRETE, "Evet, hepsini kaldır", NamedTextColor.GREEN,
                n + " kurt kalıcı olarak silinecek."));
        inv.setItem(13, item(Material.TNT, n + " kurt silinecek", NamedTextColor.RED, "Geri alınamaz!"));
        inv.setItem(15, item(Material.RED_CONCRETE, "Vazgeç", NamedTextColor.RED));
        p.openInventory(inv);
    }

    private void openCollar(Player p) {
        Inventory inv = Bukkit.createInventory(new WolfHolder("collar"), 27,
                Component.text("Tasma rengi", NamedTextColor.DARK_PURPLE));
        DyeColor[] dyes = DyeColor.values();
        for (int i = 0; i < dyes.length; i++) {
            inv.setItem(i, item(Material.valueOf(dyes[i].name() + "_DYE"),
                    dyes[i].name().toLowerCase(Locale.ROOT).replace('_', ' '),
                    TextColor.color(dyes[i].getColor().asRGB()), "Tıkla: hepsine uygula"));
        }
        inv.setItem(26, item(Material.ARROW, "Geri", NamedTextColor.RED));
        p.openInventory(inv);
    }

    // ------------------------------------------------------------ tıklamalar

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof WolfHolder) e.setCancelled(true);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof WolfHolder holder)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Inventory top = e.getView().getTopInventory();
        if (e.getClickedInventory() == null || e.getClickedInventory() != top) return;
        int slot = e.getSlot();

        switch (holder.type) {
            case "main" -> mainClick(p, top, slot);
            case "confirm" -> {
                if (slot == 11) {
                    List<Wolf> wolves = owned(p);
                    for (Wolf w : wolves) {
                        w.getWorld().spawnParticle(Particle.CLOUD, w.getLocation().add(0, 0.5, 0), 10, 0.3, 0.3, 0.3, 0.02);
                        w.remove();
                    }
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        p.closeInventory();
                        msg(p, wolves.size() + " kurt kaldırıldı.", NamedTextColor.GRAY);
                    });
                } else if (slot == 15) {
                    Bukkit.getScheduler().runTask(plugin, () -> openMain(p));
                }
            }
            case "collar" -> {
                DyeColor[] dyes = DyeColor.values();
                if (slot == 26) {
                    Bukkit.getScheduler().runTask(plugin, () -> openMain(p));
                } else if (slot >= 0 && slot < dyes.length) {
                    List<Wolf> wolves = owned(p);
                    for (Wolf w : wolves) w.setCollarColor(dyes[slot]);
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        openMain(p);
                        msg(p, wolves.size() + " kurdun tasması boyandı.", NamedTextColor.GREEN);
                    });
                }
            }
            default -> { }
        }
    }

    private void mainClick(Player p, Inventory top, int slot) {
        UUID id = p.getUniqueId();
        switch (slot) {
            case 10 -> {
                boolean now = !flag(id, "saldir");
                setFlag(id, "saldir", now);
                if (!now) {
                    for (Wolf w : owned(p)) {
                        if (w.getTarget() instanceof Player) w.setTarget(null);
                    }
                }
                msg(p, "Kurtların oyunculara saldırısı: " + state(now), now ? NamedTextColor.GREEN : NamedTextColor.GRAY);
            }
            case 11 -> {
                boolean now = !flag(id, "tpkapali");
                setFlag(id, "tpkapali", now);
                msg(p, "Kurtların kendiliğinden ışınlanması: " + state(!now), NamedTextColor.GRAY);
            }
            case 12 -> {
                List<Wolf> wolves = owned(p);
                for (Wolf w : wolves) w.setSitting(true);
                msg(p, wolves.size() + " kurt oturdu.", NamedTextColor.GREEN);
            }
            case 13 -> {
                List<Wolf> wolves = owned(p);
                for (Wolf w : wolves) w.setSitting(false);
                msg(p, wolves.size() + " kurt kalktı.", NamedTextColor.GREEN);
            }
            case 14 -> {
                List<Wolf> wolves = owned(p);
                int ok = spreadTp(wolves, p.getLocation());
                msg(p, ok + " kurt yanına ışınlandı.", NamedTextColor.GREEN);
            }
            case 15 -> {
                Location home = homeOf(p);
                if (home == null) {
                    msg(p, "Önce ev noktasını ayarlamalısın!", NamedTextColor.RED);
                    return;
                }
                List<Wolf> wolves = owned(p);
                int ok = spreadTp(wolves, home);
                msg(p, ok + " kurt eve ışınlandı.", NamedTextColor.GREEN);
            }
            case 16 -> {
                Location l = p.getLocation();
                fun.data.set(key(id, "home.world"), l.getWorld().getName());
                fun.data.set(key(id, "home.x"), l.getX());
                fun.data.set(key(id, "home.y"), l.getY());
                fun.data.set(key(id, "home.z"), l.getZ());
                fun.data.set(key(id, "home.yaw"), (double) l.getYaw());
                fun.save();
                msg(p, "Ev noktası ayarlandı!", NamedTextColor.GREEN);
            }
            case 28 -> {
                List<Wolf> wolves = owned(p);
                for (Wolf w : wolves) w.setGlowing(true);
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    for (Wolf w : wolves) if (w.isValid()) w.setGlowing(false);
                }, 200L);
                msg(p, wolves.size() + " kurt 10 saniye parlayacak.", NamedTextColor.YELLOW);
            }
            case 30 -> {
                Bukkit.getScheduler().runTask(plugin, () -> openCollar(p));
                return;
            }
            case 49 -> {
                if (owned(p).isEmpty()) {
                    msg(p, "Zaten kurdun yok.", NamedTextColor.GRAY);
                    return;
                }
                Bukkit.getScheduler().runTask(plugin, () -> openConfirm(p));
                return;
            }
            case 53 -> {
                Bukkit.getScheduler().runTask(plugin, () -> p.closeInventory());
                return;
            }
            default -> {
                return;
            }
        }
        fillMain(top, p);
    }

    private Location homeOf(Player p) {
        UUID id = p.getUniqueId();
        String wn = fun.data.getString(key(id, "home.world"));
        if (wn == null) return null;
        World w = Bukkit.getWorld(wn);
        if (w == null) return null;
        return new Location(w, fun.data.getDouble(key(id, "home.x")), fun.data.getDouble(key(id, "home.y")),
                fun.data.getDouble(key(id, "home.z")), (float) fun.data.getDouble(key(id, "home.yaw")), 0f);
    }

    // ------------------------------------------------------------ saldırı ve ışınlanma kuralları

    private void aggroTick() {
        for (World w : Bukkit.getWorlds()) {
            List<Player> players = w.getPlayers();
            if (players.isEmpty()) continue;
            for (Wolf wolf : w.getEntitiesByClass(Wolf.class)) {
                if (!wolf.isTamed() || wolf.isSitting()) continue;
                UUID owner = wolf.getOwnerUniqueId();
                if (owner == null) continue;
                if (!flag(owner, "saldir")) {
                    if (wolf.getTarget() instanceof Player) wolf.setTarget(null);
                    continue;
                }
                if (fun.isEvcil(wolf.getUniqueId())) continue;
                Player best = null;
                double bestD = 100; // 10 blok
                for (Player pl : players) {
                    if (pl.getUniqueId().equals(owner) || trusted(owner, pl.getUniqueId())) continue;
                    GameMode gm = pl.getGameMode();
                    if (gm != GameMode.SURVIVAL && gm != GameMode.ADVENTURE) continue;
                    double d = pl.getLocation().distanceSquared(wolf.getLocation());
                    if (d < bestD) {
                        bestD = d;
                        best = pl;
                    }
                }
                if (best != null && wolf.getTarget() != best) wolf.setTarget(best);
            }
        }
    }

    // ------------------------------------------------------------ saldırı kapalıyken hiç saldırmasın

    @EventHandler(ignoreCancelled = true)
    public void onWolfTarget(EntityTargetLivingEntityEvent e) {
        if (!(e.getEntity() instanceof Wolf w) || !w.isTamed()) return;
        if (!(e.getTarget() instanceof Player)) return;
        UUID owner = w.getOwnerUniqueId();
        if (owner == null || flag(owner, "saldir")) return;
        e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onWolfBite(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Wolf w) || !w.isTamed()) return;
        if (!(e.getEntity() instanceof Player)) return;
        UUID owner = w.getOwnerUniqueId();
        if (owner == null || flag(owner, "saldir")) return;
        e.setCancelled(true);
    }

    // ------------------------------------------------------------ en fazla 20 köpek

    @EventHandler(ignoreCancelled = true)
    public void onTame(EntityTameEvent e) {
        if (!(e.getEntity() instanceof Wolf)) return;
        if (!(e.getOwner() instanceof Player p)) return;
        if (ownedBy(p.getUniqueId()).size() >= MAX_WOLVES) {
            e.setCancelled(true);
            msg(p, "En fazla " + MAX_WOLVES + " köpek evcilleştirebilirsin.", NamedTextColor.RED);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreed(EntityBreedEvent e) {
        if (!(e.getEntity() instanceof Wolf)) return;
        UUID owner = null;
        if (e.getMother() instanceof Wolf m && m.isTamed()) owner = m.getOwnerUniqueId();
        if (owner == null && e.getFather() instanceof Wolf f && f.isTamed()) owner = f.getOwnerUniqueId();
        if (owner == null) return;
        if (ownedBy(owner).size() >= MAX_WOLVES) {
            e.setCancelled(true);
            if (e.getBreeder() instanceof Player p) {
                msg(p, "En fazla " + MAX_WOLVES + " köpeğin olabilir, yavru doğmadı.", NamedTextColor.RED);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onWolfTeleport(EntityTeleportEvent e) {
        if (!(e.getEntity() instanceof Wolf w) || !w.isTamed()) return;
        UUID owner = w.getOwnerUniqueId();
        if (owner == null || !flag(owner, "tpkapali")) return;
        if (bypass.contains(w.getUniqueId()) || fun.isEvcil(w.getUniqueId())) return;
        e.setCancelled(true);
    }
}
