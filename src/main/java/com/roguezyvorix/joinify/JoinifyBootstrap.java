package com.roguezyvorix.joinify;

import com.roguezyvorix.joinify.auth.AuthManager;
import com.roguezyvorix.joinify.net.JoinifyAutoHost;
import com.roguezyvorix.joinify.net.JoinifySocketClient;
import com.roguezyvorix.joinify.net.WsTunnelManager;
import com.roguezyvorix.joinify.skin.JoinifySkinLibrary;
import com.roguezyvorix.joinify.skin.JoinifySkinManager;
import com.roguezyvorix.joinify.ui.toast.JoinifyToastManager;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

import java.io.File;

public final class JoinifyBootstrap {
    private static boolean inviteKeyWasDown = false;
    private static boolean localSkinApplied = false;
    private static int localSkinApplyAttempts = 0;

    private JoinifyBootstrap() {
    }

    public static void init() {
        JoinifySocketClient.init();
        WsTunnelManager.init();
        AuthManager.init();
        // Best-effort early apply (will retry on tick if username not ready yet).
        tryApplyLocalActiveSkin(Minecraft.getInstance());
    }

    public static void clientTick(Minecraft client) {
        if (!localSkinApplied && localSkinApplyAttempts < 200) {
            localSkinApplied = tryApplyLocalActiveSkin(client);
            localSkinApplyAttempts++;
        }
        JoinifyAutoHost.tickClient(client);
        if (client.screen != null) {
            inviteKeyWasDown = false;
            return;
        }
        //? if >=1.21.11 {
        boolean down = GLFW.glfwGetKey(client.getWindow().handle(), GLFW.GLFW_KEY_Y) == GLFW.GLFW_PRESS;
        //?} else {
        /*boolean down = GLFW.glfwGetKey(client.getWindow().getWindow(), GLFW.GLFW_KEY_Y) == GLFW.GLFW_PRESS;*/
        //?}
        if (down && !inviteKeyWasDown) {
            JoinifyToastManager.acceptInviteShortcut();
        }
        inviteKeyWasDown = down;
    }

    /**
     * Applies the locally equipped wardrobe skin (if any) so it persists across restarts.
     * Safe to call multiple times.
     */
    public static boolean tryApplyLocalActiveSkin(Minecraft client) {
        try {
            String username = null;
            if (client != null && client.getUser() != null) {
                username = client.getUser().getName();
            }
            if ((username == null || username.isBlank())) {
                username = AuthManager.getUsername();
            }
            if (username == null || username.isBlank()) {
                return false;
            }

            JoinifySkinLibrary.SkinEntry active = JoinifySkinLibrary.getActiveSkin();
            if (active == null) {
                return false;
            }
            File file = JoinifySkinLibrary.resolveFile(active);
            if (file == null || !file.isFile()) {
                return false;
            }
            JoinifySkinManager.ValidationResult vr = JoinifySkinManager.validateAndEncodeFile(file);
            if (!vr.valid) {
                return false;
            }
            boolean applied = JoinifySkinManager.applySkin(username, vr.base64, active.safeModel());
            if (applied) {
                Joinify.LOGGER.info("Joinify: applied local equipped skin '{}' for {}", active.name, username);
            }
            return applied;
        } catch (Throwable t) {
            Joinify.LOGGER.warn("Joinify: failed to apply local equipped skin ({})", t.toString());
            return false;
        }
    }
}
