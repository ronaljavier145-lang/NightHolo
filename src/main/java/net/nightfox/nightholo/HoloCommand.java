package net.nightfox.nightholo;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class HoloCommand implements TabExecutor {

    private static final List<String> SUBS = List.of("create", "remove", "move", "setline", "setaction", "setimage", "reload", "list");

    private final NightHoloPlugin plugin;
    private final HoloManager manager;
    private final Presets presets;

    public HoloCommand(NightHoloPlugin plugin, HoloManager manager, Presets presets) {
        this.plugin = plugin;
        this.manager = manager;
        this.presets = presets;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (List.of("pack", "cooldown", "personal", "item").contains(sub)) {
            sender.sendMessage(presets.msg("pro-only"));
            return true;
        }
        switch (sub) {
            case "reload" -> {
                presets.load();
                manager.loadAll();
                sender.sendMessage(presets.msg("reloaded", Placeholder.unparsed("count", String.valueOf(manager.all().size()))));
            }
            case "list" -> list(sender);
            case "create" -> create(sender, args);
            case "remove", "move", "setline", "setaction", "setimage" -> edit(sender, sub, args);
            default -> sender.sendMessage(presets.msg("usage"));
        }
        return true;
    }

    private void list(CommandSender sender) {
        sender.sendMessage(presets.msg("list-header", Placeholder.unparsed("count", String.valueOf(manager.all().size()))));
        for (HoloManager.Holo h : manager.all()) {
            sender.sendMessage(presets.msg("list-entry",
                    Placeholder.unparsed("id", h.id),
                    Placeholder.unparsed("world", h.world),
                    Placeholder.unparsed("x", String.valueOf(Math.round(h.x))),
                    Placeholder.unparsed("y", String.valueOf(Math.round(h.y))),
                    Placeholder.unparsed("z", String.valueOf(Math.round(h.z)))));
        }
    }

    private void create(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(presets.msg("players-only"));
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(presets.msg("usage"));
            return;
        }
        String id = args[1].toLowerCase(Locale.ROOT);
        if (!id.matches("[a-z0-9_-]{1,32}")) {
            sender.sendMessage(presets.msg("bad-id"));
            return;
        }
        if (manager.get(id) != null) {
            sender.sendMessage(presets.msg("exists", Placeholder.unparsed("id", id)));
            return;
        }
        String preset = args.length > 2 ? args[2] : "default";
        if (presets.template(preset) == null) {
            sender.sendMessage(presets.msg("bad-preset"));
            return;
        }
        manager.create(id, player.getLocation(), preset);
        sender.sendMessage(presets.msg("created", Placeholder.unparsed("id", id)));
    }

    private void edit(CommandSender sender, String sub, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(presets.msg("usage"));
            return;
        }
        HoloManager.Holo h = manager.get(args[1].toLowerCase(Locale.ROOT));
        if (h == null) {
            sender.sendMessage(presets.msg("not-found", Placeholder.unparsed("id", args[1])));
            return;
        }
        var id = Placeholder.unparsed("id", h.id);
        switch (sub) {
            case "remove" -> {
                manager.remove(h);
                sender.sendMessage(presets.msg("removed", id));
            }
            case "move" -> {
                if (sender instanceof Player player) {
                    manager.move(h, player.getLocation());
                    sender.sendMessage(presets.msg("moved", id));
                } else {
                    sender.sendMessage(presets.msg("players-only"));
                }
            }
            case "setline", "setaction" -> {
                if (args.length < 4) {
                    sender.sendMessage(presets.msg("usage"));
                    return;
                }
                boolean action = sub.equals("setaction");
                int n = args[2].matches("\\d{1,3}") ? Integer.parseInt(args[2]) : -1;
                String text = String.join(" ", Arrays.copyOfRange(args, 3, args.length));
                boolean ok = manager.setList(h, action, n, text);
                sender.sendMessage(presets.msg(ok ? (action ? "action-set" : "line-set") : "bad-index", id));
            }
            default -> {
                if (args.length < 3) {
                    sender.sendMessage(presets.msg("usage"));
                    return;
                }
                manager.setImage(h, args[2]);
                sender.sendMessage(presets.msg("image-set", id));
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        String sub = args[0].toLowerCase(Locale.ROOT);
        List<String> options = new ArrayList<>();
        if (args.length == 1) {
            options.addAll(SUBS);
        } else if (args.length == 2 && !sub.equals("create") && !sub.equals("reload") && !sub.equals("list")) {
            options.addAll(manager.ids());
        } else if (args.length == 3) {
            switch (sub) {
                case "create" -> options.addAll(presets.names());
                case "setimage" -> {
                    options.add("none");
                    String[] files = new File(plugin.getDataFolder(), "images").list();
                    if (files != null) {
                        options.addAll(Arrays.asList(files));
                    }
                }
                case "setline", "setaction" -> {
                    HoloManager.Holo h = manager.get(args[1].toLowerCase(Locale.ROOT));
                    int size = h == null ? 0 : (sub.equals("setline") ? h.lines.size() : h.actions.size());
                    for (int i = 1; i <= size + 1 && h != null; i++) {
                        options.add(String.valueOf(i));
                    }
                }
                default -> {
                }
            }
        } else if (args.length == 4 && sub.equals("setaction")) {
            options.addAll(List.of("[MESSAGE]", "[URL]", "[DELUXEMENU]", "[COMMAND]", "[CONSOLE]", "[SOUND]", "[TELEPORT]"));
        }
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }
}
