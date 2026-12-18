package com.sablon;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.banner.PatternType;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BannerMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public class BannerMenu implements TabExecutor, Listener {

    private static final int MAX_LAYERS = 6;

    private static final List<String> PATTERN_KEYS = List.of(
            "stripe_bottom", "stripe_top", "stripe_left", "stripe_right", "stripe_center", "stripe_middle",
            "stripe_downright", "stripe_downleft", "small_stripes", "cross", "straight_cross",
            "diagonal_left", "diagonal_right", "diagonal_up_left", "diagonal_up_right",
            "half_vertical", "half_horizontal", "half_vertical_right", "half_horizontal_bottom",
            "square_bottom_left", "square_bottom_right", "square_top_left", "square_top_right",
            "triangle_bottom", "triangle_top", "triangles_bottom", "triangles_top",
            "circle", "rhombus", "border", "curly_border", "gradient", "gradient_up", "bricks",
            "creeper", "skull", "flower", "mojang", "globe", "piglin", "flow", "guster");

    private static class Session {
        DyeColor base = DyeColor.WHITE;
        final List<Pattern> layers = new ArrayList<>();
        PatternType pending;
    }

    private static class MenuHolder implements InventoryHolder {
        final int stage; // 0 = zemin rengi, 1 = desen, 2 = desen rengi
        MenuHolder(int stage) { this.stage = stage; }
        @Override
        public Inventory getInventory() { return null; }
    }

    private final JavaPlugin plugin;
    private final Map<UUID, Session> sessions = new HashMap<>();

    public BannerMenu(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void register() {
        PluginCommand c = plugin.getCommand("bayrak");
        if (c != null) {
            c.setExecutor(this);
            c.setTabCompleter(this);
        }
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Bu komut sadece oyuncular içindir.");
            return true;
        }
        sessions.put(p.getUniqueId(), new Session());
        openBase(p);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] a) {
        return List.of();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        sessions.remove(e.getPlayer().getUniqueId());
    }

    // ------------------------------------------------------------ yardımcılar

    private String pretty(String s) {
        return s.toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private ItemStack named(Material m, String name, NamedTextColor color) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Component.text(name, color).decoration(TextDecoration.ITALIC, false));
        it.setItemMeta(meta);
        return it;
    }

    private Material banner(DyeColor c) {
        return Material.valueOf(c.name() + "_BANNER");
    }

    private Material dye(DyeColor c) {
        return Material.valueOf(c.name() + "_DYE");
    }

    private PatternType type(String key) {
        return Registry.BANNER_PATTERN.get(NamespacedKey.minecraft(key));
    }

    private ItemStack buildBanner(Session s) {
        ItemStack it = new ItemStack(banner(s.base));
        BannerMeta bm = (BannerMeta) it.getItemMeta();
        bm.setPatterns(new ArrayList<>(s.layers));
        bm.displayName(Component.text("Bayrağım", NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
        it.setItemMeta(bm);
        return it;
    }

    // ------------------------------------------------------------ menüler

    private void openBase(Player p) {
        Inventory inv = Bukkit.createInventory(new MenuHolder(0), 27,
                Component.text("Bayrak 1/3 - Zemin rengi", NamedTextColor.DARK_PURPLE));
        int slot = 0;
        for (DyeColor c : DyeColor.values()) {
            inv.setItem(slot++, named(banner(c), pretty(c.name()), NamedTextColor.YELLOW));
        }
        p.openInventory(inv);
    }

    private void openPatterns(Player p, Session s) {
        Inventory inv = Bukkit.createInventory(new MenuHolder(1), 54,
                Component.text("Bayrak 2/3 - Desen (" + s.layers.size() + "/" + MAX_LAYERS + ")",
                        NamedTextColor.DARK_PURPLE));
        int slot = 0;
        for (String key : PATTERN_KEYS) {
            PatternType pt = type(key);
            if (pt == null) continue;
            ItemStack it = new ItemStack(Material.WHITE_BANNER);
            BannerMeta bm = (BannerMeta) it.getItemMeta();
            bm.addPattern(new Pattern(DyeColor.BLACK, pt));
            bm.displayName(Component.text(pretty(key), NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false));
            it.setItemMeta(bm);
            inv.setItem(slot++, it);
        }
        if (!s.layers.isEmpty()) {
            inv.setItem(45, named(Material.ARROW, "Son deseni geri al", NamedTextColor.YELLOW));
        }
        ItemStack preview = buildBanner(s);
        ItemMeta pm = preview.getItemMeta();
        pm.displayName(Component.text("BİTİR (tıkla ve al)", NamedTextColor.GREEN, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        preview.setItemMeta(pm);
        inv.setItem(49, preview);
        inv.setItem(53, named(Material.BARRIER, "İptal", NamedTextColor.RED));
        p.openInventory(inv);
    }

    private void openColors(Player p) {
        Inventory inv = Bukkit.createInventory(new MenuHolder(2), 27,
                Component.text("Bayrak 3/3 - Desen rengi", NamedTextColor.DARK_PURPLE));
        int slot = 0;
        for (DyeColor c : DyeColor.values()) {
            inv.setItem(slot++, named(dye(c), pretty(c.name()), NamedTextColor.YELLOW));
        }
        inv.setItem(26, named(Material.ARROW, "Geri", NamedTextColor.RED));
        p.openInventory(inv);
    }

    // ------------------------------------------------------------ tıklama

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof MenuHolder) e.setCancelled(true);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof MenuHolder holder)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() == null || e.getClickedInventory() != e.getView().getTopInventory()) return;
        Session s = sessions.get(p.getUniqueId());
        if (s == null) {
            p.closeInventory();
            return;
        }
        int slot = e.getSlot();
        DyeColor[] colors = DyeColor.values();

        switch (holder.stage) {
            case 0 -> {
                if (slot < 0 || slot >= colors.length) return;
                s.base = colors[slot];
                Bukkit.getScheduler().runTask(plugin, () -> openPatterns(p, s));
            }
            case 1 -> {
                if (slot == 53) {
                    sessions.remove(p.getUniqueId());
                    Bukkit.getScheduler().runTask(plugin, () -> p.closeInventory());
                    return;
                }
                if (slot == 49) {
                    ItemStack result = buildBanner(s);
                    sessions.remove(p.getUniqueId());
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        p.closeInventory();
                        p.getInventory().addItem(result).values()
                                .forEach(i -> p.getWorld().dropItemNaturally(p.getLocation(), i));
                        p.sendMessage(Component.text("[Bayrak] ", NamedTextColor.GOLD)
                                .append(Component.text("Bayrağın hazır!", NamedTextColor.GREEN)));
                    });
                    return;
                }
                if (slot == 45 && !s.layers.isEmpty()) {
                    s.layers.remove(s.layers.size() - 1);
                    Bukkit.getScheduler().runTask(plugin, () -> openPatterns(p, s));
                    return;
                }
                if (slot < 0 || slot >= PATTERN_KEYS.size()) return;
                if (s.layers.size() >= MAX_LAYERS) {
                    p.sendMessage(Component.text("[Bayrak] En fazla " + MAX_LAYERS
                            + " katman olabilir, ortadaki bayrağa tıklayıp bitir.", NamedTextColor.RED));
                    return;
                }
                PatternType pt = type(PATTERN_KEYS.get(slot));
                if (pt == null) return;
                s.pending = pt;
                Bukkit.getScheduler().runTask(plugin, () -> openColors(p));
            }
            case 2 -> {
                if (slot == 26) {
                    Bukkit.getScheduler().runTask(plugin, () -> openPatterns(p, s));
                    return;
                }
                if (slot < 0 || slot >= colors.length || s.pending == null) return;
                s.layers.add(new Pattern(colors[slot], s.pending));
                s.pending = null;
                Bukkit.getScheduler().runTask(plugin, () -> openPatterns(p, s));
            }
            default -> { }
        }
    }
}
