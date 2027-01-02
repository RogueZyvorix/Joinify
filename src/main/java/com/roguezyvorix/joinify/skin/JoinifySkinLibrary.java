package com.roguezyvorix.joinify.skin;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.roguezyvorix.joinify.Joinify;
import net.minecraft.client.Minecraft;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class JoinifySkinLibrary {
    public static final String FOLDER_NAME = "joinify_skins";
    private static final String INDEX_FILE = "skins.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final List<SkinEntry> ENTRIES = new ArrayList<>();
    private static boolean loaded = false;
    private static String activeSkinId = "";

    private JoinifySkinLibrary() {
    }

    public static final class SkinEntry {
        public String id;
        public String name;
        public String fileName;
        public String model; // "default" | "slim"

        public SkinEntry() {
        }

        public SkinEntry(String id, String name, String fileName, String model) {
            this.id = id;
            this.name = name;
            this.fileName = fileName;
            this.model = model;
        }

        public String safeModel() {
            return "slim".equalsIgnoreCase(model) ? "slim" : "default";
        }

        public boolean isSlim() {
            return "slim".equalsIgnoreCase(model);
        }
    }

    public static synchronized List<SkinEntry> list() {
        ensureLoaded();
        return Collections.unmodifiableList(new ArrayList<>(ENTRIES));
    }

    public static synchronized String getActiveSkinId() {
        ensureLoaded();
        return activeSkinId == null ? "" : activeSkinId;
    }

    public static synchronized void setActiveSkinId(String id) {
        ensureLoaded();
        String next = id == null ? "" : id.trim();
        if (!next.equals(activeSkinId)) {
            activeSkinId = next;
            save();
        } else {
            // still persist if file didn't have it? ensure save called by caller when needed
            activeSkinId = next;
        }
    }

    public static synchronized void setActiveSkinIdAndSave(String id) {
        ensureLoaded();
        activeSkinId = id == null ? "" : id.trim();
        save();
    }

    public static synchronized SkinEntry getActiveSkin() {
        ensureLoaded();
        return getById(activeSkinId);
    }

    public static synchronized SkinEntry findBySkinData(String base64, String model) {
        ensureLoaded();
        if (base64 == null || base64.isEmpty()) return null;
        String wantModel = "slim".equalsIgnoreCase(model) ? "slim" : "default";
        for (SkinEntry entry : ENTRIES) {
            File file = resolveFile(entry);
            if (file == null || !file.isFile()) continue;
            JoinifySkinManager.ValidationResult vr = JoinifySkinManager.validateAndEncodeFile(file);
            if (!vr.valid) continue;
            if (base64.equals(vr.base64) && wantModel.equals(entry.safeModel())) {
                return entry;
            }
        }
        return null;
    }

    public static synchronized SkinEntry getById(String id) {
        ensureLoaded();
        if (id == null) return null;
        for (SkinEntry entry : ENTRIES) {
            if (id.equals(entry.id)) {
                return entry;
            }
        }
        return null;
    }

    public static synchronized void reload() {
        loaded = false;
        ENTRIES.clear();
        activeSkinId = "";
        ensureLoaded();
    }

    public static synchronized SkinEntry addSkin(File sourcePng, String model) {
        ensureLoaded();
        if (sourcePng == null || !sourcePng.isFile()) {
            return null;
        }
        if (!sourcePng.getName().toLowerCase(Locale.ROOT).endsWith(".png")) {
            return null;
        }
        JoinifySkinManager.ValidationResult validation = JoinifySkinManager.validateAndEncodeFile(sourcePng);
        if (!validation.valid) {
            return null;
        }

        File dir = getSkinsDirectory();
        if (!dir.exists() && !dir.mkdirs()) {
            return null;
        }

        String id = UUID.randomUUID().toString().replace("-", "");
        String baseName = stripExtension(sourcePng.getName());
        String safeBase = sanitizeFileBase(baseName);
        if (safeBase.isEmpty()) {
            safeBase = "skin";
        }
        String fileName = safeBase + "-" + id.substring(0, 8) + ".png";
        File target = new File(dir, fileName);
        try {
            Files.copy(sourcePng.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            Joinify.LOGGER.warn("Joinify wardrobe: gagal menyalin skin: {}", e.toString());
            return null;
        }

        String displayName = baseName.trim();
        if (displayName.isEmpty()) {
            displayName = "Skin";
        }
        SkinEntry entry = new SkinEntry(id, displayName, fileName, "slim".equalsIgnoreCase(model) ? "slim" : "default");
        ENTRIES.add(0, entry);
        save();
        return entry;
    }

    public static synchronized boolean deleteSkin(String id) {
        ensureLoaded();
        SkinEntry target = null;
        for (SkinEntry entry : ENTRIES) {
            if (entry.id != null && entry.id.equals(id)) {
                target = entry;
                break;
            }
        }
        if (target == null) {
            return false;
        }
        ENTRIES.remove(target);
        File file = resolveFile(target);
        if (file != null && file.exists()) {
            try {
                Files.deleteIfExists(file.toPath());
            } catch (IOException e) {
                Joinify.LOGGER.warn("Joinify wardrobe: gagal menghapus file skin: {}", e.toString());
            }
        }
        if (id != null && id.equals(activeSkinId)) {
            activeSkinId = "";
        }
        save();
        return true;
    }

    public static synchronized void updateModel(String id, String model) {
        ensureLoaded();
        SkinEntry entry = getById(id);
        if (entry == null) return;
        entry.model = "slim".equalsIgnoreCase(model) ? "slim" : "default";
        save();
    }

    public static synchronized void rename(String id, String name) {
        ensureLoaded();
        SkinEntry entry = getById(id);
        if (entry == null) return;
        String trimmed = name == null ? "" : name.trim();
        if (!trimmed.isEmpty()) {
            entry.name = trimmed;
            save();
        }
    }

    public static synchronized SkinEntry addSkinFromBase64(String id, String name, String base64, String model) {
        ensureLoaded();
        if (base64 == null || base64.isBlank()) return null;
        JoinifySkinManager.ValidationResult vr = JoinifySkinManager.validateAndEncodeBytes(decodeBase64(base64));
        if (!vr.valid) return null;

        File dir = getSkinsDirectory();
        if (!dir.exists() && !dir.mkdirs()) return null;

        String safeId = (id == null || id.isBlank()) ? UUID.randomUUID().toString().replace("-", "") : sanitizeId(id);
        String safeBase = sanitizeFileBase(name == null ? "skin" : name);
        if (safeBase.isEmpty()) safeBase = "skin";
        String fileName = safeBase + "-" + (safeId.length() > 8 ? safeId.substring(0, 8) : safeId) + ".png";
        File target = new File(dir, fileName);
        try {
            Files.write(target.toPath(), decodeBase64(base64));
        } catch (IOException e) {
            Joinify.LOGGER.warn("Joinify wardrobe: gagal menulis skin dari server: {}", e.toString());
            return null;
        }

        // replace existing same id
        ENTRIES.removeIf(e -> safeId.equals(e.id));
        String displayName = (name == null || name.trim().isEmpty()) ? "Skin" : name.trim();
        SkinEntry entry = new SkinEntry(safeId, displayName, fileName, "slim".equalsIgnoreCase(model) ? "slim" : "default");
        ENTRIES.add(0, entry);
        save();
        return entry;
    }

    public static synchronized void replaceFromServer(List<SkinEntry> serverSkins, String activeIdFromServer) {
        ensureLoaded();
        File dir = getSkinsDirectory();
        if (!dir.exists()) dir.mkdirs();

        List<SkinEntry> next = new ArrayList<>();
        for (SkinEntry s : serverSkins) {
            if (s == null || s.id == null || s.id.isBlank()) continue;
            String safeId = sanitizeId(s.id);
            String baseName = (s.name == null || s.name.trim().isEmpty()) ? "Skin" : s.name.trim();
            String safeBase = sanitizeFileBase(baseName);
            if (safeBase.isEmpty()) safeBase = "skin";
            String fileName = safeBase + "-" + (safeId.length() > 8 ? safeId.substring(0, 8) : safeId) + ".png";

            File target = new File(dir, fileName);
            // s.fileName is used here as a carrier for base64 when coming from server sync
            String base64 = s.fileName;
            byte[] bytes = decodeBase64(base64);
            JoinifySkinManager.ValidationResult vr = JoinifySkinManager.validateAndEncodeBytes(bytes);
            if (!vr.valid) continue;
            try {
                Files.write(target.toPath(), bytes);
            } catch (IOException e) {
                continue;
            }
            next.add(new SkinEntry(safeId, baseName, fileName, "slim".equalsIgnoreCase(s.model) ? "slim" : "default"));
        }

        ENTRIES.clear();
        ENTRIES.addAll(next);
        activeSkinId = activeIdFromServer == null ? "" : sanitizeId(activeIdFromServer);
        // if active id not present, clear
        if (getById(activeSkinId) == null) {
            activeSkinId = ENTRIES.isEmpty() ? "" : ENTRIES.get(0).id;
        }
        save();
    }

    private static String sanitizeId(String id) {
        String raw = id == null ? "" : id.trim();
        String cleaned = raw.replaceAll("[^a-zA-Z0-9_-]", "");
        if (cleaned.isEmpty()) cleaned = UUID.randomUUID().toString().replace("-", "");
        return cleaned.length() > 64 ? cleaned.substring(0, 64) : cleaned;
    }

    private static byte[] decodeBase64(String base64) {
        if (base64 == null || base64.isBlank()) return new byte[0];
        try {
            return Base64.getDecoder().decode(base64.trim());
        } catch (IllegalArgumentException e) {
            return new byte[0];
        }
    }

    public static File resolveFile(SkinEntry entry) {
        if (entry == null || entry.fileName == null || entry.fileName.isBlank()) {
            return null;
        }
        File dir = getSkinsDirectory();
        File file = new File(dir, entry.fileName);
        try {
            String dirPath = dir.getCanonicalPath();
            String filePath = file.getCanonicalPath();
            if (!filePath.startsWith(dirPath)) {
                return null;
            }
        } catch (IOException e) {
            return null;
        }
        return file;
    }

    public static File getSkinsDirectory() {
        Minecraft mc = Minecraft.getInstance();
        File base = mc != null && mc.gameDirectory != null ? mc.gameDirectory : new File(".");
        File dir = new File(base, FOLDER_NAME);
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }

    private static void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        ENTRIES.clear();
        File dir = getSkinsDirectory();
        File index = new File(dir, INDEX_FILE);
        if (index.isFile()) {
            try {
                String json = Files.readString(index.toPath(), StandardCharsets.UTF_8);
                JsonElement root = JsonParser.parseString(json);
                if (root.isJsonArray()) {
                    readArray(root.getAsJsonArray());
                } else if (root.isJsonObject()) {
                    JsonObject obj = root.getAsJsonObject();
                    if (obj.has("skins") && obj.get("skins").isJsonArray()) {
                        readArray(obj.getAsJsonArray("skins"));
                    }
                    activeSkinId = getString(obj, "activeSkinId");
                }
            } catch (Exception e) {
                Joinify.LOGGER.warn("Joinify wardrobe: gagal membaca skins.json: {}", e.toString());
            }
        }

        // Backward-compat: import loose PNGs in folder not yet indexed
        importLoosePngs(dir);
        // Drop entries whose files are missing
        ENTRIES.removeIf(entry -> {
            File f = resolveFile(entry);
            return f == null || !f.isFile();
        });
    }

    private static void readArray(JsonArray arr) {
        for (JsonElement el : arr) {
            if (!el.isJsonObject()) continue;
            JsonObject o = el.getAsJsonObject();
            String id = getString(o, "id");
            String name = getString(o, "name");
            String fileName = getString(o, "fileName");
            String model = getString(o, "model");
            if (fileName.isEmpty()) continue;
            if (id.isEmpty()) id = UUID.randomUUID().toString().replace("-", "");
            if (name.isEmpty()) name = stripExtension(fileName);
            ENTRIES.add(new SkinEntry(id, name, fileName, "slim".equalsIgnoreCase(model) ? "slim" : "default"));
        }
    }

    private static void importLoosePngs(File dir) {
        File[] files = dir.listFiles((d, name) -> name.toLowerCase(Locale.ROOT).endsWith(".png"));
        if (files == null || files.length == 0) return;
        for (File file : files) {
            String fn = file.getName();
            boolean known = false;
            for (SkinEntry entry : ENTRIES) {
                if (fn.equalsIgnoreCase(entry.fileName)) {
                    known = true;
                    break;
                }
            }
            if (known) continue;
            // only import if it looks like a valid skin
            JoinifySkinManager.ValidationResult vr = JoinifySkinManager.validateAndEncodeFile(file);
            if (!vr.valid) continue;
            String id = UUID.randomUUID().toString().replace("-", "");
            String name = stripExtension(fn);
            ENTRIES.add(new SkinEntry(id, name, fn, "default"));
        }
        // save if we imported anything
        save();
    }

    private static void save() {
        File dir = getSkinsDirectory();
        File index = new File(dir, INDEX_FILE);
        JsonArray arr = new JsonArray();
        for (SkinEntry entry : ENTRIES) {
            JsonObject o = new JsonObject();
            o.addProperty("id", entry.id);
            o.addProperty("name", entry.name);
            o.addProperty("fileName", entry.fileName);
            o.addProperty("model", entry.safeModel());
            arr.add(o);
        }
        JsonObject root = new JsonObject();
        root.add("skins", arr);
        if (activeSkinId != null && !activeSkinId.isBlank()) {
            root.addProperty("activeSkinId", activeSkinId);
        }
        try {
            Files.writeString(index.toPath(), GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Joinify.LOGGER.warn("Joinify wardrobe: gagal menyimpan skins.json: {}", e.toString());
        }
    }

    private static String getString(JsonObject obj, String key) {
        if (obj == null || key == null || !obj.has(key) || obj.get(key).isJsonNull()) {
            return "";
        }
        try {
            return obj.get(key).getAsString();
        } catch (Exception e) {
            return "";
        }
    }

    private static String stripExtension(String name) {
        if (name == null) return "";
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private static String sanitizeFileBase(String name) {
        if (name == null) return "";
        String lowered = name.trim().toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lowered.length() && sb.length() < 32; i++) {
            char c = lowered.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-' || c == '_') {
                sb.append(c);
            } else if (c == ' ' || c == '.') {
                sb.append('-');
            }
        }
        String out = sb.toString();
        while (out.startsWith("-")) out = out.substring(1);
        while (out.endsWith("-")) out = out.substring(0, out.length() - 1);
        return out;
    }
}
