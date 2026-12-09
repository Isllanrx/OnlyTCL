package com.ansub.tvhome;

import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class Wallpapers {

    private static final String[] STILL_NAMES = {"Everest", "Golden lake", "Mountains", "Dusk", "Midnight", "Plum", "Forest",
            "Graphite", "Ocean", "Ember", "Sunset", "Lagoon", "Aurora", "Coral", "Iris", "Meadow", "Gold"};
    private static final int[][] STILL_DOTS = {
        Backdrop.DOTS[0], Backdrop.DOTS[1], MountainDrawable.PALETTE,
        {0xFF15100F, 0xFF0A0809, 0xFF050405, 0x36FF8048, 0x2EAA3C8C},
        {0xFF0E1220, 0xFF080A13, 0xFF040509, 0x384A6CFF, 0x2E5A3CC8},
        {0xFF170E19, 0xFF0C070D, 0xFF050306, 0x38C050B4, 0x2E6440D2},
        {0xFF0C150F, 0xFF070C09, 0xFF030604, 0x3050B478, 0x28289682},
        {0xFF151617, 0xFF0B0C0D, 0xFF050506, 0x1CFFFFFF, 0x16A0B4C8},
        {0xFF0A1517, 0xFF060C0E, 0xFF030607, 0x3426B4C8, 0x2E2A64C0},
        {0xFF190D08, 0xFF0D0605, 0xFF060303, 0x40FF5A24, 0x32C8283C},
        {0xFF8C3A5E, 0xFF5E2348, 0xFF22101E, 0xA0FF8A4C, 0x80E0457A},
        {0xFF14588E, 0xFF15366E, 0xFF0A1632, 0x9030C8E0, 0x807A4CE0},
        {0xFF0F4048, 0xFF0F2E3A, 0xFF08141C, 0x9038E0A0, 0x90A050F0},
        {0xFFC0604E, 0xFF8A3456, 0xFF2E1230, 0x90FFB070, 0x70E04090},
        {0xFF5A3CAE, 0xFF3A2A84, 0xFF16123A, 0x90C080FF, 0x804A7CFF},
        {0xFF2E6E4C, 0xFF1C4A40, 0xFF0A201E, 0x90A8E070, 0x6030A8A8},
        {0xFFB07624, 0xFF86401E, 0xFF2A1410, 0x90FFD060, 0x70FF5040},
    };
    private static final String PREFS = "config";
    private static final String DEFAULT = "Everest";

    private final MainActivity activity;
    private final LiveBackdrop live;
    private final List<String> names = new ArrayList<>();
    private final List<int[]> dots = new ArrayList<>();

    Wallpapers(MainActivity activity, LiveBackdrop live) {
        this.activity = activity;
        this.live = live;
        names.addAll(Arrays.asList(LiveBackdrop.NAMES));
        names.addAll(Arrays.asList(STILL_NAMES));
        dots.addAll(Arrays.asList(LiveBackdrop.DOTS));
        dots.addAll(Arrays.asList(STILL_DOTS));
    }

    int saved() {
        String name = activity.getSharedPreferences(PREFS, 0).getString("background", DEFAULT);
        int i = names.indexOf(name);
        return i >= 0 ? i : names.indexOf(DEFAULT);
    }

    void show(int i) {
        int lives = LiveBackdrop.NAMES.length;
        if (i < lives) {
            Backdrop.cancel();
            live.play(i);
            return;
        }
        live.stop();
        int still = i - lives, photos = Backdrop.PHOTOS.length;
        if (still < photos) Backdrop.show(activity, still);
        else {
            Backdrop.cancel();
            activity.getWindow().setBackgroundDrawable(still == photos ? new MountainDrawable() : gradient(STILL_DOTS[still]));
        }
    }

    void choose() {
        final int size = activity.px(40);
        activity.panel(Strings.t("Wallpaper"), names, pos -> {
            int[] c = dots.get(pos);
            GradientDrawable dot = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[] {glow(c[3], c[0]), c[1], glow(c[4], c[0])});
            dot.setShape(GradientDrawable.OVAL);
            dot.setStroke(Math.max(1, activity.px(2)), 0x26FFFFFF);
            dot.setSize(size, size);
            return dot;
        }, size, saved(), this::show, which -> {
            activity.getSharedPreferences(PREFS, 0).edit().putString("background", names.get(which)).apply();
            show(which);
        });
    }

    private Drawable gradient(int[] c) {
        GradientDrawable base = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {c[0], c[1], c[2]});
        GradientDrawable top = radial(c[3], 0.08f, -0.12f, activity.px(1250));
        GradientDrawable bottom = radial(c[4], 1.0f, 1.1f, activity.px(1000));
        for (GradientDrawable g : new GradientDrawable[] {base, top, bottom}) g.setDither(true);
        return new LayerDrawable(new Drawable[] {base, top, bottom});
    }

    private static int glow(int glow, int base) {
        float a = Math.min(1f, 3 * (glow >>> 24) / 255f);
        int r = Math.round(Color.red(base) + (Color.red(glow) - Color.red(base)) * a);
        int g = Math.round(Color.green(base) + (Color.green(glow) - Color.green(base)) * a);
        int b = Math.round(Color.blue(base) + (Color.blue(glow) - Color.blue(base)) * a);
        return Color.rgb(r, g, b);
    }

    private static GradientDrawable radial(int color, float cx, float cy, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        g.setColors(new int[] {color, color & 0x00FFFFFF});
        g.setGradientCenter(cx, cy);
        g.setGradientRadius(r);
        return g;
    }
}
