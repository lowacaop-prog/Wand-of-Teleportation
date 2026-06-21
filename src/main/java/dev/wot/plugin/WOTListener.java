package dev.wot.plugin;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import java.util.*;
public class WOTListener implements Listener {
    private static final int MAX_CHARGES = 5;
    private static final int COOLDOWN_SECONDS = 5;
    private static final double MAX_DISTANCE = 12.0;
    private final Map<UUID, Integer> charges = new HashMap<>();
    private final Map<UUID, Boolean> onCooldown = new HashMap<>();
    private final WOTPlugin plugin;
    private final NamespacedKey wotKey;
    private final NamespacedKey durKey;
    public WOTListener(WOTPlugin plugin) {
        this.plugin = plugin;
        this.wotKey = new NamespacedKey(plugin, "wot");
        this.durKey = new NamespacedKey(plugin, "wot_durability");
    }
    @EventHandler
    public void onRightClick(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();
        if (!isWOT(item)) return;
        if (!player.hasPermission("wot.use")) return;
        event.setCancelled(true);
        UUID uuid = player.getUniqueId();
        if (onCooldown.getOrDefault(uuid, false)) {
            player.spigot().sendMessage(net.md_5.bungee.api.ChatMessageType.ACTION_BAR, new net.md_5.bungee.api.chat.TextComponent(ChatColor.RED + "✗ Wand of Teleportation is on cooldown!"));
            return;
        }
        int currentCharges = charges.getOrDefault(uuid, MAX_CHARGES);
        if (currentCharges <= 0) return;
        Location destination = getTeleportLocation(player);
        if (destination == null) {
            player.spigot().sendMessage(net.md_5.bungee.api.ChatMessageType.ACTION_BAR, new net.md_5.bungee.api.chat.TextComponent(ChatColor.RED + "✗ No valid teleport location!"));
            return;
        }
        Location from = player.getLocation();
        destination.setYaw(from.getYaw());
        destination.setPitch(from.getPitch());
        player.teleport(destination);
        player.getWorld().spawnParticle(Particle.PORTAL, from, 30, 0.3, 0.5, 0.3, 0.5);
        player.getWorld().spawnParticle(Particle.PORTAL, destination, 30, 0.3, 0.5, 0.3, 0.5);
        player.getWorld().playSound(destination, Sound.ENTITY_ENDERMAN_TELEPORT, 0.7f, 1.2f);
        // Handle durability
        ItemMeta meta = item.getItemMeta();
        if (meta.getPersistentDataContainer().has(durKey, PersistentDataType.INTEGER)) {
            int remaining = meta.getPersistentDataContainer().get(durKey, PersistentDataType.INTEGER);
            remaining--;
            if (remaining <= 0) {
                // Break the wand
                player.getInventory().setItemInMainHand(null);
                player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 1f, 1f);
                player.spigot().sendMessage(net.md_5.bungee.api.ChatMessageType.ACTION_BAR, new net.md_5.bungee.api.chat.TextComponent(ChatColor.RED + "✗ Your Wand of Teleportation broke!"));
                charges.remove(uuid);
                onCooldown.remove(uuid);
                return;
            }
            // Update durability in lore
            meta.getPersistentDataContainer().set(durKey, PersistentDataType.INTEGER, remaining);
            List<String> lore = meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
            // Find max durability from lore (stored as "Uses: X / MAX")
            int maxDur = remaining;
            for (String line : lore) {
                String stripped = ChatColor.stripColor(line);
                if (stripped.startsWith("Uses:")) {
                    try { maxDur = Integer.parseInt(stripped.split("/ ")[1].trim()); } catch (Exception ignored) {}
                }
            }
            lore.removeIf(line -> ChatColor.stripColor(line).startsWith("Uses:"));
            lore.add(2, ChatColor.YELLOW + "Uses: " + remaining + " / " + maxDur);
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        int newCharges = currentCharges - 1;
        charges.put(uuid, newCharges);
        if (newCharges <= 0) {
            onCooldown.put(uuid, true);
            startCooldownBar(player);
        } else {
            showChargeBar(player, newCharges);
        }
    }
    private Location getTeleportLocation(Player player) {
        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection().normalize();
        RayTraceResult result = player.getWorld().rayTraceBlocks(eye, direction, MAX_DISTANCE);
        Location destination;
        if (result != null && result.getHitBlock() != null) {
            Block hitBlock = result.getHitBlock();
            destination = hitBlock.getLocation().clone();
            if (result.getHitBlockFace() != null) destination = destination.add(result.getHitBlockFace().getDirection());
        } else {
            destination = eye.clone().add(direction.multiply(MAX_DISTANCE));
        }
        return findSafeLocation(destination);
    }
    private Location findSafeLocation(Location loc) {
        Location safe = loc.clone();
        safe.setX(Math.floor(safe.getX()) + 0.5);
        safe.setZ(Math.floor(safe.getZ()) + 0.5);
        safe.setY(Math.floor(safe.getY()));
        Block feet = safe.getBlock();
        Block head = safe.clone().add(0, 1, 0).getBlock();
        if (!feet.getType().isSolid() && !head.getType().isSolid()) return safe;
        Location up = safe.clone().add(0, 1, 0);
        if (!up.getBlock().getType().isSolid() && !up.clone().add(0,1,0).getBlock().getType().isSolid()) return up;
        return safe;
    }
    private void showChargeBar(Player player, int remaining) {
        player.spigot().sendMessage(net.md_5.bungee.api.ChatMessageType.ACTION_BAR, new net.md_5.bungee.api.chat.TextComponent(buildChargeBar(remaining)));
    }
    private void startCooldownBar(Player player) {
        UUID uuid = player.getUniqueId();
        new BukkitRunnable() {
            int secondsLeft = COOLDOWN_SECONDS;
            @Override
            public void run() {
                if (!player.isOnline()) { onCooldown.remove(uuid); charges.remove(uuid); cancel(); return; }
                if (secondsLeft <= 0) {
                    onCooldown.remove(uuid);
                    charges.put(uuid, MAX_CHARGES);
                    player.spigot().sendMessage(net.md_5.bungee.api.ChatMessageType.ACTION_BAR, new net.md_5.bungee.api.chat.TextComponent(ChatColor.DARK_PURPLE + "✔ Recharged! " + buildChargeBar(MAX_CHARGES)));
                    cancel();
                    return;
                }
                double progress = (double)(COOLDOWN_SECONDS - secondsLeft) / COOLDOWN_SECONDS;
                int filled = (int)(progress * 10);
                StringBuilder bar = new StringBuilder(ChatColor.RED + "Cooldown: " + secondsLeft + "s [");
                for (int i = 0; i < 10; i++) bar.append(i < filled ? ChatColor.DARK_PURPLE + "█" : ChatColor.GRAY + "█");
                bar.append(ChatColor.RED + "]");
                player.spigot().sendMessage(net.md_5.bungee.api.ChatMessageType.ACTION_BAR, new net.md_5.bungee.api.chat.TextComponent(bar.toString()));
                secondsLeft--;
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }
    private String buildChargeBar(int remaining) {
        StringBuilder bar = new StringBuilder(ChatColor.DARK_PURPLE + "Charges: ");
        for (int i = 0; i < MAX_CHARGES; i++) bar.append(i < remaining ? ChatColor.DARK_PURPLE + "⬡ " : ChatColor.GRAY + "⬡ ");
        return bar.toString().trim();
    }
    private boolean isWOT(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(wotKey, PersistentDataType.BYTE);
    }
}
