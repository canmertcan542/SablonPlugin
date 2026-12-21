package com.sablon;

import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;

public class Fun implements TabExecutor, Listener {

    private static final String[] COMMANDS = {
            "unvan", "ilan", "gununsozu", "koordinat", "konfeti", "hayalet", "ask",
            "gokkusagi", "kivilcim", "ates", "dans", "ruzgar", "evcil", "komutlar", "agro"
    };

    private static final List<String> QUOTES = List.of(
            "Damlaya damlaya göl olur.",
            "Sabreden derviş muradına ermiş.",
            "Bir elin nesi var, iki elin sesi var.",
            "Üzüm üzüme baka baka kararır.",
            "Ak akçe kara gün içindir.",
            "Gülü seven dikenine katlanır.",
            "Ne ekersen onu biçersin.",
            "Yuvarlanan taş yosun tutmaz.",
            "Komşu komşunun külüne muhtaçtır.",
            "Bugünün işini yarına bırakma.",
            "Çok yaşayan değil, çok gezen bilir.",
            "Lafla peynir gemisi yürümez.",
            "Her işte bir hayır vardır.",
            "Dost acı söyler.",
            "Sakla samanı, gelir zamanı.",
            "Mum dibine ışık vermez.",
            "İşleyen demir ışık saçar.",
            "Başlamak bitirmenin yarısıdır.",
            "Acele işe şeytan karışır.",
            "Gören göze, bakan göz yakışır."
    );

    private static final Map<String, EntityType> PET_TYPES = new LinkedHashMap<>();
    static {
        PET_TYPES.put("kedi", EntityType.CAT);
        PET_TYPES.put("kopek", EntityType.WOLF);
        PET_TYPES.put("tilki", EntityType.FOX);
        PET_TYPES.put("tavsan", EntityType.RABBIT);
        PET_TYPES.put("tavuk", EntityType.CHICKEN);
        PET_TYPES.put("domuz", EntityType.PIG);
        PET_TYPES.put("koyun", EntityType.SHEEP);
        PET_TYPES.put("inek", EntityType.COW);
        PET_TYPES.put("papagan", EntityType.PARROT);
        PET_TYPES.put("ari", EntityType.BEE);
        PET_TYPES.put("axolotl", EntityType.AXOLOTL);
        PET_TYPES.put("kurbaga", EntityType.FROG);
        PET_TYPES.put("kaplumbaga", EntityType.TURTLE);
        PET_TYPES.put("allay", EntityType.ALLAY);
        PET_TYPES.put("panda", EntityType.PANDA);
        PET_TYPES.put("at", EntityType.HORSE);
        PET_TYPES.put("lama", EntityType.LLAMA);
        PET_TYPES.put("keci", EntityType.GOAT);
        PET_TYPES.put("mantar_inegi", EntityType.MOOSHROOM);
    }

    private record Pet(Mob mob, BukkitTask task) {}

    private final JavaPlugin plugin;
    private final Random rnd = new Random();
    private final Map<UUID, BukkitTask> effects = new HashMap<>();
    private final Map<UUID, Pet> pets = new HashMap<>();
    private File dataFile;
    YamlConfiguration data;
    final Set<UUID> afk = new HashSet<>();

