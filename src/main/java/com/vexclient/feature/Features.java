package com.vexclient.feature;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Every module lives here.
 *
 * - Real modules are created with new Feature(...) and have working code (see VexClient.java).
 * - "planned" modules show up in the menu as SOON until they get built.
 * - Anything marked .sp() only works in single-player worlds.
 */
public final class Features {
    private static final Logger LOG = LoggerFactory.getLogger("vexclient");

    // NOTE: ALL must be declared before any feature below.
    public static final List<Feature> ALL = new ArrayList<>();

    // ---- HUD ----
    public static final Feature WATERMARK = add(new Feature("Watermark", "VEX Client logo in the corner", Category.HUD).on());
    public static final Feature FPS = add(new Feature("FPS Counter", "Shows your FPS under the logo", Category.HUD).on());
    public static final Feature COORDS = add(new Feature("Coordinates", "Shows your XYZ position", Category.HUD));
    public static final Feature MODULE_LIST = add(new Feature("Module List", "Lists enabled modules on the right", Category.HUD).on());

    // ---- Movement (single-player) ----
    public static final Feature AUTO_SPRINT = add(new Feature("Auto Sprint", "Sprint automatically while moving forward", Category.MOVEMENT).listed());
    public static final Feature FLY = add(new Feature("Fly", "Fly freely. Jump = up, Sneak = down. Single-player only.", Category.MOVEMENT)
            .sp().listed().num("Speed", 0.6, 0.1, 2.0, 0.05));
    public static final Feature SPEED = add(new Feature("Speed", "Move faster on the ground and in the air. Single-player only.", Category.MOVEMENT)
            .sp().listed().num("Multiplier", 1.5, 1.0, 3.0, 0.1));
    public static final Feature AUTO_WALK = add(new Feature("Auto Walk", "Keeps you walking forward", Category.MOVEMENT).listed());

    // ---- Visuals ----
    public static final Feature FULLBRIGHT = add(new Feature("Fullbright", "See clearly in the dark", Category.VISUALS).listed());

    // ---- Settings (the menu itself) ----
    public static final Feature DANCER = add(new Feature("Floss Dancer", "Your skin flossing in the menu", Category.SETTINGS)
            .on().num("Speed", 1.0, 0.5, 2.0, 0.1));
    public static final Feature HOVER_ZOOM = add(new Feature("Hover Zoom", "Bubbles grow when you hover them", Category.SETTINGS)
            .on().num("Scale", 1.22, 1.05, 1.45, 0.01));
    public static final Feature SPARKLES = add(new Feature("Menu Sparkles", "Twinkling stars behind the menu", Category.SETTINGS).on());
    public static final Feature PARALLAX = add(new Feature("Menu Parallax", "Menu drifts slightly with your mouse", Category.SETTINGS).on());
    public static final Feature FLOAT = add(new Feature("Menu Float", "Bubbles gently float", Category.SETTINGS).on());

    static {
        // ---- Client ----
        planned(Category.CLIENT, "Themes", "Menu Scene", "Click GUI", "Color Sync", "Main Menu",
                "Creamy Keys", "Animated Typing", "Media Hider", "Spotify Player", "FPS Booster",
                "Hotkeys", "Coord Snapper", "Custom Inventory", "Simple GUI");

        // ---- HUD ----
        planned(Category.HUD, "Inventory HUD", "Target HUD");

        // ---- Combat (will be single-player only) ----
        planned(Category.COMBAT, "Anti Trap", "Auto Totem", "Auto Inv Totem", "Anchor Macro", "Auto Crystal",
                "Auto Hit Crystal", "Auto Double Hand", "Aim Assist", "Trigger Bot", "Hitbox", "Auto Clicker",
                "Shield Breaker", "Auto Jump Reset", "Auto Eat", "Auto Firework", "Auto Respawn", "Fast Use",
                "Key Pearl");

        // ---- Visuals ----
        planned(Category.VISUALS, "Custom Crosshair", "Motion Blur", "Sky", "Clear View", "Capes",
                "Glass", "Freelook", "Freecam", "Zoom", "Weather Notifier", "Swing Animations", "Hand Aura",
                "Trails", "Aura", "Hit Effects", "Fireflies", "Rain Splashes", "Pets", "Unshaded Blocks",
                "Realistic Water", "Aspect", "Custom Glint", "Armor Trim Hider", "Block Overlay", "Custom Models",
                "CsPickaxe", "Custom Accessories", "Skin Change", "Name Tags", "Target HUD", "Custom Totems",
                "Step Tiles", "Jump Circles", "Water Color", "Jelly Blocks");

        // ---- Base Finding (finding things in YOUR world) ----
        planned(Category.BASE_FINDING, "Light Finder", "Block ESP", "Storage ESP", "Block Notifier",
                "BlockEntity ESP", "Light Debug", "Spawner Beam", "Tracers", "Render Distance Toggle");

        // ---- World ----
        planned(Category.WORLD, "Auto Tool", "Auto Mine", "Auto Eat", "Auto Respawn");

        // ---- Movement (more to come) ----
        planned(Category.MOVEMENT, "Boatfly", "Jesus", "Spider", "Elytra Fly", "Elytra Swap", "Boat Noclip",
                "Entity Control", "Entity Speed", "Auto Jump", "Click TP", "Sneak", "No Jump Delay",
                "Trident Boost", "No Fall", "Speed Mine");
    }

