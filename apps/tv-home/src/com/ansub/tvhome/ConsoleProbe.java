package com.ansub.tvhome;

import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.util.Log;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;

final class ConsoleProbe {

    interface Listener { void changed(boolean on); }

    private static final int DISCOVERY_PORT = 5050, AWAKE_PORT = 2869;
    private static final int INTERVAL_MS = 15000, TIMEOUT_MS = 700;

    private final Handler worker;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Listener listener;
    private final Runnable tick = this::check;
    private Boolean last;
    private volatile boolean running;

    ConsoleProbe(Listener listener) {
        this.listener = listener;
        HandlerThread t = new HandlerThread("console-probe");
        t.start();
        worker = new Handler(t.getLooper());
    }

    void resume() {
        running = true;
        worker.removeCallbacks(tick);
        worker.post(tick);
    }

    void pause() {
        running = false;
        worker.removeCallbacks(tick);
    }

    private void check() {
        if (!running) return;
        InetAddress xbox = discover();
        final boolean on = xbox != null && awake(xbox);
        if (last == null || last != on) {
            last = on;
            main.post(() -> listener.changed(on));
        }
        if (running) worker.postDelayed(tick, INTERVAL_MS);
    }

    private static InetAddress discover() {
        ByteBuffer b = ByteBuffer.allocate(16);
        b.putShort((short) 0xDD00).putShort((short) 10).putShort((short) 0);
        b.putInt(0).putShort((short) 8).putShort((short) 0).putShort((short) 2);
        try (DatagramSocket s = new DatagramSocket()) {
            s.setBroadcast(true);
            s.setSoTimeout(TIMEOUT_MS);
            s.send(new DatagramPacket(b.array(), 16, InetAddress.getByName("255.255.255.255"), DISCOVERY_PORT));
            byte[] buf = new byte[1024];
            DatagramPacket reply = new DatagramPacket(buf, buf.length);
            s.receive(reply);
            if (reply.getLength() >= 2 && (buf[0] & 0xFF) == 0xDD && (buf[1] & 0xFF) == 0x01) return reply.getAddress();
        } catch (SocketTimeoutException e) {
            return null;
        } catch (Exception e) {
            Log.w("tvhome", "xbox discovery", e);
        }
        return null;
    }

    private static boolean awake(InetAddress ip) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(ip, AWAKE_PORT), TIMEOUT_MS);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
