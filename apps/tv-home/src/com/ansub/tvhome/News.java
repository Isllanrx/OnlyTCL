package com.ansub.tvhome;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class News {

    private static final long REFRESH_MS = 30L * 60 * 1000, RETRY_MS = 5L * 60 * 1000;
    private static final int CARD_H = 196, IMAGE_W = 248, LOGO = 26;

    private final MainActivity activity;
    private final File cache, images;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::refresh;
    private final LinearLayout box;
    private final List<View> cards = new ArrayList<>();
    private List<NewsFeed.Item> items;
    private Map<String, Bitmap> thumbs = new HashMap<>();
    private Drawable[] logos;
    private long lastTry;
    private boolean busy, visible;
    private int width;

    News(MainActivity activity) {
        this.activity = activity;
        cache = new File(activity.getFilesDir(), "news.tsv");
        images = new File(activity.getFilesDir(), "news-img");
        box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setClipChildren(false);
        box.setClipToPadding(false);
    }

    void place(FrameLayout root, int cardsTop, int x, int width) {
        this.width = width;
        if (box.getParent() != null) ((ViewGroup) box.getParent()).removeView(box);
        FrameLayout.LayoutParams lp = MainActivity.at(x, cardsTop - activity.px(MainActivity.SECTION_GAP), width, -2);
        lp.bottomMargin = activity.px(MainActivity.MARGIN);
        root.addView(box, lp);
        build();
    }

    void resume() {
        visible = true;
        if (items == null) loadCache();
        else refresh();
    }

    void online() {
        lastTry = 0;
        refresh();
    }

    void pause() {
        visible = false;
        handler.removeCallbacks(tick);
    }

    private void loadCache() {
        if (busy) return;
        busy = true;
        new Thread(() -> {
            final Drawable[] l = loadLogos();
            List<NewsFeed.Item> cached = new ArrayList<>();
            long now = System.currentTimeMillis();
            for (NewsFeed.Item i : NewsFeed.load(cache)) if (now - i.time < NewsFeed.MAX_AGE_MS) cached.add(i);
            final Map<String, Bitmap> t = decode(cached);
            activity.runOnUiThread(() -> {
                busy = false;
                logos = l;
                show(cached, t);
                refresh();
            });
        }, "news-cache").start();
    }

    private void refresh() {
        handler.removeCallbacks(tick);
        if (!visible || items == null) return;
        long now = System.currentTimeMillis();
        long age = cache.exists() ? now - cache.lastModified() : REFRESH_MS;
        if (age >= REFRESH_MS && now - lastTry >= RETRY_MS) fetch();
        handler.postDelayed(tick, Math.max(RETRY_MS, REFRESH_MS - age));
    }

    private void fetch() {
        if (busy) return;
        busy = true;
        lastTry = System.currentTimeMillis();
        final List<NewsFeed.Item> previous = new ArrayList<>(items);
        final int w = activity.px(IMAGE_W), h = activity.px(CARD_H);
        new Thread(() -> {
            List<NewsFeed.Item> got = NewsFeed.fetch(previous, NewsFeed.blocklist(activity.getAssets()), images, w, h);
            if (got != null) NewsFeed.save(cache, got);
            final List<NewsFeed.Item> result = got;
            final Map<String, Bitmap> t = got == null ? null : decode(got);
            activity.runOnUiThread(() -> {
                busy = false;
                if (result != null && !activity.isDestroyed()) show(result, t);
            });
        }, "news").start();
    }

    private Map<String, Bitmap> decode(List<NewsFeed.Item> list) {
        Map<String, Bitmap> out = new HashMap<>();
        for (NewsFeed.Item i : list) {
            if (i.image.isEmpty() || out.containsKey(i.image)) continue;
            Bitmap b = thumbs.get(i.image);
            if (b == null) b = NewsImages.load(new File(images, i.image));
            if (b != null) out.put(i.image, b);
        }
        return out;
    }

    private Drawable[] loadLogos() {
        Drawable[] out = new Drawable[NewsFeed.LOGOS.length];
        for (int s = 0; s < out.length; s++) {
            try (InputStream in = activity.getAssets().open(NewsFeed.LOGOS[s])) {
                out[s] = new BitmapDrawable(activity.getResources(), BitmapFactory.decodeStream(in));
            } catch (Exception e) {
                Log.w("tvhome", "news logo " + NewsFeed.LOGOS[s], e);
            }
        }
        return out;
    }

    private void show(List<NewsFeed.Item> list, Map<String, Bitmap> t) {
        items = list;
        thumbs = t;
        build();
    }

    private void build() {
        int focused = -1;
        View f = box.findFocus();
        if (f != null) focused = cards.indexOf(f);
        cards.clear();
        box.removeAllViews();
        if (items == null || items.isEmpty() || width == 0) {
            box.setVisibility(View.GONE);
            return;
        }
        box.setVisibility(View.VISIBLE);
        TextView label = activity.text(activity.px(30), Color.WHITE, MainActivity.semibold);
        label.setText(Strings.t("News"));
        box.addView(label, new LinearLayout.LayoutParams(-2, activity.px(MainActivity.SECTION_GAP)));

        LinearLayout row = new LinearLayout(activity);
        row.setClipChildren(false);
        int sources = NewsFeed.SOURCES.length, gap = activity.px(MainActivity.GAP);
        int w = (width - gap * (sources - 1)) / sources;
        for (int s = 0; s < sources; s++) {
            LinearLayout col = new LinearLayout(activity);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setClipChildren(false);
            for (NewsFeed.Item it : items) {
                if (it.source != s) continue;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, activity.px(CARD_H));
                if (col.getChildCount() > 0) lp.topMargin = gap;
                View card = card(it);
                cards.add(card);
                col.addView(card, lp);
            }
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(w, -2);
            if (s > 0) cp.leftMargin = gap;
            row.addView(col, cp);
        }
        box.addView(row, new LinearLayout.LayoutParams(-1, -2));
        if (focused >= 0 && !cards.isEmpty()) cards.get(Math.min(focused, cards.size() - 1)).requestFocus();
    }

    private View card(final NewsFeed.Item it) {
        FrameLayout card = new FrameLayout(activity);
        final GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(activity.px(MainActivity.RADIUS));
        bg.setColor(MainActivity.GLASS);
        bg.setStroke(Math.max(1, activity.px(2)), 0x1CFFFFFF);
        card.setBackground(bg);
        card.setClipToOutline(true);

        LinearLayout inner = new LinearLayout(activity);
        Bitmap thumb = thumbs.get(it.image);
        if (thumb != null) {
            ImageView iv = new ImageView(activity);
            iv.setImageBitmap(thumb);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            inner.addView(iv, new LinearLayout.LayoutParams(activity.px(IMAGE_W), -1));
        }
        LinearLayout text = new LinearLayout(activity);
        text.setOrientation(LinearLayout.VERTICAL);
        int pad = activity.px(20);
        text.setPadding(pad, activity.px(16), pad, activity.px(14));
        TextView meta = activity.text(activity.px(20), 0xB3FFFFFF, MainActivity.regular);
        meta.setText(meta(it));
        meta.setSingleLine(true);
        meta.setEllipsize(TextUtils.TruncateAt.END);
        meta.setGravity(Gravity.CENTER_VERTICAL);
        Drawable logo = logos != null ? logos[it.source] : null;
        if (logo != null) {
            Drawable l = logo.getConstantState().newDrawable().mutate();
            l.setBounds(0, 0, activity.px(LOGO), activity.px(LOGO));
            meta.setCompoundDrawablesRelative(l, null, null, null);
            meta.setCompoundDrawablePadding(activity.px(10));
        }
        text.addView(meta);
        TextView title = activity.text(activity.px(24), 0xEBFFFFFF, MainActivity.regular);
        title.setText(it.title);
        title.setMaxLines(4);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setLineSpacing(activity.px(2), 1f);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.topMargin = activity.px(10);
        text.addView(title, tp);
        inner.addView(text, new LinearLayout.LayoutParams(0, -1, 1f));
        card.addView(inner, new FrameLayout.LayoutParams(-1, -1));

        final GradientDrawable ring = new GradientDrawable();
        ring.setCornerRadius(activity.px(MainActivity.RADIUS));
        ring.setStroke(activity.px(4), MainActivity.FOCUS);
        card.setFocusable(true);
        card.setOnFocusChangeListener((v, has) -> {
            bg.setColor(has ? MainActivity.GLASS_FOCUS : MainActivity.GLASS);
            ((FrameLayout) v).setForeground(has ? ring : null);
            v.animate().scaleX(has ? 1.04f : 1f).scaleY(has ? 1.04f : 1f).translationZ(has ? activity.px(20) : 0)
                    .setDuration(120).withLayer().start();
            if (has) revealSection();
        });
        card.setOnClickListener(v -> open(it));
        return card;
    }

    private void revealSection() {
        ViewGroup root = (ViewGroup) box.getParent();
        if (root != null && root.getParent() instanceof ScrollView)
            ((ScrollView) root.getParent()).smoothScrollTo(0, Math.max(0, box.getTop() - activity.px(40)));
    }

    private String meta(NewsFeed.Item it) {
        Calendar day = Calendar.getInstance();
        int today = day.get(Calendar.DAY_OF_YEAR);
        day.setTimeInMillis(it.time);
        String time = android.text.format.DateFormat.getTimeFormat(activity).format(new Date(it.time));
        if (day.get(Calendar.DAY_OF_YEAR) != today) time = Strings.t("Yesterday") + " " + time;
        return NewsFeed.SOURCES[it.source] + " · " + time;
    }

    private void open(NewsFeed.Item it) {
        Dialog d = new Dialog(activity, android.R.style.Theme_Material_Dialog_NoActionBar);
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(activity.px(64), activity.px(92), activity.px(64), activity.px(64));

        TextView meta = activity.text(activity.px(24), MainActivity.FOCUS, MainActivity.semibold);
        meta.setText(meta(it));
        content.addView(meta);
        TextView title = activity.text(activity.px(40), Color.WHITE, MainActivity.semibold);
        title.setText(it.title);
        title.setLineSpacing(activity.px(6), 1f);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.topMargin = activity.px(16);
        content.addView(title, tp);
        if (!it.summary.isEmpty()) {
            TextView body = activity.text(activity.px(30), 0xE6FFFFFF, MainActivity.regular);
            body.setText(it.summary);
            body.setLineSpacing(activity.px(10), 1f);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
            bp.topMargin = activity.px(32);
            content.addView(body, bp);
        }
        ScrollView scroll = new ScrollView(activity);
        scroll.setFocusable(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(content);
        d.setContentView(scroll);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0xF7161113));
        w.setLayout(activity.px(900), -1);
        w.setGravity(Gravity.END);
        w.setDimAmount(0.5f);
        d.show();
    }
}
