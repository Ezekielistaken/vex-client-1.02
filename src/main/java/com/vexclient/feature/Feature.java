package com.vexclient.feature;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One module in a category panel. Left-click toggles, right-click opens its
 * settings + keybind.
 */
public final class Feature {
    public final String name;
    public final String description;
    public final Category category;

    /** false = shown in the list as "SOON" and can't be toggled yet. */
    public boolean implemented = true;
    /** true = only does anything in single-player worlds. */
    public boolean spOnly = false;
    /** Show in the on-screen module list when enabled. */
    public boolean listed = false;

    public boolean enabled = false;
    /** GLFW key code, or -1 for no hotkey. */
    public int key = -1;

    public float anim;       // toggle animation 0..1
    public float hoverAnim;  // hover animation 0..1

    public final List<Setting> settings = new ArrayList<>();

    public Feature(String name, String description, Category category) {
        this.name = name;
        this.description = description;
        this.category = category;
    }

    // ---- fluent builders ----
    public Feature planned() {
        implemented = false;
        return this;
    }

    public Feature sp() {
        spOnly = true;
        return this;
    }

    public Feature on() {
        enabled = true;
        anim = 1f;
        return this;
    }

    public Feature listed() {
        listed = true;
        return this;
    }

    public Feature bool(String n, boolean def) {
        settings.add(Setting.bool(n, def));
        return this;
    }

    public Feature num(String n, double def, double min, double max, double step) {
        settings.add(Setting.num(n, def, min, max, step));
        return this;
    }

    public Feature mode(String n, int def, String... modes) {
        settings.add(Setting.mode(n, def, modes));
        return this;
    }

    public Setting get(String n) {
        for (Setting s : settings) {
            if (s.name.equalsIgnoreCase(n)) {
                return s;
            }
        }
        throw new IllegalArgumentException("No setting " + n + " on " + name);
    }

    public String id() {
        return category.name().toLowerCase(Locale.ROOT) + "." + name.toLowerCase(Locale.ROOT).replace(' ', '_');
    }

    public void toggle() {
        if (implemented) {
            enabled = !enabled;
        }
    }
}
