package com.ansub.tvhome;

import android.view.View;

import java.util.HashMap;
import java.util.Map;

final class InputLights {

    private final Map<String, View> tiles = new HashMap<>();
    private final Map<String, Boolean> plugged = new HashMap<>();
    private final Map<String, Boolean> consoles = new HashMap<>();
    private boolean xboxOn;

    void reset() {
        tiles.clear();
        plugged.clear();
        consoles.clear();
    }

    void add(Inputs.Entry e, View tile) {
        tiles.put(e.id, tile);
        plugged.put(e.id, e.connected);
        consoles.put(e.id, e.console);
        paint(e.id);
    }

    void input(String id, boolean connected) {
        if (!tiles.containsKey(id)) return;
        plugged.put(id, connected);
        paint(id);
    }

    void xbox(boolean on) {
        xboxOn = on;
        for (String id : tiles.keySet()) paint(id);
    }

    private void paint(String id) {
        boolean lit = Boolean.TRUE.equals(plugged.get(id))
                && (!Boolean.TRUE.equals(consoles.get(id)) || xboxOn);
        Inputs.tint(tiles.get(id), lit);
    }
}
