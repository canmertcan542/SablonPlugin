package com.sablon;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

public class SablonPlugin extends JavaPlugin implements Listener, TabExecutor {

    // madde adi -> GUI ikonu
    private static final Map<String, Material> MATERIALS = new LinkedHashMap<>();
    static {
        MATERIALS.put("quartz", Material.QUARTZ);
        MATERIALS.put("iron", Material.IRON_INGOT);
        MATERIALS.put("netherite", Material.NETHERITE_INGOT);
        MATERIALS.put("redstone", Material.REDSTONE);
        MATERIALS.put("copper", Material.COPPER_INGOT);
        MATERIALS.put("gold", Material.GOLD_INGOT);
        MATERIALS.put("emerald", Material.EMERALD);
        MATERIALS.put("diamond", Material.DIAMOND);
        MATERIALS.put("lapis", Material.LAPIS_LAZULI);
        MATERIALS.put("amethyst", Material.AMETHYST_SHARD);
        MATERIALS.put("resin", Material.RESIN_BRICK);
    }

    private static final List<String> PATTERNS = List.of(
            "sentry", "dune", "coast", "wild", "ward", "eye", "vex", "tide", "snout",
            "rib", "spire", "wayfinder", "shaper", "silence", "raiser", "host", "flow", "bolt");

    private static class SablonHolder implements InventoryHolder {
        final String material; // null = madde menusu, dolu = sablon menusu
        SablonHolder(String material) { this.material = material; }
        @Override
        public Inventory getInventory() { return null; }
    }

    private Fun fun;

    @Override
    public void onDisable() {
        if (fun != null) fun.shutdown();
    }

    @Override
    public void onEnable() {
        getCommand("sablon").setExecutor(this);
        getCommand("sablon").setTabCompleter(this);
        getCommand("etiket").setExecutor(this);
        fun = new Fun(this);
        fun.register();
        new BannerMenu(this).register();
        new Extra(this, fun).register();
        new WolfMenu(this, fun).register();
        Bukkit.getPluginManager().registerEvents(this, this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Bu komut sadece oyuncular icindir.");
            return true;
        }
        if (cmd.getName().equalsIgnoreCase("etiket")) {
            return giveNameTag(p, args);
        }
        if (!p.hasPermission("sablon.use")) {
            msg("Zırh", p, "Bu komut icin iznin yok.", NamedTextColor.RED);
            return true;
        }
        if (!holdingArmor(p)) {
            msg("Zırh", p, "Elinde bir zirh parcasi tutmalisin!", NamedTextColor.RED);
            return true;
        }
        // /sablon <madde> <sablon> -> direkt uygula
        if (args.length >= 2) {
            apply(p, args[0], String.join("_", Arrays.copyOfRange(args, 1, args.length)));
            return true;
        }
        // /sablon <madde> -> direkt sablon menusu
        if (args.length == 1) {
            String mat = normalize(args[0]);
            if (!MATERIALS.containsKey(mat)) {
                msg("Zırh", p, "Gecersiz madde! Secenekler: " + String.join(", ", MATERIALS.keySet()), NamedTextColor.RED);
                return true;
            }
            openPatternGui(p, mat);
            return true;
        }
        openMaterialGui(p);
        return true;
    }

