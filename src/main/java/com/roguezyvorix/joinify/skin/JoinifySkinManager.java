package com.roguezyvorix.joinify.skin;

import com.mojang.blaze3d.platform.NativeImage;
import com.roguezyvorix.joinify.Joinify;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;

//? if >=1.21.9 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;*/
//?}

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class JoinifySkinManager {
    public static final int MAX_SKIN_BASE64_LENGTH = 16 * 1024;
    public static final int MAX_PNG_BYTES = 16 * 1024;
    private static final byte[] PNG_SIGNATURE = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    private static final Map<String, SkinEntry> SKINS = new ConcurrentHashMap<>();

    private JoinifySkinManager() {
    }

    private static final class SkinEntry {
        final String username;
        final String skinBase64;
        final String skinModel;
        final Object textureId;

        SkinEntry(String username, String skinBase64, String skinModel, Object textureId) {
            this.username = username;
            this.skinBase64 = skinBase64;
            this.skinModel = skinModel;
            this.textureId = textureId;
        }
    }

    public static final class ValidationResult {
        public final boolean valid;
        public final String base64;
        public final String errorKey;

        private ValidationResult(boolean valid, String base64, String errorKey) {
            this.valid = valid;
            this.base64 = base64;
            this.errorKey = errorKey;
        }

        public static ValidationResult ok(String base64) {
            return new ValidationResult(true, base64, "");
        }

        public static ValidationResult error(String errorKey) {
            return new ValidationResult(false, "", errorKey);
        }
    }

    public static ValidationResult validateAndEncodeFile(File file) {
        if (file == null || !file.isFile()) {
            return ValidationResult.error("joinify.skin.error.file");
        }
        if (!file.getName().toLowerCase(Locale.ROOT).endsWith(".png")) {
            return ValidationResult.error("joinify.skin.error.format");
        }
        if (file.length() <= 0 || file.length() > MAX_PNG_BYTES) {
            return ValidationResult.error("joinify.skin.error.size");
        }
        byte[] bytes;
        try {
            bytes = Files.readAllBytes(file.toPath());
        } catch (IOException e) {
            return ValidationResult.error("joinify.skin.error.file");
        }
        return validateAndEncodeBytes(bytes);
    }

    public static ValidationResult validateAndEncodeBytes(byte[] bytes) {
        if (bytes == null || bytes.length <= 0 || bytes.length > MAX_PNG_BYTES) {
            return ValidationResult.error("joinify.skin.error.size");
        }
        if (!hasPngSignature(bytes)) {
            return ValidationResult.error("joinify.skin.error.format");
        }
        if (!hasSupportedDimensions(bytes)) {
            return ValidationResult.error("joinify.skin.error.dimensions");
        }
        String encoded = Base64.getEncoder().encodeToString(bytes);
        if (encoded.length() > MAX_SKIN_BASE64_LENGTH) {
            return ValidationResult.error("joinify.skin.error.size");
        }
        return ValidationResult.ok(encoded);
    }

    private static boolean hasPngSignature(byte[] bytes) {
        if (bytes == null || bytes.length < PNG_SIGNATURE.length) {
            return false;
        }
        for (int i = 0; i < PNG_SIGNATURE.length; i++) {
            if (bytes[i] != PNG_SIGNATURE[i]) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasSupportedDimensions(byte[] bytes) {
        if (bytes == null || bytes.length < 24) {
            return false;
        }
        boolean ihdr = bytes[12] == 'I' && bytes[13] == 'H' && bytes[14] == 'D' && bytes[15] == 'R';
        if (!ihdr) {
            return false;
        }
        int width = ((bytes[16] & 0xFF) << 24) | ((bytes[17] & 0xFF) << 16) | ((bytes[18] & 0xFF) << 8) | (bytes[19] & 0xFF);
        int height = ((bytes[20] & 0xFF) << 24) | ((bytes[21] & 0xFF) << 16) | ((bytes[22] & 0xFF) << 8) | (bytes[23] & 0xFF);
        return width == 64 && (height == 64 || height == 32);
    }

    public static boolean applySkin(String username, String skinBase64, String skinModel) {
        if (username == null || username.isBlank()) {
            return false;
        }
        String cleanBase64 = skinBase64 == null ? "" : skinBase64.trim();
        if (cleanBase64.isEmpty()) {
            clearSkin(username);
            return true;
        }
        if (cleanBase64.length() > MAX_SKIN_BASE64_LENGTH) {
            return false;
        }
        if (cleanBase64.length() % 4 != 0 || !cleanBase64.matches("[A-Za-z0-9+/]+={0,2}")) {
            return false;
        }

        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(cleanBase64);
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (bytes.length > MAX_PNG_BYTES || !hasPngSignature(bytes) || !hasSupportedDimensions(bytes)) {
            return false;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc == null) {
            return false;
        }
        if (!mc.isSameThread()) {
            mc.execute(() -> applySkin(username, cleanBase64, skinModel));
            return true;
        }

        NativeImage image;
        try {
            //? if <=1.18.2 {
            /*image = NativeImage.read(new java.io.ByteArrayInputStream(bytes));*/
            //?} else {
            image = NativeImage.read(bytes);
            //?}
        } catch (IOException e) {
            return false;
        }
        int width = image.getWidth();
        int height = image.getHeight();
        if (width != 64 || (height != 64 && height != 32)) {
            image.close();
            return false;
        }

        String cleanName = username.trim();
        String key = normalizeKey(cleanName);
        String model = "slim".equalsIgnoreCase(skinModel) ? "slim" : "default";
        String safePath = key.replaceAll("[^a-z0-9_./-]", "_");

        //? if >=1.21.9 {
        Identifier textureId = Identifier.tryBuild(Joinify.MOD_ID, "skins/" + safePath);
        //?} else if <=1.18.2 {
        /*ResourceLocation textureId = new ResourceLocation(Joinify.MOD_ID, "skins/" + safePath);*/
        //?} else {
        /*ResourceLocation textureId = ResourceLocation.tryBuild(Joinify.MOD_ID, "skins/" + safePath);*/
        //?}
        if (textureId == null) {
            image.close();
            return false;
        }

        SkinEntry oldEntry = SKINS.get(key);
        if (oldEntry != null && oldEntry.textureId != null) {
            releaseTexture(mc, oldEntry.textureId);
        }

        DynamicTexture texture;
        //? if >=1.21.9 {
        texture = new DynamicTexture(() -> "joinify-skin-" + key, image);
        //?} else {
        /*texture = new DynamicTexture(image);*/
        //?}
        mc.getTextureManager().register(textureId, texture);
        SKINS.put(key, new SkinEntry(cleanName, cleanBase64, model, textureId));
        return true;
    }

    public static void clearSkin(String username) {
        if (username == null || username.isBlank()) {
            return;
        }
        String key = normalizeKey(username);
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && !mc.isSameThread()) {
            mc.execute(() -> clearSkin(username));
            return;
        }
        SkinEntry removed = SKINS.remove(key);
        if (removed != null && removed.textureId != null && mc != null) {
            releaseTexture(mc, removed.textureId);
        }
    }

    private static void releaseTexture(Minecraft mc, Object textureId) {
        try {
            TextureManager textureManager = mc.getTextureManager();
            //? if >=1.21.9 {
            Identifier id = (Identifier) textureId;
            //?} else {
            /*ResourceLocation id = (ResourceLocation) textureId;*/
            //?}
            if (textureManager.getTexture(id) != null) {
                textureManager.release(id);
            }
        } catch (Exception e) {
            Joinify.LOGGER.warn("Joinify skin: gagal melepas tekstur ({})", e.toString());
        }
    }

    public static boolean hasSkin(String username) {
        return username != null && SKINS.containsKey(normalizeKey(username));
    }

    public static String getSkinModel(String username) {
        SkinEntry entry = getEntry(username);
        return entry == null ? "default" : entry.skinModel;
    }

    public static String getSkinBase64(String username) {
        SkinEntry entry = getEntry(username);
        return entry == null ? "" : entry.skinBase64;
    }

    //? if >=1.21.9 {
    public static Identifier getTextureId(String username) {
        SkinEntry entry = getEntry(username);
        return entry == null ? null : (Identifier) entry.textureId;
    }
    //?} else {
    /*public static ResourceLocation getTextureId(String username) {
        SkinEntry entry = getEntry(username);
        return entry == null ? null : (ResourceLocation) entry.textureId;
    }*/
    //?}

    private static SkinEntry getEntry(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        return SKINS.get(normalizeKey(username));
    }

    private static String normalizeKey(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }
}
