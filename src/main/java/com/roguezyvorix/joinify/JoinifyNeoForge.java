package com.roguezyvorix.joinify;

//? if neoforge {
/*import com.roguezyvorix.joinify.client.JoinifyKeybinds;
import com.roguezyvorix.joinify.ui.screen.JoinifyScreen;
import com.roguezyvorix.joinify.ui.toast.JoinifyToastManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

@Mod(value = Joinify.MOD_ID, dist = Dist.CLIENT)
public class JoinifyNeoForge {
    public JoinifyNeoForge(IEventBus modBus) {
        JoinifyBootstrap.init();
        modBus.addListener(this::onRegisterKeyMappings);
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
        NeoForge.EVENT_BUS.addListener(this::onScreenKeyPressedPost);
        NeoForge.EVENT_BUS.addListener(this::onScreenMouseReleasedPost);
        Joinify.LOGGER.info("Joinify client initialized ({} / neoforge)", Joinify.VERSION);
    }

    private void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(JoinifyKeybinds.OPEN);
    }

    private void onClientTick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        JoinifyKeybinds.tick(client);
        JoinifyBootstrap.clientTick(client);
    }

    private void onScreenKeyPressedPost(ScreenEvent.KeyPressed.Post event) {
        if (event.getKeyCode() == GLFW.GLFW_KEY_Y) {
            JoinifyToastManager.acceptInviteShortcut();
        }
        //? if >=1.21.9 {
        boolean openKey = JoinifyKeybinds.OPEN.matches(event.getKeyEvent());
        //?} else
        //boolean openKey = JoinifyKeybinds.OPEN.matches(event.getKeyCode(), event.getScanCode());
        if (event.getScreen() instanceof TitleScreen && openKey) {
            Minecraft.getInstance().setScreen(new JoinifyScreen(event.getScreen()));
        }
    }

    private void onScreenMouseReleasedPost(ScreenEvent.MouseButtonReleased.Post event) {
        JoinifyToastManager.handleClick(event.getMouseX(), event.getMouseY(), event.getScreen().width, event.getScreen().height);
    }
}*/
//?}
