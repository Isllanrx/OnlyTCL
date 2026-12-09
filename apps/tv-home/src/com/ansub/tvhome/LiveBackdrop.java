package com.ansub.tvhome;

import android.app.Activity;
import android.content.res.AssetFileDescriptor;
import android.graphics.drawable.ColorDrawable;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

final class LiveBackdrop implements SurfaceHolder.Callback {

    static final String[] NAMES = {"Aurora boreal", "Oceano", "Nuvens na montanha", "Céu do deserto", "Névoa na floresta",
            "Água-viva", "Pôr do sol", "Deserto ao entardecer", "Recife de corais", "Floresta com neve"};
    static final String[] FILES = {"aurora", "ocean", "clouds", "desert", "mist",
            "jelly", "sunset", "joshua", "reef", "snow"};
    static final int[][] DOTS = {
        {0xFF0E2A2A, 0xFF081418, 0xFF04080A, 0xC040E890, 0x8060A0FF},
        {0xFF1E5470, 0xFF0E2E44, 0xFF061620, 0xC060C8F0, 0x80206890},
        {0xFF2A5AB8, 0xFF1E3E7A, 0xFF101C30, 0xC0F0F4FF, 0x80405060},
        {0xFF3A6AC8, 0xFF5A6A48, 0xFF2A2A1C, 0xC0FFFFFF, 0x8090A060},
        {0xFF9AA4AE, 0xFF5A666E, 0xFF1C2A20, 0xC0FFFFFF, 0x80407850},
        {0xFF1020C0, 0xFF0A1480, 0xFF040840, 0xC0FFC060, 0x80F0A040},
        {0xFF4A5A78, 0xFF2A2A3A, 0xFF100A0A, 0xC0FF9030, 0x80FFD080},
        {0xFF4A7AC8, 0xFF8A8A5A, 0xFF3A3020, 0xC0FFF0C0, 0x80A0A060},
        {0xFF1A3AA0, 0xFF0A2060, 0xFF041030, 0xC060F0F0, 0x80FFFFFF},
        {0xFF6A8AB0, 0xFF3A4A3A, 0xFF1A201A, 0xC0FFFFFF, 0x80A0C0E0},
    };
    private static final int BASE = 0xFF0B0910;
    private static final int SWITCH_DELAY_MS = 350, SURFACE_WAIT_MS = 300;

    private final Activity activity;
    private final SurfaceView view;
    private final View cover;
    private final Handler worker;
    private final Runnable open = this::open;

    private volatile int want = -1;
    private volatile boolean paused;

    private MediaPlayer player;
    private int playing = -1, resumeAt;
    private Surface surface;

    LiveBackdrop(Activity activity, SurfaceView view, View cover) {
        this.activity = activity;
        this.view = view;
        this.cover = cover;
        HandlerThread t = new HandlerThread("live-wallpaper");
        t.start();
        worker = new Handler(t.getLooper());
        view.getHolder().addCallback(this);
        view.setVisibility(View.GONE);
    }

    void play(int i) {
        if (i == want) return;
        boolean switching = want >= 0;
        want = i;
        activity.getWindow().setBackgroundDrawable(new ColorDrawable(BASE));
        cover.setBackground(Backdrop.shade());
        view.setVisibility(View.VISIBLE);
        final int target = i;
        worker.removeCallbacks(open);
        worker.post(() -> { if (playing != target) resumeAt = 0; });
        worker.postDelayed(open, switching ? SWITCH_DELAY_MS : 0);
    }

    void stop() {
        if (want < 0) return;
        want = -1;
        worker.removeCallbacks(open);
        worker.post(this::release);
        cover.setBackground(null);
        view.setVisibility(View.GONE);
    }

    void pause() {
        paused = true;
        worker.removeCallbacks(open);
        worker.post(() -> {
            remember();
            release();
        });
    }

    void resume() {
        paused = false;
        if (want >= 0) worker.post(open);
    }

    private void open() {
        final int i = want;
        if (paused || surface == null || i < 0 || (player != null && playing == i)) return;
        release();
        MediaPlayer mp = new MediaPlayer();
        try (AssetFileDescriptor fd = activity.getAssets().openFd("live-" + FILES[i] + ".mp4")) {
            mp.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            mp.setSurface(surface);
            mp.setLooping(true);
            mp.setOnPreparedListener(p -> {
                if (p != player) return;
                p.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING);
                if (resumeAt > 0) p.seekTo(resumeAt);
                p.start();
            });
            mp.setOnErrorListener((p, what, extra) -> {
                Log.w("tvhome", "live wallpaper error " + what + "/" + extra);
                if (p == player) fail();
                else p.release();
                return true;
            });
            mp.prepareAsync();
            player = mp;
            playing = i;
        } catch (Exception e) {
            Log.w("tvhome", "live wallpaper " + FILES[i], e);
            mp.release();
            fail();
        }
    }

    private void fail() {
        release();
        activity.runOnUiThread(() -> {
            stop();
            Backdrop.show(activity, 0);
        });
    }

    private void remember() {
        if (player == null) return;
        try { resumeAt = player.getCurrentPosition(); }
        catch (IllegalStateException e) { resumeAt = 0; }
    }

    private void release() {
        if (player == null) return;
        player.release();
        player = null;
        playing = -1;
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        final Surface s = holder.getSurface();
        worker.post(() -> {
            surface = s;
            open();
        });
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {}

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        worker.removeCallbacks(open);
        final CountDownLatch done = new CountDownLatch(1);
        worker.post(() -> {
            remember();
            release();
            surface = null;
            done.countDown();
        });
        try {
            if (!done.await(SURFACE_WAIT_MS, TimeUnit.MILLISECONDS)) Log.w("tvhome", "live wallpaper slow release");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
