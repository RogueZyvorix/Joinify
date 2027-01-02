package com.roguezyvorix.joinify.net;

import com.roguezyvorix.joinify.Joinify;
//? if fabric {
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
//?}
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Multiplexed TCP-over-WebSocket tunnel untuk hosting world Joinify.
 *
 * Seluruh paket Minecraft dialirkan dua arah di dalam koneksi WebSocket yang
 * sama (satu port) memakai pesan "ws_tunnel_open", "ws_tunnel_data" (Base64),
 * dan "ws_tunnel_close" yang dipetakan per connId.
 *
 * Sisi Host: membuka java.net.Socket ke 127.0.0.1:<activeLanPort> saat menerima
 * "ws_tunnel_open" dari teman.
 *
 * Sisi Client: membuka ServerSocket lokal 127.0.0.1:0, mengirim "ws_tunnel_open"
 * ke Host, lalu meneruskan koneksi client Minecraft ke ServerSocket tersebut.
 */
public final class WsTunnelManager {
    private static final int CONNECT_TIMEOUT_MS = 5000;
    private static final int LOCAL_ACCEPT_TIMEOUT_MS = 30000;
    private static final int READ_BUFFER_SIZE = 8192;
    private static final int MAX_PENDING_WRITES = 256;

    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool(runnable -> {
        Thread thread = new Thread(runnable, "joinify-ws-tunnel");
        thread.setDaemon(true);
        return thread;
    });

    private static final Map<String, TunnelConnection> TUNNELS = new ConcurrentHashMap<>();
    private static volatile int activeLanPort = -1;

    private WsTunnelManager() {
    }

