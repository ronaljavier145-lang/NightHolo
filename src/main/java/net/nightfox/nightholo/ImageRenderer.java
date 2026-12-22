package net.nightfox.nightholo;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;

import javax.imageio.ImageIO;
import java.util.Comparator;
import java.util.Iterator;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.Stream;

public final class ImageRenderer {

    public record Result(Component text, Component overlay, int average, int grid, double aspect) {
    }

    private static final int MAX_BYTES = 5_000_000;
    private static final int MAX_JSON = 60_000;

    private final boolean limited = legacyText();

    private final NightHoloPlugin plugin;
    private final Presets presets;
    private final Path images;
    private final Path cache;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public ImageRenderer(NightHoloPlugin plugin, Presets presets) {
        this.plugin = plugin;
        this.presets = presets;
        Path root = plugin.getDataFolder().toPath();
        this.images = root.resolve("images");
        this.cache = root.resolve("cache");
        try {
            Files.createDirectories(images);
            Files.createDirectories(cache);
        } catch (IOException ex) {
            plugin.getLogger().warning("No se pudieron crear las carpetas de imágenes: " + ex.getMessage());
        }
    }

    public void render(String source, Consumer<Result> done) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            Result result = null;
            try {
                BufferedImage img = load(source);
                int grid = presets.grid();
                result = build(img, grid);
                while (limited && grid > 16 && !fits(result)) {
                    grid -= 2;
                    result = build(img, grid);
                }
                if (grid < presets.grid()) {
                    plugin.getLogger().warning("Imagen '" + source + "' reducida a " + grid + "x" + grid
                            + ": esta versión de Minecraft limita el tamaño del texto (desde 1.21.5 no).");
                }
            } catch (Exception ex) {
                plugin.getLogger().warning("Imagen '" + source + "': " + ex.getMessage());
            }
            Result finished = result;
            if (plugin.isEnabled()) {
                Bukkit.getScheduler().runTask(plugin, () -> done.accept(finished));
            }
        });
    }

    private BufferedImage load(String source) throws Exception {
        if (source.matches("(?i)https?://\\S+")) {
            Path file = cache.resolve(HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-1").digest(source.getBytes(StandardCharsets.UTF_8))) + ".png");
            if (Files.isRegularFile(file)) {
                return read(Files.readAllBytes(file));
            }
            BufferedImage img = read(download(source));
            ImageIO.write(img, "png", file.toFile());
            return img;
        }
        Path file = images.resolve(source).normalize();
        if (!file.startsWith(images) || !Files.isRegularFile(file)) {
            throw new IOException("no existe en plugins/NightHolo/images");
        }
        return read(Files.readAllBytes(file));
    }

    private byte[] download(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("User-Agent", "NightHolo")
                .build();
        HttpResponse<InputStream> response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream in = response.body()) {
            if (response.statusCode() != 200) {
                throw new IOException("HTTP " + response.statusCode());
            }
            byte[] data = in.readNBytes(MAX_BYTES + 1);
            if (data.length > MAX_BYTES) {
                throw new IOException("la imagen pesa más de 5 MB");
            }
            return data;
        }
    }

    private BufferedImage read(byte[] data) throws IOException {
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(data));
        if (img == null) {
            throw new IOException("formato de imagen no válido");
        }
        return img;
    }

    private boolean legacyText() {
        String[] v = Bukkit.getMinecraftVersion().split("\\.");
        try {
            int major = Integer.parseInt(v[0]);
            int minor = v.length > 1 ? Integer.parseInt(v[1]) : 0;
            int patch = v.length > 2 ? Integer.parseInt(v[2]) : 0;
            return major == 1 && (minor < 21 || minor == 21 && patch < 5);
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    private boolean fits(Result r) {
        GsonComponentSerializer json = GsonComponentSerializer.gson();
        return json.serialize(r.text()).getBytes(StandardCharsets.UTF_8).length <= MAX_JSON
                && (r.overlay() == null || json.serialize(r.overlay()).getBytes(StandardCharsets.UTF_8).length <= MAX_JSON);
    }

    private Result build(BufferedImage img, int grid) {
        int bg = presets.background();
        String pixel = presets.pixel();
        String fit = presets.fit().toLowerCase(Locale.ROOT);
        int w = img.getWidth();
        int h = img.getHeight();
        int gx = 0;
        int gy = 0;
        int gw = grid;
        int gh = grid;
        int sx = 0;
        int sy = 0;
        int sw = w;
        int sh = h;
        if (fit.equals("cover")) {
            sw = Math.min(w, h);
            sh = sw;
            sx = (w - sw) / 2;
            sy = (h - sh) / 2;
        } else if (fit.equals("contain")) {
            if (w >= h) {
                gh = Math.max(1, Math.round((float) grid * h / w));
                gy = (grid - gh) / 2;
            } else {
                gw = Math.max(1, Math.round((float) grid * w / h));
                gx = (grid - gw) / 2;
            }
        }
        int[][] px = new int[grid][grid];
        for (int y = 0; y < grid; y++) {
            for (int x = 0; x < grid; x++) {
                px[y][x] = bg;
                if (x >= gx && x < gx + gw && y >= gy && y < gy + gh) {
                    px[y][x] = average(img, sx + (x - gx) * sw / gw, sx + Math.max(((x - gx) + 1) * sw / gw, (x - gx) * sw / gw + 1),
                            sy + (y - gy) * sh / gh, sy + Math.max(((y - gy) + 1) * sh / gh, (y - gy) * sh / gh + 1), bg);
                }
            }
        }
        if (presets.enhance()) {
            enhance(px, gx, gy, gw, gh);
        }
        long red = 0;
        long green = 0;
        long blue = 0;
        for (int[] line : px) {
            for (int color : line) {
                red += color >> 16 & 255;
                green += color >> 8 & 255;
                blue += color & 255;
            }
        }
        long total = (long) grid * grid;
        int average = (int) (red / total) << 16 | (int) (green / total) << 8 | (int) (blue / total);
        Component overlay = null;
        if (presets.seamless(grid)) {
            int[][] corners = new int[grid - 1][grid - 1];
            for (int y = 0; y < grid - 1; y++) {
                for (int x = 0; x < grid - 1; x++) {
                    corners[y][x] = mix(px[y][x], px[y][x + 1], px[y + 1][x], px[y + 1][x + 1]);
                }
            }
            overlay = compose(corners, pixel);
        }
        return new Result(compose(px, pixel), overlay, average, grid, 1.0);
    }

    private Component compose(int[][] px, String pixel) {
        List<Component> rows = new ArrayList<>();
        for (int[] line : px) {
            Component row = Component.empty();
            StringBuilder run = new StringBuilder();
            int prev = line[0];
            for (int color : line) {
                if (color != prev) {
                    row = row.append(Component.text(run.toString(), TextColor.color(prev)));
                    run.setLength(0);
                }
                run.append(pixel);
                prev = color;
            }
            rows.add(row.append(Component.text(run.toString(), TextColor.color(prev))));
        }
        return Component.join(JoinConfiguration.newlines(), rows);
    }

    private int mix(int a, int b, int c, int d) {
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            out |= ((a >> shift & 255) + (b >> shift & 255) + (c >> shift & 255) + (d >> shift & 255)) / 4 << shift;
        }
        return out;
    }

    private void enhance(int[][] px, int gx, int gy, int gw, int gh) {
        int[] lum = new int[gw * gh];
        int i = 0;
        for (int y = gy; y < gy + gh; y++) {
            for (int x = gx; x < gx + gw; x++) {
                lum[i++] = (int) luma(px[y][x] >> 16 & 255, px[y][x] >> 8 & 255, px[y][x] & 255);
            }
        }
        Arrays.sort(lum);
        int lo = lum[lum.length * 2 / 100];
        int hi = lum[Math.max(0, lum.length * 98 / 100 - 1)];
        double stretch = 255.0 / (hi - lo);
        if (hi - lo <= 16) {
            lo = 0;
            stretch = 1.0;
        }
        double sat = presets.saturation();
        for (int y = gy; y < gy + gh; y++) {
            for (int x = gx; x < gx + gw; x++) {
                int c = px[y][x];
                double r = ((c >> 16 & 255) - lo) * stretch;
                double g = ((c >> 8 & 255) - lo) * stretch;
                double b = ((c & 255) - lo) * stretch;
                r = lift(r);
                g = lift(g);
                b = lift(b);
                double l = luma(r, g, b);
                px[y][x] = pack(l + (r - l) * sat, l + (g - l) * sat, l + (b - l) * sat);
            }
        }
        double k = presets.sharpen();
        if (k <= 0) {
            return;
        }
        int[][] src = new int[px.length][];
        for (int y = 0; y < px.length; y++) {
            src[y] = px[y].clone();
        }
        for (int y = gy; y < gy + gh; y++) {
            for (int x = gx; x < gx + gw; x++) {
                double r = 0;
                double g = 0;
                double b = 0;
                int n = 0;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int yy = y + dy;
                        int xx = x + dx;
                        if (yy >= gy && yy < gy + gh && xx >= gx && xx < gx + gw) {
                            r += src[yy][xx] >> 16 & 255;
                            g += src[yy][xx] >> 8 & 255;
                            b += src[yy][xx] & 255;
                            n++;
                        }
                    }
                }
                int c = src[y][x];
                px[y][x] = pack((c >> 16 & 255) + k * ((c >> 16 & 255) - r / n),
                        (c >> 8 & 255) + k * ((c >> 8 & 255) - g / n),
                        (c & 255) + k * ((c & 255) - b / n));
            }
        }
    }

    private double lift(double v) {
        return 255 * Math.pow(Math.max(0, Math.min(255, v)) / 255.0, 1.0 / presets.brightness());
    }

    private double luma(double r, double g, double b) {
        return 0.299 * r + 0.587 * g + 0.114 * b;
    }

    private int pack(double r, double g, double b) {
        return clamp(r) << 16 | clamp(g) << 8 | clamp(b);
    }

    private int clamp(double v) {
        return (int) Math.max(0, Math.min(255, Math.round(v)));
    }

    private int average(BufferedImage img, int x0, int x1, int y0, int y1, int bg) {
        long r = 0;
        long g = 0;
        long b = 0;
        int n = 0;
        for (int j = y0; j < y1 && j < img.getHeight(); j++) {
            for (int i = x0; i < x1 && i < img.getWidth(); i++) {
                int p = img.getRGB(i, j);
                int a = p >>> 24;
                r += ((p >> 16 & 255) * a + (bg >> 16 & 255) * (255 - a)) / 255;
                g += ((p >> 8 & 255) * a + (bg >> 8 & 255) * (255 - a)) / 255;
                b += ((p & 255) * a + (bg & 255) * (255 - a)) / 255;
                n++;
            }
        }
        if (n == 0) {
            return bg;
        }
        return (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
    }
}