    public Fun(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void register() {
        plugin.getDataFolder().mkdirs();
        dataFile = new File(plugin.getDataFolder(), "data.yml");
        if (!dataFile.exists()) {
            for (String oldName : new String[]{"Kanka", "SablonPlugin"}) {
                File old = new File(plugin.getDataFolder().getParentFile(), oldName + "/data.yml");
                if (old.exists()) {
                    try {
                        java.nio.file.Files.copy(old.toPath(), dataFile.toPath());
                    } catch (IOException ignored) {
                        // eski veri tasinamazsa sifirdan baslar
                    }
                    break;
                }
            }
        }
        data = dataFile.exists() ? YamlConfiguration.loadConfiguration(dataFile) : new YamlConfiguration();
        for (String n : COMMANDS) {
            PluginCommand c = plugin.getCommand(n);
            if (c != null) {
                c.setExecutor(this);
                c.setTabCompleter(this);
            }
        }
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void shutdown() {
        for (BukkitTask t : new ArrayList<>(effects.values())) t.cancel();
        effects.clear();
        for (UUID id : new ArrayList<>(pets.keySet())) removePet(id, false);
    }

    boolean isEvcil(UUID entityId) {
        for (Pet pet : pets.values()) {
            if (pet.mob().getUniqueId().equals(entityId)) return true;
        }
        return false;
    }

    void save() {
        try {
            data.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().warning("data.yml kaydedilemedi: " + e.getMessage());
        }
    }

    private void msg(String tag, CommandSender s, String text, NamedTextColor color) {
        s.sendMessage(Component.text("[" + tag + "] ", NamedTextColor.GOLD).append(Component.text(text, color)));
    }

    // ---------------------------------------------------------------- komutlar

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        String n = cmd.getName().toLowerCase(Locale.ROOT);
        if (n.equals("ilan")) return ilan(sender, args);
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Bu komut sadece oyuncular içindir.");
            return true;
        }
        switch (n) {
            case "unvan" -> unvan(p, args);
            case "gununsozu" -> gununSozu(p);
            case "koordinat" -> koordinat(p);
            case "konfeti" -> konfeti(p);
            case "hayalet" -> hayalet(p);
            case "ask" -> ask(p);
            case "gokkusagi" -> gokkusagi(p);
            case "kivilcim" -> kivilcim(p);
            case "ates" -> ates(p);
            case "dans" -> dans(p);
            case "ruzgar" -> ruzgar(p);
            case "evcil" -> evcil(p, args);
            case "komutlar" -> komutlar(p);
            case "agro" -> agro(p, args);
            default -> { return false; }
        }
        return true;
    }

    // ---------------------------------------------------------------- /unvan

    private static final List<String> TITLE_PRESETS = List.of(
            "Kral", "Kraliçe", "Prens", "Prenses", "Efsane", "Usta", "Çaylak", "Savaşçı", "Avcı",
            "Madenci", "Mimar", "Şef", "Gölge", "Ejder", "Dahi", "Korsan", "Ninja", "Şövalye");

    private static final int DEFAULT_TITLE_RGB = 0xFFAA00;

    private static class TitleHolder implements InventoryHolder {
        @Override
        public Inventory getInventory() { return null; }
    }

    private record TitleState(String text, int rgb, boolean bold, boolean brackets) {}

    private TitleState titleState(UUID id) {
        String base = "titles." + id;
        if (data.isString(base)) {
            return new TitleState(data.getString(base), DEFAULT_TITLE_RGB, false, true);
        }
        if (!data.isConfigurationSection(base)) return null;
        String text = data.getString(base + ".text");
        if (text == null || text.isEmpty()) return null;
        return new TitleState(text, data.getInt(base + ".color", DEFAULT_TITLE_RGB),
                data.getBoolean(base + ".bold", false), data.getBoolean(base + ".brackets", true));
    }

    private void setTitleState(UUID id, TitleState s) {
        String base = "titles." + id;
        data.set(base, null);
        data.set(base + ".text", s.text());
        data.set(base + ".color", s.rgb());
        data.set(base + ".bold", s.bold());
        data.set(base + ".brackets", s.brackets());
        save();
    }

    private Component titleComponent(TitleState s) {
        Component t = LegacyComponentSerializer.legacyAmpersand().deserialize(s.text())
                .colorIfAbsent(TextColor.color(s.rgb()));
        if (s.bold()) t = t.decorationIfAbsent(TextDecoration.BOLD, TextDecoration.State.TRUE);
        if (s.brackets()) {
            t = Component.empty()
                    .append(Component.text("[", NamedTextColor.GRAY))
                    .append(t)
                    .append(Component.text("]", NamedTextColor.GRAY));
        }
        return t;
    }

