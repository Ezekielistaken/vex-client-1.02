package com.vexclient.feature;

import java.util.Locale;

/**
 * One customizable option on a module (shown after right-clicking it).
 */
public final class Setting {
    public enum Type { BOOL, NUM, MODE }

    public final String name;
    public final Type type;

    public boolean b;
    public double v;
    public double min;
    public double max;
    public double step;
    public String[] modes;
    public int idx;

    /** 0..1 animation for toggle switches. */
    public float anim;

    private Setting(String name, Type type) {
        this.name = name;
        this.type = type;
    }

    public static Setting bool(String name, boolean def) {
        Setting s = new Setting(name, Type.BOOL);
        s.b = def;
        s.anim = def ? 1f : 0f;
        return s;
    }

    public static Setting num(String name, double def, double min, double max, double step) {
        Setting s = new Setting(name, Type.NUM);
        s.v = def;
        s.min = min;
        s.max = max;
        s.step = step;
        return s;
    }

    public static Setting mode(String name, int def, String... modes) {
        Setting s = new Setting(name, Type.MODE);
        s.modes = modes;
        s.idx = def;
        return s;
    }

    public String key() {
        return name.toLowerCase(Locale.ROOT).replace(' ', '_');
    }

    public double fraction() {
        return max <= min ? 0.0 : (v - min) / (max - min);
    }

    public void setFromFraction(double f) {
        f = Math.max(0.0, Math.min(1.0, f));
        double raw = min + (max - min) * f;
        double snapped = step > 0 ? Math.round(raw / step) * step : raw;
        v = Math.max(min, Math.min(max, Math.round(snapped * 1000.0) / 1000.0));
    }

    public void cycle(int dir) {
        if (modes == null || modes.length == 0) {
            return;
        }
        idx = ((idx + dir) % modes.length + modes.length) % modes.length;
    }

    public String display() {
        switch (type) {
            case NUM:
                return String.format(Locale.ROOT, step >= 1 ? "%.0f" : "%.2f", v);
            case MODE:
                return modes[idx];
            default:
                return b ? "On" : "Off";
        }
    }

    /** Value as saved in the config file. */
    public String serialize() {
        switch (type) {
            case NUM:
                return Double.toString(v);
            case MODE:
                return Integer.toString(idx);
            default:
                return Boolean.toString(b);
        }
    }

    public void deserialize(String s) {
        try {
            switch (type) {
                case NUM:
                    v = Math.max(min, Math.min(max, Double.parseDouble(s)));
                    break;
                case MODE:
                    idx = Math.max(0, Math.min(modes.length - 1, Integer.parseInt(s)));
                    break;
                default:
                    b = Boolean.parseBoolean(s);
                    anim = b ? 1f : 0f;
                    break;
            }
        } catch (NumberFormatException ignored) {
            // keep default
        }
    }
}