    /** Servers (host names) where single-player-only modules are allowed to run. Edit in config/vexclient.properties. */
    public static final List<String> ALLOWED_SERVERS = new ArrayList<>(List.of("localhost", "127.0.0.1"));

    private Features() {
    }

    /** True if the address (host or host:port) is on your allowed-servers list. */
    public static boolean isAllowedServer(String address) {
        if (address == null) {
            return false;
        }
        String host = address.trim().toLowerCase(java.util.Locale.ROOT);
        int colon = host.lastIndexOf(':');
        if (colon > 0 && host.indexOf(':') == colon) {
            host = host.substring(0, colon);
        }
        for (String a : ALLOWED_SERVERS) {
            if (a.equals(host)) {
                return true;
            }
        }
        return false;
    }

    private static Feature add(Feature f) {
        ALL.add(f);
        return f;
    }

    private static void planned(Category c, String... names) {
        for (String n : names) {
            add(new Feature(n, "Coming soon", c).planned());
        }
    }

    public static List<Feature> of(Category category) {
        List<Feature> out = new ArrayList<>();
        for (Feature f : ALL) {
            if (f.category == category) {
                out.add(f);
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- config

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("vexclient.properties");
    }

    public static void load() {
        Path p = path();
        if (!Files.exists(p)) {
            return;
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(p)) {
            props.load(in);
        } catch (IOException e) {
            LOG.warn("Could not read VEX config", e);
            return;
        }
        String servers = props.getProperty("allowed_servers");
        if (servers != null) {
            ALLOWED_SERVERS.clear();
            for (String part : servers.split(",")) {
                String t = part.trim().toLowerCase(java.util.Locale.ROOT);
                if (!t.isEmpty()) {
                    ALLOWED_SERVERS.add(t);
                }
            }
        }
        for (Feature f : ALL) {
            if (!f.implemented) {
                continue;
            }
            String v = props.getProperty(f.id());
            if (v != null) {
                f.enabled = Boolean.parseBoolean(v);
                f.anim = f.enabled ? 1f : 0f;
            }
            String k = props.getProperty(f.id() + ".key");
            if (k != null) {
                try {
                    f.key = Integer.parseInt(k);
                } catch (NumberFormatException ignored) {
                    // keep default
                }
            }
            for (Setting s : f.settings) {
                String sv = props.getProperty(f.id() + ".s." + s.key());
                if (sv != null) {
                    s.deserialize(sv);
                }
            }
        }
    }

    public static void save() {
        Properties props = new Properties();
        props.setProperty("allowed_servers", String.join(",", ALLOWED_SERVERS));
        for (Feature f : ALL) {
            if (!f.implemented) {
                continue;
            }
            props.setProperty(f.id(), Boolean.toString(f.enabled));
            props.setProperty(f.id() + ".key", Integer.toString(f.key));
            for (Setting s : f.settings) {
                props.setProperty(f.id() + ".s." + s.key(), s.serialize());
            }
        }
        try (OutputStream out = Files.newOutputStream(path())) {
            props.store(out, "VEX Client settings");
        } catch (IOException e) {
            LOG.warn("Could not save VEX config", e);
        }
    }
}
