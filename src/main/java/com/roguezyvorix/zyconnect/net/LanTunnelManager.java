package com.roguezyvorix.zyconnect.net;

import com.roguezyvorix.zyconnect.Zyconnect;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Menghubungkan TCP relay multi-port dari server Zyconnect ke LAN world lokal.
 *
 * Saat pemain host memilih teman lalu menekan Invite di singleplayer yang sudah
 * dibuka ke LAN, client mengirim event "host_and_invite" agar server
 * mengalokasikan slot port relay. Koneksi TCP masuk ke port relay akan
 * diteruskan server lewat WebSocket ("tunnel_open", "tunnel_data",
 * "tunnel_close") dan diteruskan ke 127.0.0.1:<activeLanPort>.
 */
public final class LanTunnelManager {
    private static final int CONNECT_TIMEOUT_MS = 5000;
    private static final int READ_BUFFER_SIZE = 8192;
    private static final int MAX_PENDING_WRITES = 256;

    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool(runnable -> {
        Thread thread = new Thread(runnable, "zyconnect-lan-tunnel");
        thread.setDaemon(true);
        return thread;
    });

    private static final Map<String, TunnelConnection> TUNNELS = new ConcurrentHashMap<>();
    private static volatile int activeLanPort = -1;

    private LanTunnelManager() {
    }

    public static void init() {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> closeAll());
    }

    public static void setActiveLanPort(int port) {
        activeLanPort = port;
    }

    public static void sendHostAndInvite(String toUsername) {
        ZyconnectSocketClient.sendHostAndInvite(toUsername);
    }

    public static void handleTunnelOpen(String connId) {
        if (connId == null || connId.isEmpty()) {
            return;
        }
        int port = resolveLanPort();
        if (port <= 0) {
            Zyconnect.LOGGER.warn("LAN tunnel open {} ignored: no active LAN port", connId);
            ZyconnectSocketClient.sendTunnelClose(connId);
            return;
        }
        TunnelConnection conn = new TunnelConnection(connId);
        if (TUNNELS.putIfAbsent(connId, conn) != null) {
            return;
        }
        EXECUTOR.execute(() -> runTunnel(conn, port));
    }

    public static void handleTunnelData(String connId, String base64Data) {
        if (connId == null || connId.isEmpty() || base64Data == null || base64Data.isEmpty()) {
            return;
        }
        TunnelConnection conn = TUNNELS.get(connId);
        if (conn == null) {
            return;
        }
        byte[] data;
        try {
            data = Base64.getDecoder().decode(base64Data);
        } catch (IllegalArgumentException e) {
            Zyconnect.LOGGER.warn("LAN tunnel {} received invalid base64 data", connId);
            return;
        }
        if (data.length > 0) {
            conn.enqueueWrite(data);
        }
    }

    public static void handleTunnelClose(String connId) {
        closeLocal(connId, false);
    }

    public static void closeAll() {
        List<String> ids = new ArrayList<>(TUNNELS.keySet());
        for (String connId : ids) {
            closeLocal(connId, true);
        }
        activeLanPort = -1;
    }

    private static int resolveLanPort() {
        int port = activeLanPort;
        if (port > 0) {
            return port;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.getSingleplayerServer() != null) {
            int serverPort = mc.getSingleplayerServer().getPort();
            if (serverPort > 0) {
                activeLanPort = serverPort;
                return serverPort;
            }
        }
        return -1;
    }

    private static void runTunnel(TunnelConnection conn, int port) {
        try {
            conn.socket.connect(new InetSocketAddress("127.0.0.1", port), CONNECT_TIMEOUT_MS);
            conn.socket.setTcpNoDelay(true);
            OutputStream out = conn.socket.getOutputStream();
            conn.attachOutput(out);

            InputStream in = conn.socket.getInputStream();
            byte[] buffer = new byte[READ_BUFFER_SIZE];
            int read;
            while (!conn.closed && (read = in.read(buffer)) != -1) {
                if (read == 0) {
                    continue;
                }
                byte[] chunk = new byte[read];
                System.arraycopy(buffer, 0, chunk, 0, read);
                String base64 = Base64.getEncoder().encodeToString(chunk);
                ZyconnectSocketClient.sendTunnelData(conn.connId, base64);
            }
        } catch (Exception e) {
            if (!conn.closed) {
                Zyconnect.LOGGER.warn("LAN tunnel {} error: {}", conn.connId, e.toString());
            }
        } finally {
            closeLocal(conn.connId, true);
        }
    }

    private static void closeLocal(String connId, boolean notifyServer) {
        if (connId == null || connId.isEmpty()) {
            return;
        }
        TunnelConnection conn = TUNNELS.remove(connId);
        if (conn == null) {
            return;
        }
        conn.markClosed();
        if (notifyServer) {
            ZyconnectSocketClient.sendTunnelClose(connId);
        }
    }

    private static final class TunnelConnection {
        final String connId;
        final Socket socket = new Socket();
        final Object writeLock = new Object();
        final Deque<byte[]> pendingWrites = new ArrayDeque<>();
        volatile boolean closed = false;
        private OutputStream out;

        TunnelConnection(String connId) {
            this.connId = connId;
        }

        void attachOutput(OutputStream out) {
            synchronized (writeLock) {
                if (closed) {
                    closeQuietly();
                    return;
                }
                this.out = out;
                try {
                    while (!pendingWrites.isEmpty()) {
                        out.write(pendingWrites.pollFirst());
                    }
                    out.flush();
                } catch (IOException e) {
                    closed = true;
                    pendingWrites.clear();
                    this.out = null;
                    closeQuietly();
                }
            }
        }

        void enqueueWrite(byte[] data) {
            synchronized (writeLock) {
                if (closed) {
                    return;
                }
                if (out == null) {
                    if (pendingWrites.size() >= MAX_PENDING_WRITES) {
                        pendingWrites.pollFirst();
                    }
                    pendingWrites.addLast(data);
                    return;
                }
                try {
                    out.write(data);
                    out.flush();
                } catch (IOException e) {
                    closed = true;
                    pendingWrites.clear();
                    out = null;
                    closeQuietly();
                }
            }
        }

        void markClosed() {
            synchronized (writeLock) {
                closed = true;
                pendingWrites.clear();
                out = null;
            }
            closeQuietly();
        }

        private void closeQuietly() {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }
}