    private boolean giveNameTag(Player p, String[] args) {
        if (!p.hasPermission("sablon.etiket")) {
            msg("Etiket", p, "Bu komut icin iznin yok.", NamedTextColor.RED);
            return true;
        }
        if (args.length == 0) {
            msg("Etiket", p, "Kullanim: /etiket <isim>  (renk icin & kullanabilirsin)", NamedTextColor.RED);
            return true;
        }
        String name = String.join(" ", args);
        ItemStack tag = new ItemStack(Material.NAME_TAG);
        ItemMeta meta = tag.getItemMeta();
        meta.displayName(LegacyComponentSerializer.legacyAmpersand().deserialize(name)
                .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
        tag.setItemMeta(meta);
        Map<Integer, ItemStack> left = p.getInventory().addItem(tag);
        left.values().forEach(i -> p.getWorld().dropItemNaturally(p.getLocation(), i));
        msg("Etiket", p, "Isim etiketi verildi: " + name, NamedTextColor.GREEN);
        return true;
    }

    private void openMaterialGui(Player p) {
        Inventory inv = Bukkit.createInventory(new SablonHolder(null), 18,
                Component.text("1/2 - Madeni sec", NamedTextColor.DARK_PURPLE));
        int slot = 0;
        for (Map.Entry<String, Material> e : MATERIALS.entrySet()) {
            inv.setItem(slot++, icon(e.getValue(), e.getKey(), NamedTextColor.YELLOW));
        }
        p.openInventory(inv);
    }

    private void openPatternGui(Player p, String mat) {
        Inventory inv = Bukkit.createInventory(new SablonHolder(mat), 27,
                Component.text("2/2 - Sablonu sec (" + mat + ")", NamedTextColor.DARK_PURPLE));
        int slot = 0;
        for (String pat : PATTERNS) {
            Material icon;
            try {
                icon = Material.valueOf(pat.toUpperCase(Locale.ROOT) + "_ARMOR_TRIM_SMITHING_TEMPLATE");
            } catch (IllegalArgumentException ex) {
                icon = Material.PAPER;
            }
            inv.setItem(slot++, icon(icon, pat, NamedTextColor.AQUA));
        }
        inv.setItem(26, icon(Material.ARROW, "geri", NamedTextColor.RED));
        p.openInventory(inv);
    }

    private ItemStack icon(Material m, String name, NamedTextColor color) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Component.text(name, color).decoration(TextDecoration.ITALIC, false));
        it.setItemMeta(meta);
        return it;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof SablonHolder holder)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() == null || e.getClickedInventory() != e.getView().getTopInventory()) return;
        int slot = e.getSlot();

        if (holder.material == null) {
            List<String> keys = new ArrayList<>(MATERIALS.keySet());
            if (slot < 0 || slot >= keys.size()) return;
            String mat = keys.get(slot);
            Bukkit.getScheduler().runTask(this, () -> openPatternGui(p, mat));
        } else {
            if (slot == 26) {
                Bukkit.getScheduler().runTask(this, () -> openMaterialGui(p));
                return;
            }
            if (slot < 0 || slot >= PATTERNS.size()) return;
            String pat = PATTERNS.get(slot);
            String mat = holder.material;
            Bukkit.getScheduler().runTask(this, () -> {
                p.closeInventory();
                apply(p, mat, pat);
            });
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof SablonHolder) e.setCancelled(true);
    }

    private void apply(Player p, String matRaw, String patRaw) {
        ItemStack item = p.getInventory().getItemInMainHand();
        if (!(item.getItemMeta() instanceof ArmorMeta meta)) {
            msg("Zırh", p, "Elinde bir zirh parcasi tutmalisin!", NamedTextColor.RED);
            return;
        }
        String matKey = normalize(matRaw);
        String patKey = normalize(patRaw);

        TrimMaterial tm = MATERIALS.containsKey(matKey)
                ? Registry.TRIM_MATERIAL.get(NamespacedKey.minecraft(matKey)) : null;
        if (tm == null) {
            msg("Zırh", p, "Gecersiz madde! Secenekler: " + String.join(", ", MATERIALS.keySet()), NamedTextColor.RED);
            return;
        }
        TrimPattern tp = Registry.TRIM_PATTERN.get(NamespacedKey.minecraft(patKey));
        if (tp == null) {
            msg("Zırh", p, "Gecersiz sablon! Secenekler: " + String.join(", ", PATTERNS), NamedTextColor.RED);
            return;
        }

        meta.setTrim(new ArmorTrim(tm, tp));
        item.setItemMeta(meta);
        p.getInventory().setItemInMainHand(item);
        msg("Zırh", p, "Sablon basildi: " + patKey + " (" + matKey + ")", NamedTextColor.GREEN);
    }

    private boolean holdingArmor(Player p) {
        return p.getInventory().getItemInMainHand().getItemMeta() instanceof ArmorMeta;
    }

    private String normalize(String s) {
        return s.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
    }

    private void msg(String tag, Player p, String text, NamedTextColor color) {
        p.sendMessage(Component.text("[" + tag + "] ", NamedTextColor.GOLD)
                .append(Component.text(text, color)));
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) out.addAll(MATERIALS.keySet());
        else if (args.length == 2) out.addAll(PATTERNS);
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(x -> !x.startsWith(last));
        return out;
    }
}
