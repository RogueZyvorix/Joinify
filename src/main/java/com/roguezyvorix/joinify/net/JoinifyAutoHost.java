package com.roguezyvorix.joinify.net;

import com.roguezyvorix.joinify.Joinify;
import com.roguezyvorix.joinify.ui.screen.JoinifyHostModalScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.server.IntegratedServer;

public final class JoinifyAutoHost {
    private static volatile Pending pendingAutoHost = null;

    private static final class Pending {
        final int gameModeIndex;
        final boolean allowCheats;
        final boolean onlineMode;
        final int port;

        Pending(int gameModeIndex, boolean allowCheats, boolean onlineMode, int port) {
            this.gameModeIndex = gameModeIndex;
            this.allowCheats = allowCheats;
            this.onlineMode = onlineMode;
            this.port = port;
        }
    }

    private JoinifyAutoHost() {
    }

    public static synchronized void setPending(int gameModeIndex, boolean allowCheats, boolean onlineMode, int port, boolean openInviteAfterLoad) {
        pendingAutoHost = new Pending(gameModeIndex, allowCheats, onlineMode, port);
    }

    public static boolean isPending() {
        return pendingAutoHost != null;
    }

    public static synchronized void clear() {
        pendingAutoHost = null;
    }

    // Kept for compatibility if called, but main flow is handled in tickClient.
    public static synchronized void onServerStarted(IntegratedServer server) {
        // no-op: handled in tickClient per flow requirements
    }

    public static void tickClient(Minecraft mc) {
        Pending pending = pendingAutoHost;
        if (pending == null) {
            return;
        }
        if (mc == null || mc.level == null || mc.player == null) {
            return;
        }
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        // Wait until we're actually in-game (no loading screen)
        if (mc.screen != null) {
            return;
        }

        synchronized (JoinifyAutoHost.class) {
            if (pendingAutoHost == null) {
                return;
            }
            pendingAutoHost = null;
        }

        try {
            if (!server.isPublished()) {
                server.setUsesAuthentication(pending.onlineMode);
                boolean ok = server.publishServer(indexToGameMode(pending.gameModeIndex), pending.allowCheats, pending.port);
                if (!ok) {
                    Joinify.LOGGER.warn("Joinify auto-host: publishServer failed on port {}", pending.port);
                    return;
                }
                Joinify.LOGGER.info("Joinify auto-host: LAN published on port {}", pending.port);
            }
            WsTunnelManager.setActiveLanPort(server.getPort());
            JoinifySocketClient.connectIfNeeded();

            mc.execute(() -> {
                if (mc.level != null && mc.player != null) {
                    mc.setScreen(new JoinifyHostModalScreen(new PauseScreen(true)));
                }
            });
        } catch (Exception e) {
            Joinify.LOGGER.warn("Joinify auto-host: failed: {}", e.toString());
        }
    }

    private static net.minecraft.world.level.GameType indexToGameMode(int index) {
        return switch (index) {
            case 1 -> net.minecraft.world.level.GameType.CREATIVE;
            case 2 -> net.minecraft.world.level.GameType.ADVENTURE;
            case 3 -> net.minecraft.world.level.GameType.SPECTATOR;
            default -> net.minecraft.world.level.GameType.SURVIVAL;
        };
    }
}
