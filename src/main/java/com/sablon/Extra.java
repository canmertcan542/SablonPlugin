package com.sablon;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.Registry;
import org.bukkit.MusicInstrument;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.MusicInstrumentMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class Extra implements TabExecutor, Listener {

    private static final String[] COMMANDS = {"kafa", "boya", "harita", "afk", "espri", "olum", "goat"};



    private static final List<String> DEATH_PRESETS = List.of(
            "yerçekimine yenildi",
            "bu dünyaya veda etti",
            "uçmayı denedi ama kanatları yoktu",
            "bir creeper ile dans etti",
            "mutfağa gitti ve dönmedi",
            "güzelce pes etti",
            "son nefesini verdi, hepsi bu",
            "AFK sandı kendini ama değildi",
            "bir sonraki hayatta görüşürüz dedi",
            "kendi tuzağına düştü",
            "ağzını açtı, canı çıktı",
            "büyük bir sanatçıydı, sahneyi terk etti");

    private static final String[][] JOKES = {
            {"Bilgisayar neden hiç üşümez?", "Çünkü hep Windows açıktır."},
            {"Matematik kitabı neden üzgün?", "Çünkü bir sürü problemi var."},
            {"Elma neden doktora gitmiş?", "Çünkü kurdu varmış."},
            {"Telefon neden hastaneye gitmiş?", "Çünkü ekranı çatlamış."},
            {"Domates neden kırmızı?", "Çünkü salatalığı soyunurken görmüş."},
            {"Zürafa neden yalan söylemez?", "Çünkü boynu uzun, yalan hemen görünür."},
            {"Pil neden mutsuz?", "Çünkü hep bitiyor."},
            {"Kar tanesi neden kibar?", "Çünkü hep yavaşça iner."},
            {"Creeper neden arkadaş edinemez?", "Çünkü herkese çok yaklaşıyor, ortam patlıyor."},
            {"Zombi neden hep yalnız?", "Çünkü hep geç kalıyor, güneş doğuyor."},
            {"Enderman neden sinirli?", "Çünkü herkes gözünün içine bakıyor."},
            {"Kazma madene ne demiş?", "Seninle çok derinden bağım var."},
            {"Elmas neden havalı?", "Çünkü çok sert bir kişiliği var."},
            {"Kitap neden iyi arkadaştır?", "Çünkü hep yanında durur ama laf etmez."},
            {"Ağaç neden internet kullanmaz?", "Çünkü zaten kökü var, ağı yok."}
    };

    private static class MenuHolder implements InventoryHolder {
        final String type;
        MenuHolder(String type) { this.type = type; }
        @Override
        public Inventory getInventory() { return null; }
    }

    private final JavaPlugin plugin;
    private final Fun fun;
    private final NamespacedKey hatKey;
    private final Random rnd = new Random();
    private final Map<UUID, Long> lastJoke = new HashMap<>();
    private final Map<UUID, Long> lastHorn = new HashMap<>();

    public Extra(JavaPlugin plugin, Fun fun) {
        this.plugin = plugin;
        this.fun = fun;
        this.hatKey = new NamespacedKey(plugin, "sablon_hat");
    }

    public void register() {
        for (String n : COMMANDS) {
            PluginCommand c = plugin.getCommand(n);
            if (c != null) {
                c.setExecutor(this);
                c.setTabCompleter(this);
            }
        }
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, () -> sweepHats(), 100L, 40L);
    }

    private void msg(String tag, CommandSender s, String text, NamedTextColor color) {
        s.sendMessage(Component.text("[" + tag + "] ", NamedTextColor.GOLD).append(Component.text(text, color)));
    }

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

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Bu komut sadece oyuncular içindir.");
            return true;
        }
        switch (cmd.getName().toLowerCase(Locale.ROOT)) {
            case "kafa" -> kafa(p);
            case "boya" -> boya(p, args);
            case "harita" -> harita(p, args);
            case "afk" -> afk(p);
            case "espri" -> espri(p);
            case "olum" -> olum(p, args);
            case "goat" -> openGoatMenu(p);
            default -> { return false; }
        }
        return true;
    }

    // ---------------------------------------------------------------- /goat

    private static final List<String> GOAT_HORNS = List.of(
            "ponder", "sing", "seek", "feel", "admire", "call", "yearn", "dream");

    private void openGoatMenu(Player p) {
        Inventory inv = Bukkit.createInventory(new MenuHolder("goat"), 9,
                Component.text("Keçi borusu seç", NamedTextColor.DARK_PURPLE));
        for (int i = 0; i < GOAT_HORNS.size(); i++) {
            ItemStack horn = hornItem(GOAT_HORNS.get(i));
            if (horn != null) inv.setItem(i, horn);
        }
        p.openInventory(inv);
    }

    private ItemStack hornItem(String name) {
        MusicInstrument inst = Registry.INSTRUMENT.get(NamespacedKey.minecraft(name + "_goat_horn"));
        if (inst == null) return null;
        ItemStack it = new ItemStack(Material.GOAT_HORN);
        MusicInstrumentMeta meta = (MusicInstrumentMeta) it.getItemMeta();
        meta.setInstrument(inst);
        meta.displayName(Component.text(name + " goat horn", NamedTextColor.YELLOW)
                .decoration(TextDecoration.ITALIC, false));
        it.setItemMeta(meta);
        return it;
    }

    // ---------------------------------------------------------------- keçi borusu: evcil atı çağır

    @EventHandler
    public void onGoatHorn(PlayerInteractEvent e) {
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getHand() != EquipmentSlot.HAND && e.getHand() != EquipmentSlot.OFF_HAND) return;
        ItemStack it = e.getItem();
        if (it == null || it.getType() != Material.GOAT_HORN) return;
        if (e.useItemInHand() == Event.Result.DENY) return;
        Player p = e.getPlayer();
        if (a == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null
                && e.getClickedBlock().getType().isInteractable() && !p.isSneaking()) return;

        long now = System.currentTimeMillis();
        Long last = lastHorn.get(p.getUniqueId());
        if (last != null && now - last < 7000) return; // borunun kendi bekleme süresi
        lastHorn.put(p.getUniqueId(), now);

        int count = 0;
        String lastName = null;
        Location dest = p.getLocation();
        for (World w : Bukkit.getWorlds()) {
            for (AbstractHorse h : w.getEntitiesByClass(AbstractHorse.class)) {
                if (!h.isTamed() || h.customName() == null) continue;
                if (!p.getUniqueId().equals(h.getOwnerUniqueId())) continue;
                if (!h.getPassengers().isEmpty()) continue;
                h.getWorld().spawnParticle(Particle.CLOUD, h.getLocation().add(0, 1, 0), 10, 0.4, 0.5, 0.4, 0.02);
                if (h.teleport(dest)) {
                    count++;
                    lastName = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                            .plainText().serialize(h.customName());
                    h.getWorld().spawnParticle(Particle.CLOUD, dest.clone().add(0, 1, 0), 10, 0.4, 0.5, 0.4, 0.02);
                    h.getWorld().playSound(dest, Sound.ENTITY_HORSE_AMBIENT, 1f, 1f);
                }
            }
        }
        if (count == 0) {
            msg("At", p, "Evcil ve isim verdiğin atın bulunamadı (çok uzakta ya da yüklü olmayan bir bölgede olabilir).",
                    NamedTextColor.GRAY);
        } else if (count == 1) {
            msg("At", p, lastName + " yanına geldi!", NamedTextColor.GREEN);
        } else {
            msg("At", p, count + " atın yanına geldi!", NamedTextColor.GREEN);
        }
    }

    // ---------------------------------------------------------------- /kafa

    private boolean isHat(ItemStack it) {
        return it != null && it.hasItemMeta()
                && it.getItemMeta().getPersistentDataContainer().has(hatKey, PersistentDataType.BYTE);
    }

    private String pretty(String s) {
        return s.toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    // Elindeki 1 adet eşyayı kafana takar (gerçek eşya, kopyalanmaz)
    private void kafa(Player p) {
        PlayerInventory inv = p.getInventory();
        ItemStack hand = inv.getItemInMainHand();
        if (hand.getType().isAir()) {
            msg("Kafa", p, "Kafana takmak için elinde bir eşya tutmalısın!", NamedTextColor.RED);
            return;
        }
        ItemStack one = hand.clone();
        one.setAmount(1);
        ItemStack old = inv.getHelmet();

        if (hand.getAmount() <= 1) {
            inv.setItemInMainHand(null);
        } else {
            hand.setAmount(hand.getAmount() - 1);
            inv.setItemInMainHand(hand);
        }
        inv.setHelmet(one);
        if (old != null && !old.getType().isAir()) {
            inv.addItem(old).values().forEach(i -> p.getWorld().dropItemNaturally(p.getLocation(), i));
        }
        msg("Kafa", p, pretty(one.getType().name()) + " kafana takıldı!", NamedTextColor.GREEN);
    }

    // Eski sürümden kalan sahte şapkaları (ve kopyalarını) temizler
    private void sweepHats() {
        for (Player pl : Bukkit.getOnlinePlayers()) {
            PlayerInventory inv = pl.getInventory();
            for (int i = 0; i < inv.getSize(); i++) {
                if (isHat(inv.getItem(i))) inv.setItem(i, null);
            }
        }
    }

    // Şapka eşyası kafadan çıkarsa kaybolur (kopyalanamaz)
    @EventHandler
    public void onHatInventoryClick(InventoryClickEvent e) {
        ItemStack cur = e.getCurrentItem();
        ItemStack cursor = e.getCursor();
        ItemStack hot = null;
        int hb = e.getHotbarButton();
        if (e.getClick() == ClickType.NUMBER_KEY && hb >= 0) {
            hot = e.getWhoClicked().getInventory().getItem(hb);
        }
        boolean curHat = isHat(cur);
        boolean cursorHat = isHat(cursor);
        boolean hotHat = isHat(hot);
        if (!curHat && !cursorHat && !hotHat) return;
        e.setCancelled(true);
        if (curHat) e.setCurrentItem(null);
        if (cursorHat) e.getView().setCursor(null);
        if (hotHat) e.getWhoClicked().getInventory().setItem(hb, null);
        e.getWhoClicked().sendMessage(Component.text("[Kafa] Şapka çıkarıldı.", NamedTextColor.GRAY));
    }

    @EventHandler
    public void onHatDrop(PlayerDropItemEvent e) {
        if (isHat(e.getItemDrop().getItemStack())) e.getItemDrop().remove();
    }

    // ---------------------------------------------------------------- /boya

    private boolean holdingLeather(Player p) {
        return p.getInventory().getItemInMainHand().getItemMeta() instanceof LeatherArmorMeta;
    }

    private void boya(Player p, String[] args) {
        if (!holdingLeather(p)) {
            msg("Boya", p, "Elinde deri bir zırh parçası tutmalısın!", NamedTextColor.RED);
            return;
        }
        if (args.length == 0) {
            Inventory inv = Bukkit.createInventory(new MenuHolder("boya"), 27,
                    Component.text("Zırhı boya", NamedTextColor.DARK_PURPLE));
            DyeColor[] dyes = DyeColor.values();
            for (int i = 0; i < dyes.length; i++) {
                inv.setItem(i, item(Material.valueOf(dyes[i].name() + "_DYE"), pretty(dyes[i].name()),
                        TextColor.color(dyes[i].getColor().asRGB()), "Tıkla: boya"));
            }
            inv.setItem(18, item(Material.NETHER_STAR, "Rastgele renk", NamedTextColor.LIGHT_PURPLE));
            inv.setItem(22, item(Material.BARRIER, "Rengi sıfırla", NamedTextColor.RED));
            p.openInventory(inv);
            return;
        }
        String a = args[0].toLowerCase(Locale.ROOT);
        if (a.equals("sifirla")) {
            applyDye(p, null);
        } else if (a.equals("rastgele")) {
            applyDye(p, Color.fromRGB(rnd.nextInt(256), rnd.nextInt(256), rnd.nextInt(256)));
        } else {
            String hex = a.startsWith("#") ? a.substring(1) : a;
            if (hex.length() != 6) {
                msg("Boya", p, "Kullanım: /boya  veya  /boya #RRGGBB  veya  /boya rastgele", NamedTextColor.RED);
                return;
            }
            try {
                applyDye(p, Color.fromRGB(Integer.parseInt(hex, 16)));
            } catch (NumberFormatException ex) {
                msg("Boya", p, "Geçersiz renk kodu! Örnek: /boya #ff8800", NamedTextColor.RED);
            }
        }
    }

    private void applyDye(Player p, Color c) {
        ItemStack it = p.getInventory().getItemInMainHand();
        if (!(it.getItemMeta() instanceof LeatherArmorMeta m)) {
            msg("Boya", p, "Elinde deri bir zırh parçası tutmalısın!", NamedTextColor.RED);
            return;
        }
        m.setColor(c);
        it.setItemMeta(m);
        p.getInventory().setItemInMainHand(it);
        msg("Boya", p, c == null ? "Renk sıfırlandı." : "Zırhın boyandı!", NamedTextColor.GREEN);
    }

    // ---------------------------------------------------------------- /harita

    private void harita(Player p, String[] args) {
        ItemStack it = p.getInventory().getItemInMainHand();
        if (it.getType() != Material.FILLED_MAP && it.getType() != Material.MAP) {
            msg("Harita", p, "Elinde bir harita tutmalısın!", NamedTextColor.RED);
            return;
        }
        if (args.length == 0) {
            msg("Harita", p, "Kullanım: /harita <isim>  (& ile renk, kaldırmak için /harita sil)", NamedTextColor.RED);
            return;
        }
        ItemMeta meta = it.getItemMeta();
        if (args[0].equalsIgnoreCase("sil")) {
            meta.displayName(null);
            msg("Harita", p, "Haritanın ismi kaldırıldı.", NamedTextColor.GRAY);
        } else {
            Component name = LegacyComponentSerializer.legacyAmpersand().deserialize(String.join(" ", args))
                    .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
            meta.displayName(name);
            msg("Harita", p, "Haritana isim verildi!", NamedTextColor.GREEN);
        }
        it.setItemMeta(meta);
        p.getInventory().setItemInMainHand(it);
    }

    // ---------------------------------------------------------------- /afk

    private void afk(Player p) {
        UUID id = p.getUniqueId();
        if (fun.afk.remove(id)) {
            fun.applyTitle(p);
            announceAfk(p, false);
        } else {
            fun.afk.add(id);
            fun.applyTitle(p);
            announceAfk(p, true);
        }
    }

    private void announceAfk(Player p, boolean away) {
        Bukkit.broadcast(Component.text(p.getName() + (away ? " AFK oldu." : " geri döndü."), NamedTextColor.GRAY));
    }

    @EventHandler
    public void onMove(PlayerMoveEvent e) {
        if (!e.hasChangedBlock()) return;
        Player p = e.getPlayer();
        if (fun.afk.remove(p.getUniqueId())) {
            fun.applyTitle(p);
            announceAfk(p, false);
        }
    }

    @EventHandler
    public void onChat(AsyncChatEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (fun.afk.remove(p.getUniqueId())) {
                fun.applyTitle(p);
                announceAfk(p, false);
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        fun.afk.remove(e.getPlayer().getUniqueId());
        lastJoke.remove(e.getPlayer().getUniqueId());
    }

    // ---------------------------------------------------------------- /espri

    private void espri(Player p) {
        long now = System.currentTimeMillis();
        Long last = lastJoke.get(p.getUniqueId());
        if (last != null && now - last < 15000) {
            msg("Espri", p, "Biraz bekle, espriler tükeniyor!", NamedTextColor.RED);
            return;
        }
        lastJoke.put(p.getUniqueId(), now);
        String[] j = JOKES[rnd.nextInt(JOKES.length)];
        Bukkit.broadcast(Component.text("[Espri] ", NamedTextColor.GOLD)
                .append(Component.text(p.getName() + ": ", NamedTextColor.YELLOW))
                .append(Component.text(j[0], NamedTextColor.WHITE)));
        Bukkit.getScheduler().runTaskLater(plugin, () ->
                Bukkit.broadcast(Component.text("[Espri] ", NamedTextColor.GOLD)
                        .append(Component.text(j[1], NamedTextColor.GREEN))), 60L);
    }

    // ---------------------------------------------------------------- /olum

    private void olum(Player p, String[] args) {
        if (args.length == 0) {
            Inventory inv = Bukkit.createInventory(new MenuHolder("olum"), 27,
                    Component.text("Ölüm mesajını seç", NamedTextColor.DARK_PURPLE));
            for (int i = 0; i < DEATH_PRESETS.size(); i++) {
                inv.setItem(i, item(Material.PAPER, DEATH_PRESETS.get(i), NamedTextColor.YELLOW,
                        "Tıkla: ölüm mesajı yap"));
            }
            inv.setItem(25, item(Material.BOOK, "Kendi yazın için", NamedTextColor.AQUA,
                    "/olum <mesaj>", "{isim} yazarsan adın gelir"));
            inv.setItem(26, item(Material.BARRIER, "Normale döndür", NamedTextColor.RED));
            p.openInventory(inv);
            return;
        }
        if (args[0].equalsIgnoreCase("sil")) {
            fun.data.set("deaths." + p.getUniqueId(), null);
            fun.save();
            msg("Ölüm", p, "Ölüm mesajın normale döndü.", NamedTextColor.GRAY);
            return;
        }
        String raw = String.join(" ", args);
        if (raw.length() > 80) {
            msg("Ölüm", p, "Mesaj en fazla 80 karakter olabilir.", NamedTextColor.RED);
            return;
        }
        fun.data.set("deaths." + p.getUniqueId(), raw);
        fun.save();
        msg("Ölüm", p, "Ölüm mesajın ayarlandı!", NamedTextColor.GREEN);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        e.getDrops().removeIf(this::isHat);
        Player p = e.getEntity();
        String m = fun.data.getString("deaths." + p.getUniqueId());
        if (m == null || m.isEmpty()) return;
        String raw = m.contains("{isim}") ? m.replace("{isim}", p.getName()) : p.getName() + " " + m;
        e.deathMessage(LegacyComponentSerializer.legacyAmpersand().deserialize(raw)
                .colorIfAbsent(NamedTextColor.GRAY));
    }

    // ---------------------------------------------------------------- menü tıklamaları

    @EventHandler
    public void onMenuDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof MenuHolder) e.setCancelled(true);
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof MenuHolder holder)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() == null || e.getClickedInventory() != e.getView().getTopInventory()) return;
        int slot = e.getSlot();

        switch (holder.type) {
            case "boya" -> {
                DyeColor[] dyes = DyeColor.values();
                if (slot >= 0 && slot < dyes.length) {
                    Color c = dyes[slot].getColor();
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        p.closeInventory();
                        applyDye(p, c);
                    });
                } else if (slot == 18) {
                    Color c = Color.fromRGB(rnd.nextInt(256), rnd.nextInt(256), rnd.nextInt(256));
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        p.closeInventory();
                        applyDye(p, c);
                    });
                } else if (slot == 22) {
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        p.closeInventory();
                        applyDye(p, null);
                    });
                }
            }
            case "goat" -> {
                if (slot >= 0 && slot < GOAT_HORNS.size()) {
                    ItemStack horn = hornItem(GOAT_HORNS.get(slot));
                    if (horn == null) return;
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        p.closeInventory();
                        p.getInventory().addItem(horn).values()
                                .forEach(i -> p.getWorld().dropItemNaturally(p.getLocation(), i));
                        msg("Goat", p, "Keçi borusu verildi!", NamedTextColor.GREEN);
                    });
                }
            }
            case "olum" -> {
                if (slot >= 0 && slot < DEATH_PRESETS.size()) {
                    fun.data.set("deaths." + p.getUniqueId(), DEATH_PRESETS.get(slot));
                    fun.save();
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        p.closeInventory();
                        msg("Ölüm", p, "Ölüm mesajın ayarlandı!", NamedTextColor.GREEN);
                    });
                } else if (slot == 26) {
                    fun.data.set("deaths." + p.getUniqueId(), null);
                    fun.save();
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        p.closeInventory();
                        msg("Ölüm", p, "Ölüm mesajın normale döndü.", NamedTextColor.GRAY);
                    });
                }
            }
            default -> { }
        }
    }

    // ---------------------------------------------------------------- tab

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] args) {
        List<String> out = new ArrayList<>();
        String n = c.getName().toLowerCase(Locale.ROOT);
        if (args.length == 1) {
            if (n.equals("boya")) { out.add("rastgele"); out.add("sifirla"); }
            if (n.equals("harita") || n.equals("olum")) out.add("sil");
        }
        String last = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(x -> !x.startsWith(last));
        return out;
    }
}
