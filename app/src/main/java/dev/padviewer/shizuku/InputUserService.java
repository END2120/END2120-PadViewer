package dev.padviewer.shizuku;

import android.os.RemoteException;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructPollfd;

import dev.padviewer.IInputCallback;
import dev.padviewer.IInputService;

import java.io.ByteArrayOutputStream;
import java.io.FileDescriptor;
import java.io.InputStream;

/**
 * Started by Shizuku as shell (or root). Reads evdev nodes with plain read(2), which
 * does not grab the device: the game still gets every event. Events are forwarded to
 * the app in SYN_REPORT-aligned batches.
 */
public class InputUserService extends IInputService.Stub {
    private static final int SYN_REPORT_TYPE = 0;
    private static final int SYN_REPORT_CODE = 0;
    private static final int MAX_OUTPUT = 2 * 1024 * 1024;

    private final Object lock = new Object();
    private volatile boolean reading;
    private Thread reader;
    private FileDescriptor[] fds = new FileDescriptor[0];

    public InputUserService() {
    }

    @Override
    public void destroy() {
        stopReading();
        System.exit(0);
    }

    @Override
    public String run(String[] cmd) {
        try {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            p.getOutputStream().close();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = p.getInputStream()) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) {
                    if (out.size() < MAX_OUTPUT) out.write(buf, 0, Math.min(n, MAX_OUTPUT - out.size()));
                }
            }
            p.waitFor();
            return out.toString("UTF-8");
        } catch (Throwable t) {
            return "ERROR: " + t;
        }
    }

    @Override
    public String watch(String[] paths, IInputCallback callback) {
        stopReading();
        if (paths == null || paths.length == 0 || callback == null) return "";
        FileDescriptor[] opened = new FileDescriptor[paths.length];
        StringBuilder errors = new StringBuilder();
        for (int i = 0; i < paths.length; i++) {
            try {
                opened[i] = Os.open(paths[i], OsConstants.O_RDONLY | OsConstants.O_NONBLOCK | OsConstants.O_CLOEXEC, 0);
            } catch (ErrnoException e) {
                errors.append(paths[i]).append(": ").append(e.getMessage()).append('\n');
            }
        }
        synchronized (lock) {
            fds = opened;
            reading = true;
            final FileDescriptor[] mine = opened;
            reader = new Thread(() -> loop(mine, callback), "evdev-reader");
            reader.setPriority(Thread.MAX_PRIORITY);
            reader.setDaemon(true);
            reader.start();
        }
        return errors.toString();
    }

    @Override
    public void unwatch() {
        stopReading();
    }

    private void stopReading() {
        Thread t;
        FileDescriptor[] old;
        synchronized (lock) {
            reading = false;
            t = reader;
            reader = null;
            old = fds;
            fds = new FileDescriptor[0];
        }
        if (t != null) {
            try {
                t.join(600);
            } catch (InterruptedException ignored) {
            }
        }
        for (FileDescriptor fd : old) {
            if (fd == null) continue;
            try {
                Os.close(fd);
            } catch (Throwable ignored) {
            }
        }
    }

    private void loop(FileDescriptor[] fds, IInputCallback cb) {
        final boolean is64 = android.os.Process.is64Bit();
        // struct input_event: timeval (2 longs) + u16 type + u16 code + s32 value
        final int size = is64 ? 24 : 16;
        final int typeAt = is64 ? 16 : 8;
        byte[] buf = new byte[size * 256];
        int n = fds.length;
        int[][] pending = new int[n][];
        int[] pendingLen = new int[n];
        for (int i = 0; i < n; i++) pending[i] = new int[3 * 512];
        boolean[] alive = new boolean[n];
        for (int i = 0; i < n; i++) alive[i] = fds[i] != null;
        StructPollfd[] pfds = null;
        int[] index = null;
        boolean rebuild = true;

        while (reading) {
            if (rebuild) {
                rebuild = false;
                int live = 0;
                for (int i = 0; i < n; i++) if (alive[i]) live++;
                if (live == 0) break;
                pfds = new StructPollfd[live];
                index = new int[live];
                int k = 0;
                for (int i = 0; i < n; i++) {
                    if (!alive[i]) continue;
                    StructPollfd p = new StructPollfd();
                    p.fd = fds[i];
                    p.events = (short) OsConstants.POLLIN;
                    pfds[k] = p;
                    index[k++] = i;
                }
            }
            try {
                for (StructPollfd p : pfds) p.revents = 0;
                int ready = Os.poll(pfds, 250);
                if (!reading) break;
                if (ready <= 0) continue;
                for (int j = 0; j < pfds.length; j++) {
                    StructPollfd p = pfds[j];
                    int i = index[j];
                    if (!alive[i] || p.revents == 0) continue;
                    if ((p.revents & (OsConstants.POLLERR | OsConstants.POLLHUP | OsConstants.POLLNVAL)) != 0
                            && (p.revents & OsConstants.POLLIN) == 0) {
                        gone(i, alive, cb);
                        rebuild = true;
                        continue;
                    }
                    int got;
                    try {
                        got = Os.read(p.fd, buf, 0, buf.length);
                    } catch (ErrnoException e) {
                        if (e.errno == OsConstants.EAGAIN || e.errno == OsConstants.EINTR) continue;
                        gone(i, alive, cb);
                        rebuild = true;
                        continue;
                    }
                    if (got <= 0) {
                        gone(i, alive, cb);
                        rebuild = true;
                        continue;
                    }
                    int lastSyn = -1;
                    int[] pb = pending[i];
                    int pl = pendingLen[i];
                    for (int off = 0; off + size <= got; off += size) {
                        int type = u16(buf, off + typeAt);
                        int code = u16(buf, off + typeAt + 2);
                        int value = s32(buf, off + typeAt + 4);
                        if (type == SYN_REPORT_TYPE) {
                            if (code == SYN_REPORT_CODE) lastSyn = pl;
                            continue;
                        }
                        if (pl + 3 > pb.length) {
                            pb = java.util.Arrays.copyOf(pb, pb.length * 2);
                            pending[i] = pb;
                        }
                        pb[pl++] = type;
                        pb[pl++] = code;
                        pb[pl++] = value;
                    }
                    if (lastSyn > 0) {
                        int[] batch = java.util.Arrays.copyOf(pb, lastSyn);
                        System.arraycopy(pb, lastSyn, pb, 0, pl - lastSyn);
                        pl -= lastSyn;
                        try {
                            cb.onEvents(i, batch);
                        } catch (RemoteException e) {
                            reading = false; // the app is gone
                        }
                    }
                    pendingLen[i] = pl;
                }
            } catch (ErrnoException e) {
                if (e.errno != OsConstants.EINTR) sleepQuietly(50);
            } catch (Throwable t) {
                sleepQuietly(50);
            }
        }
    }

    private void gone(int i, boolean[] alive, IInputCallback cb) {
        alive[i] = false;
        try {
            cb.onGone(i);
        } catch (RemoteException e) {
            reading = false;
        }
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }

    private static int u16(byte[] b, int at) {
        return (b[at] & 0xFF) | ((b[at + 1] & 0xFF) << 8);
    }

    private static int s32(byte[] b, int at) {
        return (b[at] & 0xFF) | ((b[at + 1] & 0xFF) << 8) | ((b[at + 2] & 0xFF) << 16) | (b[at + 3] << 24);
    }
}
