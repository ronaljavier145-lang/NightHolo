package net.nightfox.nightholo;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class Presets {

    public record Template(List<String> lines, List<String> actions, String image) {
    }

    private final NightHoloPlugin plugin;
    private final MiniMessage mm = MiniMessage.miniMessage();
    private final Map<String, Template> templates = new LinkedHashMap<>();
    private YamlConfiguration cfg = new YamlConfiguration();

    public Presets(NightHoloPlugin plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        File file = new File(plugin.getDataFolder(), "presets.yml");
        if (!file.exists()) {
            plugin.saveResource("presets.yml", false);
        }
        cfg = YamlConfiguration.loadConfiguration(file);
        merge(file);
        templates.clear();
        ConfigurationSection section = cfg.getConfigurationSection("presets");
        if (section == null) {
            return;
        }
        for (String name : section.getKeys(false)) {
            templates.put(name, new Template(
                    section.getStringList(name + ".lines"),
                    section.getStringList(name + ".actions"),
                    section.getString(name + ".image", "")));
        }
    }

    private static final int VERSION = 4;

    private void merge(File file) {
        java.io.InputStream in = plugin.getResource("presets.yml");
        if (in == null) {
            return;
        }
        YamlConfiguration def = YamlConfiguration.loadConfiguration(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
        boolean dirty = false;
        int version = cfg.getInt("config-version", 0);
        for (String key : def.getKeys(true)) {
            if (key.startsWith("presets") || def.isConfigurationSection(key) || cfg.contains(key)) {
                continue;
            }
            cfg.set(key, def.get(key));
            dirty = true;
        }
        if (version < VERSION) {
            cfg.set("messages.usage", def.get("messages.usage"));
            ConfigurationSection presets = def.getConfigurationSection("presets");
            if (presets != null) {
                for (String name : presets.getKeys(false)) {
                    if (!cfg.contains("presets." + name)) {
                        cfg.set("presets." + name, presets.get(name));
                    }
                }
            }
            cfg.set("config-version", VERSION);
            dirty = true;
        }
        if (dirty) {
            try {
                cfg.save(file);
            } catch (java.io.IOException ex) {
                plugin.getLogger().warning("No se pudo actualizar presets.yml: " + ex.getMessage());
            }
        }
    }

    public Template template(String name) {
        return templates.get(name);
    }

    public Set<String> names() {
        return templates.keySet();
    }

    public Component parse(String text, TagResolver... extra) {
        return mm.deserialize(text, TagResolver.builder()
                .resolver(Placeholder.parsed("prefix", cfg.getString("prefix", "")))
                .resolver(Placeholder.parsed("pro", " <gold>[PRO]</gold>"))
                .resolvers(extra)
                .build());
    }

    public Component msg(String key, TagResolver... extra) {
        return parse(cfg.getString("messages." + key, key), extra);
    }

    public long cooldown() {
        return (long) (cfg.getDouble("cooldown", 1.2) * 1000);
    }

    public String sound() {
        return cfg.getString("sound.key", "entity.experience_orb.pickup");
    }

    public float volume() {
        return (float) cfg.getDouble("sound.volume", 1.0);
    }

    public float pitch() {
        return (float) cfg.getDouble("sound.pitch", 1.4);
    }

    public double lineHeight() {
        return cfg.getDouble("line-height", 0.25);
    }

    public double imageSize() {
        return cfg.getDouble("image.size", 1.6);
    }

    public int grid() {
        return Math.max(8, Math.min(128, cfg.getInt("image.grid", 96)));
    }

    public int liveInterval() {
        return Math.max(10, cfg.getInt("live.interval", 40));
    }

    public boolean seamless(int grid) {
        String value = cfg.getString("image.seamless", "true");
        return value.equalsIgnoreCase("auto") ? grid <= 64 : Boolean.parseBoolean(value);
    }

    public boolean enhance() {
        return cfg.getBoolean("image.enhance", true);
    }

    public double brightness() {
        return Math.max(0.5, Math.min(2.5, cfg.getDouble("image.brightness", 1.25)));
    }

    public double saturation() {
        return cfg.getDouble("image.saturation", 1.15);
    }

    public double sharpen() {
        return cfg.getDouble("image.sharpen", 0.35);
    }

    public String fit() {
        return cfg.getString("image.fit", "cover");
    }

    public String pixel() {
        return cfg.getString("image.pixel", "█");
    }

    public double charWidth() {
        return cfg.getDouble("image.char-width", 8);
    }

    public String hitboxMode(String override) {
        return (override.isEmpty() ? cfg.getString("hitbox.mode", "ray") : override).toLowerCase(Locale.ROOT);
    }

    public double hitboxWidth() {
        return cfg.getDouble("hitbox.width", 1.0);
    }

    public double hitboxHeight() {
        return cfg.getDouble("hitbox.height", 1.0);
    }

    public double charHeight() {
        return cfg.getDouble("image.char-height", 9);
    }

    public int background() {
        return Integer.parseInt(cfg.getString("image.background", "101010").replace("#", ""), 16);
    }
}
