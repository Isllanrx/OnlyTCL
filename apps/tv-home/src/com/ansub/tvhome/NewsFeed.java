package com.ansub.tvhome;

import android.content.res.AssetManager;
import android.text.Html;
import android.text.TextUtils;
import android.util.Log;
import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

final class NewsFeed {

    static final class Item {
        final int source;
        final long time;
        final String title, summary;
        String image = "";
        String imageUrl, link;

        Item(int source, long time, String title, String summary) {
            this.source = source;
            this.time = time;
            this.title = title;
            this.summary = summary;
        }
    }

    static final String[] SOURCES = {"Agência Brasil", "BBC News Brasil", "Tecnoblog"};
    static final String[] LOGOS = {"logo-agencia.png", "logo-bbc.png", "logo-tecnoblog.png"};
    private static final String[] URLS = {
        "https://agenciabrasil.ebc.com.br/rss/ultimasnoticias/feed.xml",
        "https://feeds.bbci.co.uk/portuguese/rss.xml",
        "https://tecnoblog.net/feed/",
    };
    private static final String[] LINK_MUST_HAVE = {"", "", "/noticias/"};
    static final int PER_SOURCE = 3;
    static final long MAX_AGE_MS = 24L * 60 * 60 * 1000;
    private static final int SUMMARY_MAX = 300, RAW_MAX = 12000, MAX_SCAN = 40;

    private NewsFeed() {}

