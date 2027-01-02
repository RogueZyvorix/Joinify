package com.roguezyvorix.joinify;

//? if forge && >=1.20.1 {
/*import com.roguezyvorix.joinify.client.JoinifyKeybinds;
import com.roguezyvorix.joinify.ui.screen.JoinifyScreen;
import com.roguezyvorix.joinify.ui.toast.JoinifyToastManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.lwjgl.glfw.GLFW;

@Mod(Joinify.MOD_ID)
public class JoinifyForge {
    public JoinifyForge() {
        if (FMLEnvironment.dist != Dist.CLIENT) {
            return;
        }
        JoinifyBootstrap.init();
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::onRegisterKeyMappings);
        MinecraftForge.EVENT_BUS.addListener(this::onClientTick);
        MinecraftForge.EVENT_BUS.addListener(this::onScreenKeyPressedPost);
        MinecraftForge.EVENT_BUS.addListener(this::onScreenMouseReleasedPost);
        Joinify.LOGGER.info("Joinify client initialized ({} / forge)", Joinify.VERSION);
    }

    private void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(JoinifyKeybinds.OPEN);
    }

    private void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        JoinifyKeybinds.tick(client);
        JoinifyBootstrap.clientTick(client);
    }

    private void onScreenKeyPressedPost(ScreenEvent.KeyPressed.Post event) {
        if (event.getKeyCode() == GLFW.GLFW_KEY_Y) {
            JoinifyToastManager.acceptInviteShortcut();
        }
        if (event.getScreen() instanceof TitleScreen && JoinifyKeybinds.OPEN.matches(event.getKeyCode(), event.getScanCode())) {
            Minecraft.getInstance().setScreen(new JoinifyScreen(event.getScreen()));
        }
    }

    private void onScreenMouseReleasedPost(ScreenEvent.MouseButtonReleased.Post event) {
        if (JoinifyToastManager.handleClick(event.getMouseX(), event.getMouseY(), event.getScreen().width, event.getScreen().height)) {
            event.setCanceled(true);
        }
    }
}*/
//?}

//? if forge && <1.20.1 {
/*import com.roguezyvorix.joinify.client.JoinifyKeybinds;
import com.roguezyvorix.joinify.ui.screen.JoinifyScreen;
import com.roguezyvorix.joinify.ui.toast.JoinifyToastManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ClientRegistry;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.lwjgl.glfw.GLFW;

@Mod(Joinify.MOD_ID)
public class JoinifyForge {
    public JoinifyForge() {
        if (FMLEnvironment.dist != Dist.CLIENT) {
            return;
        }
        JoinifyBootstrap.init();
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::onClientSetup);
        MinecraftForge.EVENT_BUS.addListener(this::onClientTick);
        MinecraftForge.EVENT_BUS.addListener(this::onScreenKeyPressedPost);
        MinecraftForge.EVENT_BUS.addListener(this::onScreenMouseReleasedPost);
        Joinify.LOGGER.info("Joinify client initialized ({} / forge)", Joinify.VERSION);
    }

    private void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ClientRegistry.registerKeyBinding(JoinifyKeybinds.OPEN));
    }

    private void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        JoinifyKeybinds.tick(client);
        JoinifyBootstrap.clientTick(client);
    }

    private void onScreenKeyPressedPost(ScreenEvent.KeyboardKeyPressedEvent.Post event) {
        if (event.getKeyCode() == GLFW.GLFW_KEY_Y) {
            JoinifyToastManager.acceptInviteShortcut();
        }
        if (event.getScreen() instanceof TitleScreen && JoinifyKeybinds.OPEN.matches(event.getKeyCode(), event.getScanCode())) {
            Minecraft.getInstance().setScreen(new JoinifyScreen(event.getScreen()));
        }
    }

    private void onScreenMouseReleasedPost(ScreenEvent.MouseReleasedEvent.Post event) {
        if (JoinifyToastManager.handleClick(event.getMouseX(), event.getMouseY(), event.getScreen().width, event.getScreen().height)) {
            event.setCanceled(true);
        }
    }
}*/
//?}
