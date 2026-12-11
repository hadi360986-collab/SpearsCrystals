package com.spears.crystals;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import java.util.*;

public final class SpearsCrystals extends JavaPlugin implements Listener, CommandExecutor {
    private NamespacedKey crystalKey;
    private final Set<UUID> spinning = new HashSet<>();
    private int wardenEvents = 0;
    private Location eventLocation;
    private long eventEndsAt = 0L;
    private BukkitRunnable eventTask;

    private static final Map<String, NamedTextColor> COLORS = Map.of(
        "FIRE_CRYSTAL", NamedTextColor.RED, "ICE_CRYSTAL", NamedTextColor.AQUA,
        "SHADOW_CRYSTAL", NamedTextColor.DARK_PURPLE, "LIGHTNING_CRYSTAL", NamedTextColor.YELLOW,
        "WIND_CRYSTAL", NamedTextColor.GREEN, "WARDEN_CRYSTAL", NamedTextColor.DARK_AQUA
    );

    @Override public void onEnable() {
        saveDefaultConfig();
        crystalKey = new NamespacedKey(this, "crystal_type");
        getServer().getPluginManager().registerEvents(this, this);
        for (String cmd : List.of("crystals", "create", "warden")) getCommand(cmd).setExecutor(this);
        getLogger().info("SPEARS Crystals enabled. Mode: " + getConfig().getString("mode"));
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String name = command.getName().toLowerCase(Locale.ROOT);
        if (name.equals("crystals")) {
            if (!sender.hasPermission("spearscrystals.admin")) return deny(sender);
            if (args.length != 1 || !args[0].equalsIgnoreCase("spin")) {
                sender.sendMessage("§cUsage: /crystals spin"); return true;
            }
            List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
            if (players.isEmpty()) { sender.sendMessage("§cNo players are online."); return true; }
            int started = 0;
            for (Player p : players) if (!spinning.contains(p.getUniqueId())) { startSpin(p); started++; }
            sender.sendMessage("§aStarted crystal spins for " + started + " online players.");
            return true;
        }
        if (name.equals("create")) {
            if (!sender.hasPermission("spearscrystals.admin")) return deny(sender);
            if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
            if (args.length != 1 || !args[0].equalsIgnoreCase("WARDEN_CRYSTAL")) {
                sender.sendMessage("§cUsage: /create WARDEN_CRYSTAL"); return true;
            }
            startWardenEvent(p.getLocation());
            return true;
        }
        if (name.equals("warden")) {
            if (args.length == 1 && args[0].equalsIgnoreCase("status")) {
                if (eventEndsAt == 0 || eventLocation == null) {
                    sender.sendMessage("§7No Warden event is currently running."); return true;
                }
                sendStatus(sender); return true;
            }
            if (args.length == 1 && args[0].equalsIgnoreCase("cancel")) {
                if (!sender.hasPermission("spearscrystals.admin")) return deny(sender);
                if (eventTask != null) eventTask.cancel();
                eventTask = null; eventEndsAt = 0; eventLocation = null;
                Bukkit.broadcastMessage("§8[§bWARDEN§8] §cThe Warden Crystal event was cancelled by an admin.");
                return true;
            }
            sender.sendMessage("§cUsage: /warden <status|cancel>"); return true;
        }
        return false;
    }

    private boolean deny(CommandSender s) { s.sendMessage("§cYou do not have permission."); return true; }