    public static void init() {
        //? if fabric {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            onClientDisconnect();
        });
        //?}
    }

    public static void onClientDisconnect() {
        closeHostTunnels();
        activeLanPort = -1;
    }

    public static void setActiveLanPort(int port) {
        activeLanPort = port;
    }

    public static void sendHostInvite(String toUsername) {
        JoinifySocketClient.sendWsHostInvite(toUsername);
    }

    /** Host side: friend asked to open a tunnel to our local LAN world. */
    public static void handleTunnelOpen(String fromUsername, String connId) {
        if (connId == null || connId.isEmpty()) {
            return;
        }
        String peerUsername = fromUsername == null ? "" : fromUsername.trim();
        int port = resolveLanPort();
        if (port <= 0) {
            Joinify.LOGGER.warn("WS tunnel open {} ignored: no active LAN port", connId);
            JoinifySocketClient.sendWsTunnelClose(peerUsername, connId);
            return;
        }
        TunnelConnection conn = new TunnelConnection(connId, peerUsername, true);
        if (TUNNELS.putIfAbsent(connId, conn) != null) {
            return;
        }
        EXECUTOR.execute(() -> runHostTunnel(conn, port));
    }

    /**
     * Client side: open local ServerSocket, register tunnel with Host, and
     * return the local "127.0.0.1:<port>" address for Minecraft to join.
     */
    public static String openClientTunnel(String hostUsername) {
        String host = hostUsername == null ? "" : hostUsername.trim();
        if (host.isEmpty()) {
            return null;
        }
        ServerSocket serverSocket = null;
        try {
            serverSocket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
            serverSocket.setSoTimeout(LOCAL_ACCEPT_TIMEOUT_MS);
            int localPort = serverSocket.getLocalPort();
            String connId = UUID.randomUUID().toString();

            TunnelConnection conn = new TunnelConnection(connId, host, false);
            conn.serverSocket = serverSocket;
            if (TUNNELS.putIfAbsent(connId, conn) != null) {
                closeQuietly(serverSocket);
                return null;
            }
            if (!JoinifySocketClient.sendWsTunnelOpen(host, connId)) {
                TUNNELS.remove(connId);
                conn.markClosed();
                return null;
            }
            EXECUTOR.execute(() -> runClientTunnel(conn));
            return "127.0.0.1:" + localPort;
        } catch (Exception e) {
            closeQuietly(serverSocket);
            Joinify.LOGGER.warn("WS tunnel open failed for {}: {}", host, e.toString());
            return null;
        }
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
            Joinify.LOGGER.warn("WS tunnel {} received invalid base64 data", connId);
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
    }

    private static void closeHostTunnels() {
        for (TunnelConnection conn : new ArrayList<>(TUNNELS.values())) {
            if (conn.hostSide) {
                closeLocal(conn.connId, true);
            }
        }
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

    private static void runHostTunnel(TunnelConnection conn, int port) {
        try {
            conn.socket.connect(new InetSocketAddress("127.0.0.1", port), CONNECT_TIMEOUT_MS);
            conn.socket.setTcpNoDelay(true);
            OutputStream out = conn.socket.getOutputStream();
            conn.attachOutput(out);
            readLoop(conn, conn.socket.getInputStream());
        } catch (Exception e) {
            if (!conn.closed) {
                Joinify.LOGGER.warn("WS tunnel {} host error: {}", conn.connId, e.toString());
            }
        } finally {
            closeLocal(conn.connId, true);
        }
    }

    private static void runClientTunnel(TunnelConnection conn) {
        try {
            Socket localClient = conn.serverSocket.accept();
            if (!conn.attachSocket(localClient)) {
                closeQuietly(localClient);
                return;
            }
            localClient.setTcpNoDelay(true);
            OutputStream out = localClient.getOutputStream();
            conn.attachOutput(out);
            readLoop(conn, localClient.getInputStream());
        } catch (SocketTimeoutException e) {
            Joinify.LOGGER.warn("WS tunnel {} timed out waiting for local Minecraft client", conn.connId);
        } catch (Exception e) {
            if (!conn.closed) {
                Joinify.LOGGER.warn("WS tunnel {} client error: {}", conn.connId, e.toString());
            }
        } finally {
            closeLocal(conn.connId, true);
        }
    }

    private static void readLoop(TunnelConnection conn, InputStream in) throws IOException {
        byte[] buffer = new byte[READ_BUFFER_SIZE];
        int read;
        while (!conn.closed && (read = in.read(buffer)) != -1) {
            if (read == 0) {
                continue;
            }
            byte[] chunk = new byte[read];
            System.arraycopy(buffer, 0, chunk, 0, read);
            String base64 = Base64.getEncoder().encodeToString(chunk);
            JoinifySocketClient.sendWsTunnelData(conn.peerUsername, conn.connId, base64);
        }
    }

    private static void closeLocal(String connId, boolean notifyPeer) {
        if (connId == null || connId.isEmpty()) {
            return;
        }
        TunnelConnection conn = TUNNELS.remove(connId);
        if (conn == null) {
            return;
        }
        conn.markClosed();
        if (notifyPeer) {
            JoinifySocketClient.sendWsTunnelClose(conn.peerUsername, connId);
        }
    }

    private static void closeQuietly(ServerSocket socket) {
        if (socket == null) {
            return;
        }
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }

    private static void closeQuietly(Socket socket) {
        if (socket == null) {
            return;
        }
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }

    private static final class TunnelConnection {
        final String connId;
        final String peerUsername;
        final boolean hostSide;
        final Object writeLock = new Object();
        final Deque<byte[]> pendingWrites = new ArrayDeque<>();
        volatile Socket socket;
        volatile ServerSocket serverSocket;
        volatile boolean closed = false;
        private OutputStream out;

        TunnelConnection(String connId, String peerUsername, boolean hostSide) {
            this.connId = connId;
            this.peerUsername = peerUsername;
            this.hostSide = hostSide;
            this.socket = hostSide ? new Socket() : null;
        }

        boolean attachSocket(Socket accepted) {
            synchronized (writeLock) {
                if (closed) {
                    return false;
                }
                this.socket = accepted;
                return true;
            }
        }

        void attachOutput(OutputStream out) {
            synchronized (writeLock) {
                if (closed) {
                    closeQuietly(socket);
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
                    closeQuietly(socket);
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
                    closeQuietly(socket);
                }
            }
        }

        void markClosed() {
            synchronized (writeLock) {
                closed = true;
                pendingWrites.clear();
                out = null;
            }
            closeQuietly(serverSocket);
            closeQuietly(socket);
        }
    }
}
