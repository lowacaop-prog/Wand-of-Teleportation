package dev.wot.plugin;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import java.util.ArrayList;
import java.util.List;
public class WOTCommand implements CommandExecutor {
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) { sender.sendMessage(ChatColor.RED + "Only players can use this."); return true; }
        if (!player.hasPermission("wot.give")) { player.sendMessage(ChatColor.RED + "No permission."); return true; }
        int durability = -1; // -1 = infinite
        if (args.length > 0) {
            try {
                durability = Integer.parseInt(args[0]);
                if (durability < 1) { player.sendMessage(ChatColor.RED + "Durability must be at least 1."); return true; }
            } catch (NumberFormatException e) {
                player.sendMessage(ChatColor.RED + "Usage: /wot [durability]");
                return true;
            }
        }
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        ItemMeta meta = sword.getItemMeta();
        NamespacedKey wotKey = new NamespacedKey(WOTPlugin.getInstance(), "wot");
        NamespacedKey durKey = new NamespacedKey(WOTPlugin.getInstance(), "wot_durability");
        meta.getPersistentDataContainer().set(wotKey, PersistentDataType.BYTE, (byte) 1);
        if (durability > 0) {
            meta.getPersistentDataContainer().set(durKey, PersistentDataType.INTEGER, durability);
        }
        meta.setDisplayName(ChatColor.DARK_PURPLE + "Wand of Teleportation");
        List<String> lore = new ArrayList<>();
        lore.add(ChatColor.GRAY + "Right-click to blink 12 blocks forward");
        lore.add(ChatColor.GRAY + "5 charges • 5s cooldown");
        if (durability > 0) {
            lore.add(ChatColor.YELLOW + "Uses: " + durability + " / " + durability);
        } else {
            lore.add(ChatColor.GREEN + "Durability: Infinite");
        }
        meta.setLore(lore);
        meta.addEnchant(Enchantment.DAMAGE_ALL, 5, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        sword.setItemMeta(meta);
        player.getInventory().addItem(sword);
        if (durability > 0) {
            player.sendMessage(ChatColor.DARK_PURPLE + "✔ You received a Wand of Teleportation with " + ChatColor.YELLOW + durability + " uses" + ChatColor.DARK_PURPLE + "!");
        } else {
            player.sendMessage(ChatColor.DARK_PURPLE + "✔ You received an infinite Wand of Teleportation!");
        }
        return true;
    }
}