    static Pattern[] blocklist(AssetManager assets) {
        List<String> exact = new ArrayList<>(), loose = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(assets.open("news-block.txt"), StandardCharsets.UTF_8))) {
            for (String line; (line = r.readLine()) != null; ) {
                String t = plain(line.trim());
                if (t.isEmpty() || t.startsWith("#")) continue;
                if (t.equals(t.toUpperCase(Locale.ROOT))) exact.add(Pattern.quote(t));
                else loose.add(Pattern.quote(t.toLowerCase(Locale.ROOT)));
            }
        } catch (Exception e) {
            Log.w("tvhome", "news blocklist", e);
        }
        return new Pattern[] {words(exact), words(loose)};
    }

    private static Pattern words(List<String> terms) {
        if (terms.isEmpty()) return null;
        return Pattern.compile("(?<![\\p{L}\\p{N}])(?:" + TextUtils.join("|", terms) + ")(?![\\p{L}\\p{N}])");
    }

    private static String plain(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
    }

    private static boolean blocked(Pattern[] block, Item i) {
        String p = plain(i.title + " " + i.summary);
        return (block[0] != null && block[0].matcher(p).find())
                || (block[1] != null && block[1].matcher(p.toLowerCase(Locale.ROOT)).find());
    }

    static List<Item> fetch(List<Item> previous, Pattern[] block, File images, int w, int h) {
        List<Item> out = new ArrayList<>();
        long now = System.currentTimeMillis();
        boolean any = false;
        for (int s = 0; s < URLS.length; s++) {
            List<Item> got;
            try {
                got = read(s, now, block);
                any = true;
            } catch (Exception e) {
                Log.w("tvhome", "news " + SOURCES[s], e);
                got = new ArrayList<>();
                for (Item i : previous)
                    if (i.source == s && now - i.time < MAX_AGE_MS && !blocked(block, i)) got.add(i);
            }
            out.addAll(got);
        }
        if (!any) return null;
        if (images.isDirectory() || images.mkdirs()) {
            for (Item i : out) attachImage(i, previous, images, w, h);
            NewsImages.prune(images, out);
        }
        return out;
    }

    private static void attachImage(Item i, List<Item> previous, File dir, int w, int h) {
        if (!i.image.isEmpty() && new File(dir, i.image).exists()) return;
        for (Item p : previous)
            if (p.source == i.source && p.title.equals(i.title) && !p.image.isEmpty() && new File(dir, p.image).exists()) {
                i.image = p.image;
                return;
            }
        String url = i.imageUrl;
        if (url == null && i.link != null) url = NewsImages.pageImage(i.link);
        if (url == null) return;
        String name = NewsImages.name(url, w, h);
        if (NewsImages.save(url, new File(dir, name), w, h)) i.image = name;
    }

    private static List<Item> read(int source, long now, Pattern[] block) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(URLS[source]).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(10000);
        c.setRequestProperty("User-Agent", "tvhome/1.6 (Android TV)");
        List<Item> items = new ArrayList<>();
        try (InputStream in = c.getInputStream()) {
            if (c.getResponseCode() != 200) throw new IllegalStateException("HTTP " + c.getResponseCode());
            XmlPullParser p = Xml.newPullParser();
            p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
            p.setInput(in, null);
            String title = null, link = null, desc = null, date = null, image = null;
            boolean inItem = false;
            int seen = 0;
            for (int e = p.next(); e != XmlPullParser.END_DOCUMENT && items.size() < PER_SOURCE && seen < MAX_SCAN; e = p.next()) {
                if (e == XmlPullParser.START_TAG) {
                    String n = p.getName();
                    if ("item".equals(n)) {
                        inItem = true;
                        title = link = desc = date = image = null;
                    } else if (!inItem) continue;
                    else if ("title".equals(n)) title = p.nextText();
                    else if ("link".equals(n)) link = p.nextText();
                    else if ("description".equals(n)) desc = p.nextText();
                    else if ("pubDate".equals(n)) date = p.nextText();
                    else if (image == null && ("media:thumbnail".equals(n) || "media:content".equals(n)
                            || ("enclosure".equals(n) && String.valueOf(p.getAttributeValue(null, "type")).startsWith("image"))))
                        image = p.getAttributeValue(null, "url");
                } else if (e == XmlPullParser.END_TAG && "item".equals(p.getName())) {
                    inItem = false;
                    seen++;
                    long time = parseDate(date);
                    if (title == null || time <= 0 || now - time > MAX_AGE_MS) continue;
                    if (link == null || !link.contains(LINK_MUST_HAVE[source])) continue;
                    Item it = new Item(source, time, clean(title), summary(desc));
                    if (blocked(block, it)) continue;
                    it.imageUrl = image;
                    it.link = link.trim();
                    items.add(it);
                }
            }
        } finally {
            c.disconnect();
        }
        return items;
    }

    private static long parseDate(String s) {
        if (s == null) return 0;
        try {
            return new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US).parse(s.trim()).getTime();
        } catch (Exception e) {
            return 0;
        }
    }

    @SuppressWarnings("deprecation")
    private static String clean(String html) {
        return Html.fromHtml(html).toString().replace('￼', ' ').replace(' ', ' ')
                .replaceAll("\\s+", " ").trim();
    }

    private static String summary(String raw) {
        if (raw == null) return "";
        if (raw.length() > RAW_MAX) raw = raw.substring(0, RAW_MAX);
        String text = "";
        for (String chunk : raw.split("(?i)</p>")) {
            text = clean(chunk);
            if (text.length() > 40) break;
        }
        int end = -1;
        for (int i = 0, found = 0; i < text.length() - 1 && found < 2; i++) {
            char ch = text.charAt(i);
            if ((ch == '.' || ch == '!' || ch == '?') && text.charAt(i + 1) == ' ') {
                end = i + 1;
                found++;
            }
        }
        if (end > 0 && end <= SUMMARY_MAX) return text.substring(0, end);
        if (text.length() <= SUMMARY_MAX) return text;
        int cut = text.lastIndexOf(' ', SUMMARY_MAX);
        return text.substring(0, cut > 0 ? cut : SUMMARY_MAX) + "…";
    }

    static List<Item> load(File f) {
        List<Item> out = new ArrayList<>();
        if (!f.exists()) return out;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
            for (String line; (line = r.readLine()) != null; ) {
                String[] v = line.split("\t", -1);
                if (v.length < 4) continue;
                Item i = new Item(Integer.parseInt(v[0]), Long.parseLong(v[1]), v[2], v[3]);
                if (v.length > 4) i.image = v[4];
                out.add(i);
            }
        } catch (Exception e) {
            Log.w("tvhome", "news cache", e);
            out.clear();
        }
        return out;
    }

    static void save(File f, List<Item> items) {
        File tmp = new File(f.getPath() + ".tmp");
        try (Writer w = new OutputStreamWriter(new FileOutputStream(tmp), StandardCharsets.UTF_8)) {
            for (Item i : items)
                w.write(i.source + "\t" + i.time + "\t" + flat(i.title) + "\t" + flat(i.summary) + "\t" + i.image + "\n");
        } catch (Exception e) {
            Log.w("tvhome", "news cache", e);
            return;
        }
        if (!tmp.renameTo(f)) Log.w("tvhome", "news cache rename failed");
    }

    private static String flat(String s) {
        return s.replace('\t', ' ').replace('\n', ' ');
    }
}
