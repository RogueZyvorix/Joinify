package com.roguezyvorix.joinify.skin;

import com.roguezyvorix.joinify.Joinify;
import net.minecraft.client.Minecraft;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.io.File;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Locale;

public final class SkinFilePicker {
    public static final String FALLBACK_FOLDER_NAME = "joinify_skins";

    private SkinFilePicker() {
    }

    public static File getFallbackDirectory(Minecraft mc) {
        File base = mc != null && mc.gameDirectory != null ? mc.gameDirectory : new File(".");
        File dir = new File(base, FALLBACK_FOLDER_NAME);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    public static File pickSkinFile(Minecraft mc) {
        File fallbackDir = getFallbackDirectory(mc);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer filters = stack.mallocPointer(1);
            filters.put(0, stack.UTF8("*.png"));
            filters.flip();
            String result = TinyFileDialogs.tinyfd_openFileDialog(
                    "Select Minecraft Skin PNG (64x64 / 64x32)",
                    fallbackDir.getAbsolutePath(),
                    filters,
                    "PNG (*.png)",
                    false
            );
            if (result == null || result.isBlank()) {
                return null;
            }
            File chosen = new File(result.trim());
            if (chosen.isFile() && chosen.getName().toLowerCase(Locale.ROOT).endsWith(".png")) {
                return chosen;
            }
            return null;
        } catch (Throwable t) {
            Joinify.LOGGER.warn("Joinify skin: file dialog tidak tersedia ({}), memakai folder fallback {}", t.toString(), fallbackDir.getAbsolutePath());
            return findFallbackSkin(fallbackDir);
        }
    }

    public static File findFallbackSkin(File fallbackDir) {
        if (fallbackDir == null || !fallbackDir.isDirectory()) {
            return null;
        }
        File[] files = fallbackDir.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".png"));
        if (files == null || files.length == 0) {
            return null;
        }
        Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed().thenComparing(File::getName));
        return files[0];
    }
}