    private void startSpin(Player p) {
        spinning.add(p.getUniqueId());
        Inventory gui = Bukkit.createInventory(null, 27, Component.text("CRYSTAL SPIN", NamedTextColor.DARK_AQUA));
        p.openInventory(gui);
        List<String> pool = getConfig().getStringList("crystals.spin-pool");
        if (pool.isEmpty()) pool = List.of("FIRE_CRYSTAL", "ICE_CRYSTAL", "SHADOW_CRYSTAL", "LIGHTNING_CRYSTAL", "WIND_CRYSTAL");
        final List<String> choices = new ArrayList<>(pool);
        final String[] selected = {choices.get(new Random().nextInt(choices.size()))};
        new BukkitRunnable() {
            int ticks = 0;
            @Override public void run() {
                if (!p.isOnline()) { spinning.remove(p.getUniqueId()); cancel(); return; }
                if (ticks < 40) {
                    String preview = choices.get(new Random().nextInt(choices.size()));
                    for (int slot = 0; slot < 27; slot++) gui.setItem(slot, crystalItem(preview));
                    gui.setItem(13, crystalItem(preview));
                    p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.2f + (ticks / 80f));
                    ticks += 2;
                } else {
                    gui.clear();
                    gui.setItem(13, crystalItem(selected[0]));
                    p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
                    Bukkit.getScheduler().runTaskLater(SpearsCrystals.this, () -> {
                        if (p.isOnline()) {
                            p.getInventory().addItem(crystalItem(selected[0])).values().forEach(item ->
                                p.getWorld().dropItemNaturally(p.getLocation(), item));
                            p.sendMessage("§8[§bCRYSTALS§8] §aYou received §f" + pretty(selected[0]) + "§a!");
                            p.closeInventory();
                        }
                        spinning.remove(p.getUniqueId());
                    }, 30L);
                    cancel();
                }
            }
        }.runTaskTimer(this, 0L, 2L);
    }

    @EventHandler public void onInventoryClick(InventoryClickEvent e) {
        if (e.getView().title().equals(Component.text("CRYSTAL SPIN", NamedTextColor.DARK_AQUA))) e.setCancelled(true);
    }

    private ItemStack crystalItem(String type) {
        Material material = switch (type) {
            case "FIRE_CRYSTAL" -> Material.FIRE_CHARGE;
            case "ICE_CRYSTAL" -> Material.PRISMARINE_CRYSTALS;
            case "SHADOW_CRYSTAL" -> Material.AMETHYST_SHARD;
            case "LIGHTNING_CRYSTAL" -> Material.ECHO_SHARD;
            case "WIND_CRYSTAL" -> Material.PHANTOM_MEMBRANE;
            default -> Material.HEART_OF_THE_SEA;
        };
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(pretty(type), COLORS.getOrDefault(type, NamedTextColor.WHITE)));
        meta.lore(List.of(Component.text("SPEARS SMP • Crystal", NamedTextColor.GRAY),
                          Component.text("Right-click to activate (abilities configurable in future update)", NamedTextColor.DARK_GRAY)));
        meta.getPersistentDataContainer().set(crystalKey, PersistentDataType.STRING, type);
        item.setItemMeta(meta);
        return item;
    }

    private String pretty(String id) {
        return id.replace("_", " ").toLowerCase(Locale.ROOT).replaceAll("\\b\\w", m -> m.group().toUpperCase(Locale.ROOT));
    }

    private void startWardenEvent(Location loc) {
        if (eventEndsAt != 0) { loc.getWorld().getPlayers().forEach(p -> p.sendMessage("§cA Warden event is already running.")); return; }
        int max = getConfig().getInt("warden.max-events-per-server", 1);
        if (wardenEvents >= max) { loc.getWorld().getPlayers().forEach(p -> p.sendMessage("§cThis server has reached its Warden event limit.")); return; }
        String mode = getConfig().getString("mode", "TEST");
        int seconds = mode.equalsIgnoreCase("MAIN") ? getConfig().getInt("warden.main-seconds", 600) : getConfig().getInt("warden.test-seconds", 30);
        eventLocation = loc.clone();
        eventEndsAt = System.currentTimeMillis() + seconds * 1000L;
        wardenEvents++;
        Bukkit.broadcastMessage("§8[§bWARDEN§8] §fA Warden Crystal event has begun!");
        Bukkit.broadcastMessage("§bCoordinates: §fX " + loc.getBlockX() + " Y " + loc.getBlockY() + " Z " + loc.getBlockZ() + " §7(" + loc.getWorld().getName() + ")");
        eventTask = new BukkitRunnable() {
            int elapsed = 0;
            @Override public void run() {
                if (eventEndsAt == 0) { cancel(); return; }
                long left = Math.max(0, (eventEndsAt - System.currentTimeMillis()) / 1000L);
                int passed = seconds - (int)left;
                Bukkit.broadcastMessage("§8[§bWARDEN§8] §f" + format(passed) + " elapsed §7| §b" + format(left) + " remaining §7| §fX:" + loc.getBlockX() + " Y:" + loc.getBlockY() + " Z:" + loc.getBlockZ());
                if (left <= 0) {
                    loc.getWorld().dropItemNaturally(loc, crystalItem("WARDEN_CRYSTAL"));
                    loc.getWorld().spawnParticle(Particle.SCULK_SOUL, loc.clone().add(0, 1, 0), 100, 1, 1, 1, 0.05);
                    loc.getWorld().playSound(loc, Sound.ENTITY_WARDEN_SONIC_BOOM, 1f, 0.8f);
                    Bukkit.broadcastMessage("§8[§bWARDEN§8] §aWARDEN CRYSTAL HAS GENERATED! Find it at the announced coordinates.");
                    eventEndsAt = 0; eventLocation = null; cancel();
                }
            }
        };
        eventTask.runTaskTimer(this, 0L, 20L);
    }

    private String format(long seconds) { return String.format("%02d:%02d", seconds / 60, seconds % 60); }
    private void sendStatus(CommandSender s) {
        long left = Math.max(0, (eventEndsAt - System.currentTimeMillis()) / 1000L);
        s.sendMessage("§bWarden event §7| elapsed " + format(Math.max(0, (getEventDuration() - left))) + " | remaining " + format(left));
        s.sendMessage("§bLocation: §f" + eventLocation.getWorld().getName() + " X:" + eventLocation.getBlockX() + " Y:" + eventLocation.getBlockY() + " Z:" + eventLocation.getBlockZ());
    }
    private int getEventDuration() {
        return getConfig().getString("mode", "TEST").equalsIgnoreCase("MAIN")
            ? getConfig().getInt("warden.main-seconds", 600) : getConfig().getInt("warden.test-seconds", 30);
    }
}
