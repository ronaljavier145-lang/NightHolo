package net.nightfox.nightholo;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class HoloManager {

    public static final class Holo {
        final String id;
        String world = "world";
        double x;
        double y;
        double z;
        final List<String> lines = new ArrayList<>();
        final List<String> actions = new ArrayList<>();
        String image = "";
        String permission = "";
        String mode = "";
        boolean ray;
        BoundingBox box;

        Holo(String id) {
            this.id = id;
        }

        Location location() {
            World w = Bukkit.getWorld(world);
            return w == null ? null : new Location(w, x, y, z);
        }

        void place(Location l) {
            world = l.getWorld().getName();
            x = l.getX();
            y = l.getY();
            z = l.getZ();
        }
    }

    private static final double GAP = 0.1;
    private static final double REACH = 4.5;
    private static final int TEXT = 0;
    private static final int IMAGE = 1;
    private static final int HIT = 2;
    private static final int IMAGE2 = 3;

    private final NightHoloPlugin plugin;
    private final Presets presets;
    private final ImageRenderer images;
    private final NamespacedKey key;
    private final File file;
    private final Map<String, Holo> holos = new LinkedHashMap<>();
    private final Map<String, UUID[]> live = new HashMap<>();

    public HoloManager(NightHoloPlugin plugin, Presets presets, ImageRenderer images) {
        this.plugin = plugin;
        this.presets = presets;
        this.images = images;
        this.key = new NamespacedKey(plugin, "id");
        this.file = new File(plugin.getDataFolder(), "holograms.yml");
    }

    public Holo get(String id) {
        return holos.get(id);
    }

    public Collection<Holo> all() {
        return holos.values();
    }

    public List<String> ids() {
        return List.copyOf(holos.keySet());
    }

    public String idOf(Entity entity) {
        return entity.getPersistentDataContainer().get(key, PersistentDataType.STRING);
    }

    public boolean owned(Entity entity) {
        String id = idOf(entity);
        UUID[] uuids = id == null ? null : live.get(id);
        return uuids != null && Arrays.asList(uuids).contains(entity.getUniqueId());
    }

    public void tickText() {
        for (Holo h : holos.values()) {
            UUID[] uuids = live.get(h.id);
            if (uuids == null || uuids[TEXT] == null || h.lines.stream().noneMatch(Placeholders::hasTokens)) {
                continue;
            }
            if (Bukkit.getEntity(uuids[TEXT]) instanceof TextDisplay text && text.isValid()) {
                Component next = Component.join(JoinConfiguration.newlines(),
                        h.lines.stream().map(line -> presets.parse(Placeholders.fill(line, null))).toList());
                if (!next.equals(text.text())) {
                    text.text(next);
                }
            }
        }
    }

    public void loadAll() {
        despawnAll();
        holos.clear();
        if (!file.exists()) {
            plugin.saveResource("holograms.yml", false);
        }
        ConfigurationSection section = YamlConfiguration.loadConfiguration(file).getConfigurationSection("holograms");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                ConfigurationSection c = section.getConfigurationSection(id);
                if (c == null) {
                    continue;
                }
                Holo h = new Holo(id);
                h.world = c.getString("world", "world");
                h.x = c.getDouble("x");
                h.y = c.getDouble("y");
                h.z = c.getDouble("z");
                h.lines.addAll(c.getStringList("lines"));
                h.actions.addAll(c.getStringList("actions"));
                h.image = c.getString("image", "");
                h.permission = c.getString("permission", "");
                h.mode = c.getString("mode", "");
                holos.put(id, h);
            }
        }
        holos.values().forEach(this::apply);
    }

    public void despawnAll() {
        live.clear();
        for (World world : Bukkit.getWorlds()) {
            for (Entity e : world.getEntitiesByClasses(TextDisplay.class, Interaction.class)) {
                if (e.getPersistentDataContainer().has(key, PersistentDataType.STRING)) {
                    e.remove();
                }
            }
        }
    }

    public Holo create(String id, Location location, String preset) {
        Holo h = new Holo(id);
        h.place(location);
        Presets.Template t = presets.template(preset);
        if (t != null) {
            h.lines.addAll(t.lines());
            h.actions.addAll(t.actions());
            h.image = t.image();
        }
        holos.put(id, h);
        commit(h);
        return h;
    }

    public void remove(Holo h) {
        UUID[] uuids = live.remove(h.id);
        if (uuids != null) {
            for (UUID uuid : uuids) {
                Entity e = uuid == null ? null : Bukkit.getEntity(uuid);
                if (e != null) {
                    e.remove();
                }
            }
        }
        holos.remove(h.id);
        save();
    }

    public void move(Holo h, Location location) {
        h.place(location);
        commit(h);
    }

    public boolean setList(Holo h, boolean action, int n, String text) {
        List<String> list = action ? h.actions : h.lines;
        if (n < 1 || n > list.size() + 1) {
            return false;
        }
        if (text.equals("-")) {
            if (n > list.size()) {
                return false;
            }
            list.remove(n - 1);
        } else if (n == list.size() + 1) {
            list.add(text);
        } else {
            list.set(n - 1, text);
        }
        commit(h);
        return true;
    }

    public void setImage(Holo h, String source) {
        h.image = source.equalsIgnoreCase("none") ? "" : source;
        commit(h);
    }

    private void commit(Holo h) {
        save();
        apply(h);
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        ConfigurationSection section = yaml.createSection("holograms");
        for (Holo h : holos.values()) {
            ConfigurationSection c = section.createSection(h.id);
            c.set("world", h.world);
            c.set("x", h.x);
            c.set("y", h.y);
            c.set("z", h.z);
            c.set("lines", h.lines);
            c.set("actions", h.actions);
            c.set("image", h.image);
            c.set("permission", h.permission);
            c.set("mode", h.mode);
        }
        try {
            yaml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("No se pudo guardar holograms.yml: " + ex.getMessage());
        }
    }

    private void apply(Holo h) {
        Location base = h.location();
        if (base == null) {
            return;
        }
        base.getChunk();
        boolean hasImage = !h.image.isEmpty();
        double textHeight = h.lines.size() * presets.lineHeight();
        double size = presets.imageSize();
        double gap = hasImage && textHeight > 0 ? GAP : 0;
        double width = hasImage ? size : 0.5;
        List<Component> comps = h.lines.stream().map(line -> presets.parse(Placeholders.fill(line, null))).toList();
        for (Component c : comps) {
            width = Math.max(width, PlainTextComponentSerializer.plainText().serialize(c).length() * 0.09);
        }

        TextDisplay text = ensure(h, TEXT, TextDisplay.class, base);
        text.text(Component.join(JoinConfiguration.newlines(), comps));
        text.setBillboard(Display.Billboard.CENTER);
        text.setLineWidth(1000);

        if (hasImage) {
            Location top = base.clone().add(0, textHeight + gap, 0);
            TextDisplay pic = ensure(h, IMAGE, TextDisplay.class, top);
            style(pic, 1f, 1f, 0f, 0f);
            images.render(h.image, r -> {
                if (r == null || holos.get(h.id) != h || !pic.isValid() || !top.isChunkLoaded()) {
                    return;
                }
                float rx = (float) (size / (r.grid() * presets.charWidth() * 0.025));
                float ry = (float) (size / (r.grid() * presets.charHeight() * 0.025));
                style(pic, rx, ry, 0f, 0f);
                pic.text(r.text());
                if (r.overlay() == null) {
                    drop(h, IMAGE2);
                    return;
                }
                TextDisplay second = ensure(h, IMAGE2, TextDisplay.class, top);
                style(second, rx, ry, (float) (size / (2.0 * r.grid())), -0.004f);
                second.text(r.overlay());
            });
        } else {
            drop(h, IMAGE);
            drop(h, IMAGE2);
        }

        double boxWidth = width * presets.hitboxWidth();
        double boxHeight = (textHeight + gap + (hasImage ? size : 0)) * presets.hitboxHeight();
        h.ray = presets.hitboxMode(h.mode).equals("ray");
        h.box = new BoundingBox(base.getX() - boxWidth / 2, base.getY(), base.getZ() - boxWidth / 2,
                base.getX() + boxWidth / 2, base.getY() + boxHeight, base.getZ() + boxWidth / 2);
        if (h.ray) {
            drop(h, HIT);
            return;
        }
        Interaction hit = ensure(h, HIT, Interaction.class, base);
        hit.setInteractionWidth((float) boxWidth);
        hit.setInteractionHeight((float) boxHeight);
        hit.setResponsive(true);
    }

    public void refresh(World world, int chunkX, int chunkZ) {
        for (Holo h : holos.values()) {
            if (h.world.equals(world.getName())
                    && Math.floorDiv((int) Math.floor(h.x), 16) == chunkX
                    && Math.floorDiv((int) Math.floor(h.z), 16) == chunkZ) {
                Bukkit.getScheduler().runTask(plugin, () -> apply(h));
            }
        }
    }

    public Holo target(Player player) {
        Location eye = player.getEyeLocation();
        Vector origin = eye.toVector();
        Vector direction = eye.getDirection();
        Holo best = null;
        double nearest = REACH;
        for (Holo h : holos.values()) {
            if (!h.ray || h.box == null || !h.world.equals(player.getWorld().getName())) {
                continue;
            }
            RayTraceResult hit = h.box.rayTrace(origin, direction, nearest);
            if (hit != null) {
                nearest = hit.getHitPosition().distance(origin);
                best = h;
            }
        }
        if (best != null && player.getWorld().rayTraceBlocks(eye, direction, nearest, FluidCollisionMode.NEVER, true) != null) {
            return null;
        }
        return best;
    }

    private void style(TextDisplay display, float sx, float sy, float lift, float depth) {
        display.setBillboard(Display.Billboard.CENTER);
        display.setDefaultBackground(false);
        display.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
        display.setShadowed(false);
        display.setBrightness(new Display.Brightness(15, 15));
        display.setLineWidth(10000);
        display.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(0f, lift, depth), new org.joml.AxisAngle4f(),
                new org.joml.Vector3f(sx, sy, 1f), new org.joml.AxisAngle4f()));
    }

    private <T extends Entity> T ensure(Holo h, int slot, Class<T> type, Location at) {
        UUID[] uuids = live.computeIfAbsent(h.id, k -> new UUID[4]);
        Entity existing = uuids[slot] == null ? null : Bukkit.getEntity(uuids[slot]);
        if (existing != null && existing.isValid()) {
            existing.teleport(at);
            return type.cast(existing);
        }
        T spawned = at.getWorld().spawn(at, type, e -> {
            e.setPersistent(true);
            e.getPersistentDataContainer().set(key, PersistentDataType.STRING, h.id);
        });
        uuids[slot] = spawned.getUniqueId();
        return spawned;
    }

    private void drop(Holo h, int slot) {
        UUID[] uuids = live.get(h.id);
        if (uuids != null && uuids[slot] != null) {
            Entity e = Bukkit.getEntity(uuids[slot]);
            if (e != null) {
                e.remove();
            }
            uuids[slot] = null;
        }
    }
}
