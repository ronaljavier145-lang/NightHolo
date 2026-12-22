package net.nightfox.nightholo;

import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

public final class Placeholders {

    private Placeholders() {
    }

    public static boolean hasTokens(String text) {
        return text.indexOf('%') >= 0;
    }

    public static String fill(String text, Player player) {
        String out = text
                .replace("%online%", String.valueOf(Bukkit.getOnlinePlayers().size()))
                .replace("%max%", String.valueOf(Bukkit.getMaxPlayers()));
        if (player != null) {
            out = out.replace("%player%", player.getName());
        }
        if (out.indexOf('%') >= 0 && Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            out = PlaceholderAPI.setPlaceholders((OfflinePlayer) player, out);
        }
        return out;
    }
}
