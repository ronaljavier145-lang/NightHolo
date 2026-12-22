package net.nightfox.nightholo;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class ClickListener implements Listener {

    private final NightHoloPlugin plugin;
    private final HoloManager manager;
    private final Presets presets;
    private final Map<UUID, Long> last = new HashMap<>();

    public ClickListener(NightHoloPlugin plugin, HoloManager manager, Presets presets) {
        this.plugin = plugin;
        this.manager = manager;
        this.presets = presets;
    }

    @EventHandler
    public void onInteract(PlayerInteractEntityEvent e) {
        if (e instanceof PlayerInteractAtEntityEvent || e.getHand() != EquipmentSlot.HAND) {
            return;
        }
        click(e.getPlayer(), e.getRightClicked());
    }

    @EventHandler
    public void onAttack(PrePlayerAttackEntityEvent e) {
        click(e.getPlayer(), e.getAttacked());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        last.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        for (Entity entity : e.getEntities()) {
            if (manager.idOf(entity) != null && !manager.owned(entity)) {
                Bukkit.getScheduler().runTask(plugin, entity::remove);
            }
        }
        manager.refresh(e.getWorld(), e.getChunk().getX(), e.getChunk().getZ());
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() == Action.PHYSICAL || e.getHand() != EquipmentSlot.HAND) {
            return;
        }
        HoloManager.Holo holo = manager.target(e.getPlayer());
        if (holo != null) {
            e.setCancelled(true);
            fire(e.getPlayer(), holo);
        }
    }

    private void click(Player player, Entity entity) {
        if (!(entity instanceof Interaction)) {
            return;
        }
        String id = manager.idOf(entity);
        HoloManager.Holo holo = id == null ? null : manager.get(id);
        if (holo != null) {
            fire(player, holo);
        }
    }

    private void fire(Player player, HoloManager.Holo holo) {
        long now = System.currentTimeMillis();
        Long before = last.get(player.getUniqueId());
        if (before != null && now - before < presets.cooldown()) {
            return;
        }
        last.put(player.getUniqueId(), now);
        if (!holo.permission.isEmpty() && !player.hasPermission(holo.permission)) {
            player.sendMessage(presets.msg("no-permission"));
            return;
        }
        player.playSound(player.getLocation(), presets.sound(), presets.volume(), presets.pitch());
        player.sendActionBar(presets.msg("clicked", Placeholder.unparsed("id", holo.id)));
        holo.actions.forEach(action -> run(player, action));
    }

    private String command(String arg, Player player) {
        String cmd = Placeholders.fill(arg.replace("{player}", player.getName()), player).trim();
        return cmd.startsWith("/") ? cmd.substring(1) : cmd;
    }

    private void sound(Player player, String arg) {
        String[] p = arg.split("[\\s,]+");
        try {
            float volume = p.length > 1 ? Float.parseFloat(p[1]) : 1f;
            float pitch = p.length > 2 ? Float.parseFloat(p[2]) : 1f;
            player.playSound(player.getLocation(), p[0].toLowerCase(Locale.ROOT), volume, pitch);
        } catch (NumberFormatException ex) {
            plugin.getLogger().warning("Acción SOUND inválida: " + arg);
        }
    }

    private void teleport(Player player, String arg) {
        String[] p = arg.split("\\s+");
        World world = p.length >= 4 ? Bukkit.getWorld(p[0]) : null;
        if (world == null) {
            plugin.getLogger().warning("Acción TELEPORT inválida (usa: mundo x y z [yaw pitch]): " + arg);
            return;
        }
        try {
            float yaw = p.length > 5 ? Float.parseFloat(p[4]) : player.getLocation().getYaw();
            float pitch = p.length > 5 ? Float.parseFloat(p[5]) : player.getLocation().getPitch();
            player.teleportAsync(new Location(world, Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]), yaw, pitch));
        } catch (NumberFormatException ex) {
            plugin.getLogger().warning("Acción TELEPORT inválida (usa: mundo x y z [yaw pitch]): " + arg);
        }
    }

    private void run(Player player, String action) {
        int end = action.indexOf(']');
        if (!action.startsWith("[") || end < 0) {
            return;
        }
        String type = action.substring(1, end).toUpperCase(Locale.ROOT);
        String arg = action.substring(end + 1).trim();
        switch (type) {
            case "MESSAGE" -> player.sendMessage(presets.parse(Placeholders.fill(arg, player), Placeholder.unparsed("player", player.getName())));
            case "COMMAND" -> {
                String cmd = command(arg, player);
                if (!cmd.isEmpty()) {
                    player.performCommand(cmd);
                }
            }
            case "CONSOLE" -> {
                String cmd = command(arg, player);
                if (!cmd.isEmpty()) {
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
                }
            }
            case "SOUND" -> sound(player, arg);
            case "TELEPORT" -> teleport(player, arg);
            case "URL" -> {
                if (arg.matches("(?i)https?://\\S+")) {
                    player.sendMessage(presets.msg("url", Placeholder.unparsed("url", arg))
                            .clickEvent(ClickEvent.openUrl(arg)));
                }
            }
            case "DELUXEMENU" -> {
                if (arg.matches("[\\w.-]+")) {
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "dm open " + arg + " " + player.getName());
                }
            }
            default -> plugin.getLogger().warning("Acción desconocida: " + action);
        }
    }
}