    private void unvan(Player p, String[] args) {
        if (args.length == 0) {
            openTitleMenu(p);
            return;
        }
        UUID id = p.getUniqueId();
        if (args[0].equalsIgnoreCase("sil")) {
            data.set("titles." + id, null);
            save();
            applyTitle(p);
            msg("Unvan", p, "Unvanın kaldırıldı.", NamedTextColor.GRAY);
            return;
        }
        String raw = String.join(" ", args);
        String plain = raw.replaceAll("(?i)&[0-9a-fk-or]", "");
        if (plain.length() > 16) {
            msg("Unvan", p, "Unvan en fazla 16 karakter olabilir.", NamedTextColor.RED);
            return;
        }
        TitleState old = titleState(id);
        setTitleState(id, new TitleState(raw,
                old == null ? DEFAULT_TITLE_RGB : old.rgb(),
                old != null && old.bold(),
                old == null || old.brackets()));
        applyTitle(p);
        msg("Unvan", p, "Unvanın ayarlandı! Rengi ve stili /unvan menüsünden değiştirebilirsin.", NamedTextColor.GREEN);
    }

    private ItemStack menuItem(Material m, String name, TextColor color, String... lore) {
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

    private void openTitleMenu(Player p) {
        Inventory inv = Bukkit.createInventory(new TitleHolder(), 54,
                Component.text("Unvan menüsü", NamedTextColor.DARK_PURPLE));
        fillTitleMenu(inv, p.getUniqueId());
        p.openInventory(inv);
    }

    private void fillTitleMenu(Inventory inv, UUID id) {
        inv.clear();
        TitleState st = titleState(id);
        int rgb = st == null ? DEFAULT_TITLE_RGB : st.rgb();
        for (int i = 0; i < TITLE_PRESETS.size(); i++) {
            inv.setItem(i, menuItem(Material.NAME_TAG, TITLE_PRESETS.get(i), TextColor.color(rgb), "Tıkla: unvan yap"));
        }
        DyeColor[] dyes = DyeColor.values();
        for (int i = 0; i < dyes.length; i++) {
            inv.setItem(27 + i, menuItem(Material.valueOf(dyes[i].name() + "_DYE"),
                    dyes[i].name().toLowerCase(Locale.ROOT).replace('_', ' '),
                    TextColor.color(dyes[i].getColor().asRGB()), "Tıkla: unvan rengi"));
        }
        boolean bold = st != null && st.bold();
        boolean br = st == null || st.brackets();
        inv.setItem(45, menuItem(Material.BLAZE_POWDER, "Kalın yazı: " + (bold ? "açık" : "kapalı"),
                NamedTextColor.YELLOW, "Tıkla: aç / kapat"));
        inv.setItem(46, menuItem(Material.OAK_SIGN, "Köşeli parantez: " + (br ? "açık" : "kapalı"),
                NamedTextColor.YELLOW, "Tıkla: aç / kapat"));
        if (st != null) {
            ItemStack prev = new ItemStack(Material.NAME_TAG);
            ItemMeta pm = prev.getItemMeta();
            pm.displayName(Component.empty().append(titleComponent(st)).append(Component.text(" Senin Adın"))
                    .decoration(TextDecoration.ITALIC, false));
            prev.setItemMeta(pm);
            inv.setItem(49, prev);
        } else {
            inv.setItem(49, menuItem(Material.NAME_TAG, "Henüz unvanın yok", NamedTextColor.GRAY,
                    "Yukarıdan bir unvan seç"));
        }
        inv.setItem(52, menuItem(Material.BARRIER, "Unvanı kaldır", NamedTextColor.RED));
        inv.setItem(53, menuItem(Material.PAPER, "Kendi yazın için", NamedTextColor.AQUA,
                "/unvan <yazı>  (& ile renk)"));
    }

    @EventHandler
    public void onTitleDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof TitleHolder) e.setCancelled(true);
    }

    @EventHandler
    public void onTitleClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof TitleHolder)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Inventory top = e.getView().getTopInventory();
        if (e.getClickedInventory() == null || e.getClickedInventory() != top) return;
        int slot = e.getSlot();
        UUID id = p.getUniqueId();
        TitleState st = titleState(id);

        if (slot >= 0 && slot < TITLE_PRESETS.size()) {
            setTitleState(id, new TitleState(TITLE_PRESETS.get(slot),
                    st == null ? DEFAULT_TITLE_RGB : st.rgb(),
                    st != null && st.bold(),
                    st == null || st.brackets()));
        } else if (slot >= 27 && slot < 27 + DyeColor.values().length) {
            if (st == null) {
                msg("Unvan", p, "Önce bir unvan seç.", NamedTextColor.RED);
                return;
            }
            DyeColor d = DyeColor.values()[slot - 27];
            setTitleState(id, new TitleState(st.text(), d.getColor().asRGB(), st.bold(), st.brackets()));
        } else if (slot == 45) {
            if (st == null) {
                msg("Unvan", p, "Önce bir unvan seç.", NamedTextColor.RED);
                return;
            }
            setTitleState(id, new TitleState(st.text(), st.rgb(), !st.bold(), st.brackets()));
        } else if (slot == 46) {
            if (st == null) {
                msg("Unvan", p, "Önce bir unvan seç.", NamedTextColor.RED);
                return;
            }
            setTitleState(id, new TitleState(st.text(), st.rgb(), st.bold(), !st.brackets()));
        } else if (slot == 52) {
            data.set("titles." + id, null);
            save();
        } else {
            return;
        }
        applyTitle(p);
        fillTitleMenu(top, id);
    }

    void applyTitle(Player p) {
        TitleState st = titleState(p.getUniqueId());
        boolean isAfk = afk.contains(p.getUniqueId());
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        String tname = "unv" + p.getUniqueId().toString().replace("-", "").substring(0, 12);
        Team team = sb.getTeam(tname);
        if (st == null && !isAfk) {
            if (team != null) team.unregister();
            p.displayName(null);
            p.playerListName(null);
            return;
        }
        if (team == null) team = sb.registerNewTeam(tname);
        Component prefix = Component.empty();
        if (isAfk) prefix = prefix.append(Component.text("[AFK] ", NamedTextColor.GRAY));
        if (st != null) prefix = prefix.append(titleComponent(st)).append(Component.text(" "));
        team.prefix(prefix);
        team.addEntry(p.getName());
        Component full = Component.empty().append(prefix).append(Component.text(p.getName()));
        p.displayName(full);
        p.playerListName(full);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        applyTitle(e.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        BukkitTask t = effects.remove(id);
        if (t != null) t.cancel();
        removePet(id, false);
    }

    // ---------------------------------------------------------------- /ilan

    private boolean ilan(CommandSender sender, String[] args) {
        if (!sender.hasPermission("sablon.ilan")) {
            msg("Duyuru", sender, "Bu komut sadece operatörlere özel.", NamedTextColor.RED);
            return true;
        }
        if (args.length == 0) {
            msg("Duyuru", sender, "Kullanım: /ilan <mesaj>", NamedTextColor.RED);
            return true;
        }
        Component text = LegacyComponentSerializer.legacyAmpersand().deserialize(String.join(" ", args));
        Title title = Title.title(text, Component.text("DUYURU", NamedTextColor.GOLD, TextDecoration.BOLD),
                Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(4), Duration.ofSeconds(1)));
        for (Player o : Bukkit.getOnlinePlayers()) {
            o.showTitle(title);
            o.playSound(o.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1f);
        }
        Bukkit.broadcast(Component.text("[DUYURU] ", NamedTextColor.GOLD, TextDecoration.BOLD).append(text));
        return true;
    }

    // ---------------------------------------------------------------- /gununsozu, /koordinat

    private void gununSozu(Player p) {
        String q = QUOTES.get(LocalDate.now().getDayOfYear() % QUOTES.size());
        p.sendMessage(Component.text("Günün sözü: ", NamedTextColor.GOLD, TextDecoration.BOLD)
                .append(Component.text(q, NamedTextColor.YELLOW)));
    }

    private void koordinat(Player p) {
        Location l = p.getLocation();
        String dim = switch (p.getWorld().getEnvironment()) {
            case NETHER -> "Nether";
            case THE_END -> "End";
            default -> "Overworld";
        };
        Bukkit.broadcast(Component.text("[Konum] ", NamedTextColor.AQUA)
                .append(Component.text(p.getName() + " şu an: ", NamedTextColor.GRAY))
                .append(Component.text(l.getBlockX() + ", " + l.getBlockY() + ", " + l.getBlockZ(), NamedTextColor.GREEN))
                .append(Component.text(" (" + dim + ")", NamedTextColor.GRAY)));
    }

    // ---------------------------------------------------------------- efektler (10 sn)

    private void stopEffect(UUID id) {
        BukkitTask old = effects.remove(id);
        if (old != null) old.cancel();
    }

    private void effect(Player p, int seconds, BiConsumer<Player, Integer> tick) {
        stopEffect(p.getUniqueId());
        BukkitTask task = new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (!p.isOnline() || t >= seconds * 10) {
                    cancel();
                    effects.remove(p.getUniqueId());
                    return;
                }
                tick.accept(p, t);
                t++;
            }
        }.runTaskTimer(plugin, 0L, 2L);
        effects.put(p.getUniqueId(), task);
    }

    private void konfeti(Player p) {
        effect(p, 10, (pl, t) -> {
            Location l = pl.getLocation().add(0, 2.2, 0);
            if (t == 0) pl.getWorld().playSound(l, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1f, 1f);
            for (int i = 0; i < 12; i++) {
                Color c = Color.fromRGB(rnd.nextInt(256), rnd.nextInt(256), rnd.nextInt(256));
                pl.getWorld().spawnParticle(Particle.DUST,
                        l.clone().add(rnd.nextGaussian() * 0.8, rnd.nextDouble() * 0.5, rnd.nextGaussian() * 0.8),
                        1, 0, 0, 0, 0, new Particle.DustOptions(c, 1.3f));
            }
        });
    }

    private void hayalet(Player p) {
        effect(p, 10, (pl, t) -> {
            Location l = pl.getLocation();
            if (t == 0) pl.getWorld().playSound(l, Sound.ENTITY_VEX_AMBIENT, 1f, 0.6f);
            double a = t * 0.4;
            for (int k = 0; k < 2; k++) {
                double ang = a + k * Math.PI;
                pl.getWorld().spawnParticle(Particle.SOUL,
                        l.clone().add(Math.cos(ang) * 0.9, 0.3 + (t % 20) * 0.1, Math.sin(ang) * 0.9),
                        1, 0, 0, 0, 0.01);
            }
            if (t % 10 == 0) {
                pl.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, l.clone().add(0, 1, 0), 6, 0.4, 0.6, 0.4, 0.01);
            }
        });
    }

    private void ask(Player p) {
        effect(p, 10, (pl, t) -> {
            Location l = pl.getLocation().add(0, 2.1, 0);
            if (t == 0) pl.getWorld().playSound(l, Sound.ENTITY_VILLAGER_YES, 1f, 1.2f);
            pl.getWorld().spawnParticle(Particle.HEART, l, 2, 0.6, 0.3, 0.6, 0);
        });
    }

    private Color rainbow(float hue) {
        int rgb = java.awt.Color.HSBtoRGB(hue % 1f, 1f, 1f);
        return Color.fromRGB((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255);
    }

    private void gokkusagi(Player p) {
        effect(p, 10, (pl, t) -> {
            Location l = pl.getLocation();
            for (int k = 0; k < 7; k++) {
                double ang = t * 0.35 + k * (Math.PI * 2 / 7);
                double h = (t * 0.05 + k * 0.3) % 2.2;
                float hue = (float) ((t * 0.03 + k / 7.0) % 1.0);
                pl.getWorld().spawnParticle(Particle.DUST,
                        l.clone().add(Math.cos(ang), h, Math.sin(ang)),
                        1, 0, 0, 0, 0, new Particle.DustOptions(rainbow(hue), 1.4f));
            }
        });
    }

    private void kivilcim(Player p) {
        effect(p, 10, (pl, t) -> {
            Location l = pl.getLocation().add(0, 1, 0);
            pl.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, l, 8, 0.6, 0.7, 0.6, 0.05);
            if (t % 3 == 0) pl.getWorld().spawnParticle(Particle.FIREWORK, l, 2, 0.5, 0.6, 0.5, 0.02);
            if (t % 5 == 0) pl.getWorld().playSound(l, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.5f);
        });
    }

    private void ates(Player p) {
        effect(p, 10, (pl, t) -> {
            Location l = pl.getLocation().add(0, 0.2, 0);
            for (int k = 0; k < 8; k++) {
                double ang = t * 0.3 + k * (Math.PI / 4);
                pl.getWorld().spawnParticle(Particle.FLAME,
                        l.clone().add(Math.cos(ang) * 1.2, (k % 2) * 0.4, Math.sin(ang) * 1.2),
                        1, 0, 0.05, 0, 0.005);
            }
            if (t % 10 == 0) pl.getWorld().playSound(l, Sound.BLOCK_FIRE_AMBIENT, 0.8f, 1f);
        });
    }

    private void dans(Player p) {
        effect(p, 8, (pl, t) -> {
            Location loc = pl.getLocation();
            pl.setRotation(loc.getYaw() + 25f, loc.getPitch());
            if (t % 8 == 0 && pl.isOnGround()) {
                pl.setVelocity(pl.getVelocity().setY(0.35));
            }
            Location head = loc.clone().add(0, 2.1, 0);
            pl.getWorld().spawnParticle(Particle.NOTE, head, 0, rnd.nextInt(25) / 24.0, 0, 0, 1);
            if (t % 10 == 0) {
                pl.getWorld().playSound(head, Sound.BLOCK_NOTE_BLOCK_HARP, 1f, 0.7f + rnd.nextFloat());
            }
        });
    }

    private void ruzgar(Player p) {
        effect(p, 10, (pl, t) -> {
            Location l = pl.getLocation().add(0, 1, 0);
            for (int k = 0; k < 3; k++) {
                double ang = t * 0.5 + k * 2.09;
                double r = 0.8 + 0.2 * k;
                pl.getWorld().spawnParticle(Particle.CLOUD,
                        l.clone().add(Math.cos(ang) * r, k * 0.5 - 0.4 + Math.sin(t * 0.2) * 0.3, Math.sin(ang) * r),
                        1, 0, 0, 0, 0.02);
            }
            if (t % 15 == 0) pl.getWorld().playSound(l, Sound.ITEM_ELYTRA_FLYING, 0.4f, 1f);
        });
    }

    // ---------------------------------------------------------------- /evcil

    private int parseSeconds(String s) {
        try {
            s = s.toLowerCase(Locale.ROOT);
            if (s.endsWith("dk")) return Integer.parseInt(s.substring(0, s.length() - 2)) * 60;
            if (s.endsWith("s")) return Integer.parseInt(s.substring(0, s.length() - 1));
            if (s.endsWith("m")) return Integer.parseInt(s.substring(0, s.length() - 1)) * 60;
            return Integer.parseInt(s) * 60; // sadece sayı = dakika
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void evcil(Player p, String[] args) {
        if (args.length == 0) {
            msg("Evcil", p, "Kullanım: /evcil <canlı> [süre]  (süre dakika, en fazla 10; örn. 5 veya 30s)", NamedTextColor.RED);
            msg("Evcil", p, "Canlılar: " + String.join(", ", PET_TYPES.keySet()), NamedTextColor.GRAY);
            return;
        }
        if (args[0].equalsIgnoreCase("sil")) {
            if (pets.containsKey(p.getUniqueId())) {
                removePet(p.getUniqueId(), true);
                msg("Evcil", p, "Evcilin gitti.", NamedTextColor.GRAY);
            } else {
                msg("Evcil", p, "Zaten evcilin yok.", NamedTextColor.GRAY);
            }
            return;
        }
        String key = args[0].toLowerCase(Locale.ROOT);
        EntityType type = PET_TYPES.get(key);
        if (type == null) {
            msg("Evcil", p, "Geçersiz canlı! Seçenekler: " + String.join(", ", PET_TYPES.keySet()), NamedTextColor.RED);
            return;
        }
        int secs = 300;
        if (args.length >= 2) {
            secs = parseSeconds(args[1]);
            if (secs < 0) {
                msg("Evcil", p, "Geçersiz süre! Örnek: 5 (dakika) veya 30s (saniye)", NamedTextColor.RED);
                return;
            }
            if (secs > 600) {
                secs = 600;
                msg("Evcil", p, "En fazla 10 dakika olabilir, süre 10 dakikaya ayarlandı.", NamedTextColor.YELLOW);
            }
            if (secs < 10) secs = 10;
        }
        removePet(p.getUniqueId(), false);

        var ent = p.getWorld().spawnEntity(p.getLocation(), type);
        if (!(ent instanceof Mob mob)) {
            ent.remove();
            msg("Evcil", p, "Bu canlı oluşturulamadı.", NamedTextColor.RED);
            return;
        }
        mob.setInvulnerable(true);
        mob.setPersistent(false);
        mob.setRemoveWhenFarAway(false);
        mob.customName(Component.text(p.getName() + " (evcil)", NamedTextColor.YELLOW));
        mob.setCustomNameVisible(true);
        if (mob instanceof Ageable a) {
            a.setBaby();
            a.setAgeLock(true);
        }
        if (mob instanceof Tameable t) {
            t.setTamed(true);
            t.setOwner(p);
        }

        long endAt = System.currentTimeMillis() + secs * 1000L;
        UUID id = p.getUniqueId();
        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                if (!p.isOnline() || !mob.isValid()) {
                    removePet(id, false);
                    return;
                }
                if (System.currentTimeMillis() >= endAt) {
                    removePet(id, true);
                    msg("Evcil", p, "Evcilin gitti, süre doldu.", NamedTextColor.GRAY);
                    return;
                }
                if (mob.getTarget() != null) mob.setTarget(null);
                Location pl = p.getLocation();
                Location ml = mob.getLocation();
                if (!ml.getWorld().equals(pl.getWorld()) || ml.distanceSquared(pl) > 18 * 18) {
                    mob.teleport(pl);
                } else if (ml.distanceSquared(pl) > 9) {
                    mob.getPathfinder().moveTo(pl, 1.3);
                }
            }
        }.runTaskTimer(plugin, 10L, 10L);
        pets.put(id, new Pet(mob, task));
        msg("Evcil", p, "Evcilin geldi! (" + (secs >= 60 ? (secs / 60) + " dk" : secs + " sn")
                + ") Silmek için /evcil sil", NamedTextColor.GREEN);
    }

    private void removePet(UUID id, boolean poof) {
        Pet pet = pets.remove(id);
        if (pet == null) return;
        pet.task().cancel();
        Mob m = pet.mob();
        if (m.isValid()) {
            if (poof) m.getWorld().spawnParticle(Particle.CLOUD, m.getLocation().add(0, 0.5, 0), 15, 0.3, 0.3, 0.3, 0.02);
            m.remove();
        }
    }

    // ---------------------------------------------------------------- /agro

    private void agro(Player p, String[] args) {
        boolean all = args.length > 0 && args[0].equalsIgnoreCase("hepsi");
        if (all && !p.hasPermission("sablon.agro")) {
            msg("Agro", p, "/agro hepsi sadece operatörlere özel.", NamedTextColor.RED);
            return;
        }
        int count = 0;
        for (World w : Bukkit.getWorlds()) {
            for (Wolf wolf : w.getEntitiesByClass(Wolf.class)) {
                LivingEntity target = wolf.getTarget();
                boolean match = all ? (target instanceof Player) : (target != null && target.equals(p));
                if (!match) continue;
                wolf.setTarget(null);
                wolf.setAngry(false);
                count++;
            }
        }
        if (count == 0) {
            msg("Agro", p, "Sana agrolanmış kurt bulunamadı.", NamedTextColor.GRAY);
        } else {
            msg("Agro", p, count + " kurdun agrosu sıfırlandı.", NamedTextColor.GREEN);
        }
    }

    // ---------------------------------------------------------------- /komutlar (kitap)

    private Component entry(String cmd, String desc) {
        return Component.empty()
                .append(Component.text(cmd, NamedTextColor.DARK_BLUE, TextDecoration.BOLD))
                .append(Component.newline())
                .append(Component.text(desc, NamedTextColor.BLACK))
                .append(Component.newline())
                .append(Component.newline());
    }

    private Component join(Component... parts) {
        Component c = Component.empty();
        for (Component x : parts) c = c.append(x);
        return c;
    }

    private void komutlar(Player p) {
        List<Component> pages = new ArrayList<>();
        pages.add(join(
                Component.text("KOMUTLAR REHBERİ", NamedTextColor.DARK_RED, TextDecoration.BOLD),
                Component.newline(), Component.newline(),
                Component.text("Sayfaları çevirerek tüm komutlara bakabilirsin.", NamedTextColor.BLACK),
                Component.newline(), Component.newline(),
                Component.text("Kitabı kapatınca kaybolur.", NamedTextColor.DARK_GRAY)));
        pages.add(join(
                entry("/sablon", "Elindeki zırha şablon basar. Menüden madde ve şablon seç."),
                entry("/etiket <isim>", "Yazdığın isimle isim etiketi verir. & ile renk.")));
        pages.add(join(
                entry("/unvan", "Menü açar: hazır unvan, renk, kalın yazı ve köşeli parantez seç."),
                entry("/unvan <yazı>", "Kendi yazınla unvan (16 harf, & ile renk). /unvan sil kaldırır.")));
        pages.add(join(
                entry("/bayrak", "Menüden bayrak (banner) tasarla ve al."),
                entry("/ilan <mesaj>", "Herkese büyük duyuru. Sadece operatör.")));
        pages.add(join(
                entry("/gununsozu", "Günün sözünü gösterir."),
                entry("/koordinat", "Konumunu herkese yazar.")));
        pages.add(join(
                entry("/evcil <canlı> [süre]", "Peşinden gelen evcil. Süre dakika, en fazla 10 (30s de olur)."),
                entry("/evcil sil", "Evcilini gönderir.")));
        pages.add(join(
                Component.text("Efektler (10 sn)", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD),
                Component.newline(), Component.newline(),
                entry("/konfeti", "Üstüne konfeti yağar."),
                entry("/hayalet", "Etrafında ruhlar döner."),
                entry("/ask", "Kalpler uçuşur.")));
        pages.add(join(
                entry("/gokkusagi", "Gökkuşağı renkleri sarar."),
                entry("/kivilcim", "Kıvılcımlar saçılır."),
                entry("/ates", "Zararsız ateş halkası.")));
        pages.add(join(
                entry("/dans", "Karakterin dönerek dans eder."),
                entry("/ruzgar", "Etrafında rüzgar fırtınası."),
                entry("/komutlar", "Bu kitabı açar.")));
        pages.add(join(
                entry("/agro", "Sana agrolanmış tüm kurtların agrosunu sıfırlar."),
                entry("/agro hepsi", "Herhangi bir oyuncuya agrolu tüm kurtları sıfırlar. Sadece operatör.")));
        pages.add(join(
                entry("/kafa", "Elindeki eşyayı kafana takar."),
                entry("/boya", "Elindeki deri zırhı menüden boyar. /boya #ff8800 de olur.")));
        pages.add(join(
                entry("/harita <isim>", "Elindeki haritaya isim verir."),
                entry("/afk", "AFK etiketi koyar, hareket edince kalkar.")));
        pages.add(join(
                entry("/espri", "Herkese bir espri anlatır."),
                entry("/olum", "Ölüm mesajını menüden veya kendi yazınla seç.")));
        pages.add(join(
                entry("/goat", "Menüden istediğin keçi borusunu (goat horn) al."),
                entry("Keçi borusu çalınca", "Evcilleştirip isim verdiğin atın yanına ışınlanır.")));
        pages.add(join(
                entry("/kurt", "Kurt menüsü: saldırı, oturt, ışınla, ev noktası, parlat, tasma rengi, kaldır. En fazla 20 köpek."),
                entry("/kurt guven <oyuncu>", "Saldırı modunda kurtların dokunmayacağı oyuncu. /kurt guvensil ile kaldır.")));

        p.openBook(Book.book(Component.text("Komutlar"), Component.text("Sunucu"), pages));
    }

    // ---------------------------------------------------------------- tab complete

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] args) {
        List<String> out = new ArrayList<>();
        String n = c.getName().toLowerCase(Locale.ROOT);
        if (n.equals("unvan") && args.length == 1) out.add("sil");
        if (n.equals("evcil")) {
            if (args.length == 1) {
                out.addAll(PET_TYPES.keySet());
                out.add("sil");
            } else if (args.length == 2) {
                out.addAll(Arrays.asList("1", "5", "10", "30s"));
            }
        }
        String last = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(x -> !x.startsWith(last));
        return out;
    }
}
