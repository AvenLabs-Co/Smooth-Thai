package com.smooththai.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.smooththai.Constants;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bundled copy of {@code assets/smooththai/downloads.json}: the list of downloadable fonts and
 * Caxton artifacts, with their SHA-256 checksums. The actual binaries live on GitHub and are
 * fetched on demand, keeping the mod jar small.
 */
public final class DownloadManifest {

    private static final String RESOURCE = "/assets/smooththai/downloads.json";
    private static DownloadManifest instance;

    public record FontEntry(String id, String file, long size, String sha256) {
    }

    public record Artifact(String file, long size, String sha256) {
    }

    private final String fontBaseUrl;
    private final String caxtonBaseUrl;
    private final String caxtonTechJson;
    private final Map<String, FontEntry> fonts;
    private final Map<String, Artifact> caxton;
    private final String caxtonVersion;

    private DownloadManifest(JsonObject root) {
        this.fontBaseUrl = string(root, "font_base_url");
        this.caxtonBaseUrl = string(root, "caxton_base_url");
        JsonObject techJson = root.getAsJsonObject("caxton_tech_json");
        this.caxtonTechJson = techJson == null
                ? "{\"tech\":\"msdf\",\"shrinkage\":32.0,\"margin\":4,\"range\":4,\"invert\":null}"
                : new GsonBuilder().serializeNulls().create().toJson(techJson);

        Map<String, FontEntry> fontMap = new LinkedHashMap<>();
        JsonElement fontsElement = root.get("fonts");
        if (fontsElement != null && fontsElement.isJsonArray()) {
            for (JsonElement element : fontsElement.getAsJsonArray()) {
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject object = element.getAsJsonObject();
                String id = string(object, "id");
                if (id.isEmpty()) {
                    continue;
                }
                fontMap.put(id, new FontEntry(
                        id,
                        string(object, "file"),
                        longValue(object, "size"),
                        string(object, "sha256")));
            }
        }
        this.fonts = Collections.unmodifiableMap(fontMap);

        JsonObject caxtonObject = root.getAsJsonObject("caxton");
        this.caxtonVersion = string(caxtonObject, "version");
        Map<String, Artifact> caxtonMap = new LinkedHashMap<>();
        if (caxtonObject != null) {
            for (Map.Entry<String, JsonElement> entry : caxtonObject.entrySet()) {
                String loader = entry.getKey();
                if ("version".equals(loader) || !entry.getValue().isJsonObject()) {
                    continue;
                }
                JsonObject object = entry.getValue().getAsJsonObject();
                String file = string(object, "file");
                if (!file.isEmpty()) {
                    caxtonMap.put(loader, new Artifact(
                            file,
                            longValue(object, "size"),
                            string(object, "sha256")));
                }
            }
        }
        this.caxton = Collections.unmodifiableMap(caxtonMap);
    }

    public static synchronized DownloadManifest get() {
        if (instance == null) {
            try (InputStream in = DownloadManifest.class.getResourceAsStream(RESOURCE)) {
                if (in == null) {
                    throw new IllegalStateException("Missing bundled resource " + RESOURCE);
                }
                JsonObject root = JsonParser.parseReader(
                        new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                instance = new DownloadManifest(root);
            } catch (Exception e) {
                Constants.LOG.error("SmoothThai: could not read the download manifest {}", RESOURCE, e);
                instance = new DownloadManifest(new JsonObject());
            }
        }
        return instance;
    }

    public String fontBaseUrl() {
        return fontBaseUrl;
    }

    /** Empty when the manifest could not be read. */
    public Map<String, FontEntry> fonts() {
        return fonts;
    }

    public FontEntry font(String id) {
        return fonts.get(id);
    }

    public String fontUrl(FontEntry entry) {
        return fontBaseUrl + entry.file();
    }

    public String caxtonBaseUrl() {
        return caxtonBaseUrl;
    }

    public String caxtonVersion() {
        return caxtonVersion;
    }

    public Artifact caxtonArtifact(String loader) {
        return caxton.get(loader);
    }

    public String caxtonUrl(Artifact artifact) {
        return caxtonBaseUrl + artifact.file();
    }

    public String caxtonTechJson() {
        return caxtonTechJson;
    }

    private static String string(JsonObject object, String key) {
        JsonElement element = object == null ? null : object.get(key);
        return element != null && element.isJsonPrimitive() ? element.getAsString() : "";
    }

    private static long longValue(JsonObject object, String key) {
        JsonElement element = object == null ? null : object.get(key);
        return element != null && element.isJsonPrimitive() ? element.getAsLong() : -1L;
    }
}
