package com.ansub.tvhome;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.text.Html;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class NewsImages {

    private static final int MAX_IMAGE_BYTES = 1_500_000, MAX_HEAD_BYTES = 64 * 1024;
    private static final Pattern OG_IMAGE = Pattern.compile(
            "<meta[^>]+(?:property=[\"']og:image[\"'][^>]+content=[\"']([^\"']+)|content=[\"']([^\"']+)[\"'][^>]+property=[\"']og:image)",
            Pattern.CASE_INSENSITIVE);

    private NewsImages() {}

    static String name(String url, int w, int h) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-1").digest(url.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 10; i++) sb.append(String.format("%02x", d[i]));
            return sb.append('_').append(w).append('x').append(h).append(".jpg").toString();
        } catch (Exception e) {
            return Integer.toHexString(url.hashCode()) + "_" + w + "x" + h + ".jpg";
        }
    }

    static String pageImage(String page) {
        try {
            byte[] head = get(page, MAX_HEAD_BYTES, "</head>");
            Matcher m = OG_IMAGE.matcher(new String(head, StandardCharsets.UTF_8));
            if (!m.find()) return null;
            String url = m.group(1) != null ? m.group(1) : m.group(2);
            return Html.fromHtml(url).toString().trim();
        } catch (Exception e) {
            Log.w("tvhome", "news page image " + page, e);
            return null;
        }
    }

    static boolean save(String url, File out, int w, int h) {
        if (out.exists()) return true;
        try {
            byte[] data = get(url, MAX_IMAGE_BYTES, null);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, o);
            if (o.outWidth <= 0 || o.outHeight <= 0) return false;
            int sample = 1;
            while (o.outWidth / (sample * 2) >= w && o.outHeight / (sample * 2) >= h) sample *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = sample;
            o.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap src = BitmapFactory.decodeByteArray(data, 0, data.length, o);
            if (src == null) return false;
            Bitmap dst = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
            float s = Math.max((float) w / src.getWidth(), (float) h / src.getHeight());
            int cw = Math.round(w / s), ch = Math.round(h / s);
            int cx = (src.getWidth() - cw) / 2, cy = (src.getHeight() - ch) / 2;
            new Canvas(dst).drawBitmap(src, new Rect(cx, cy, cx + cw, cy + ch), new Rect(0, 0, w, h),
                    new Paint(Paint.FILTER_BITMAP_FLAG));
            src.recycle();
            File tmp = new File(out.getPath() + ".tmp");
            try (FileOutputStream f = new FileOutputStream(tmp)) {
                dst.compress(Bitmap.CompressFormat.JPEG, 85, f);
            }
            dst.recycle();
            return tmp.renameTo(out);
        } catch (Exception e) {
            Log.w("tvhome", "news image " + url, e);
            return false;
        }
    }

    static Bitmap load(File f) {
        if (!f.exists()) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        return BitmapFactory.decodeFile(f.getPath(), o);
    }

    static void prune(File dir, List<NewsFeed.Item> keep) {
        Set<String> names = new HashSet<>();
        for (NewsFeed.Item i : keep) if (!i.image.isEmpty()) names.add(i.image);
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) if (!names.contains(f.getName()) && !f.delete()) Log.w("tvhome", "prune " + f);
    }

    private static byte[] get(String url, int max, String stopAt) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(10000);
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 11) tvhome/1.6");
        try (InputStream in = c.getInputStream()) {
            if (c.getResponseCode() != 200) throw new IllegalStateException("HTTP " + c.getResponseCode());
            ByteArrayOutputStream out = new ByteArrayOutputStream(32 * 1024);
            byte[] buf = new byte[16 * 1024];
            for (int n; (n = in.read(buf)) > 0; ) {
                out.write(buf, 0, n);
                if (out.size() > max) {
                    if (stopAt != null) break;
                    throw new IllegalStateException("too large: " + url);
                }
                if (stopAt != null && out.toString("UTF-8").contains(stopAt)) break;
            }
            return out.toByteArray();
        } finally {
            c.disconnect();
        }
    }
}
