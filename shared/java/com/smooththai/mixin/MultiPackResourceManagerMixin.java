package com.smooththai.mixin;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.smooththai.Constants;
import com.smooththai.config.SmoothThaiConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.Resource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Rewrites {@code minecraft:font/default.json} while the resource manager hands out font
 * definitions, so the bundled Thai font follows the player's configured font and scale.
 *
 * <p>Vanilla always merges every resource of a font definition found in the pack stack, which
 * means the mod's definition is concatenated with the vanilla one and ends up loading the
 * fallback providers twice. Emitting a single synthesised resource both applies the changes and
 * avoids that duplicate work.</p>
 */
@Mixin(MultiPackResourceManager.class)
public class MultiPackResourceManagerMixin {

    private static final ResourceLocation SMOOTHTHAI_FONT =
            ResourceLocation.fromNamespaceAndPath("minecraft", "font/default.json");
    private static final String FONT_MARKER = "noto_sans_thai.ttf";
    private static final String[] CAXTON_STYLES = {"regular", "bold", "italic", "bold_italic"};

    @Inject(method = "listResourceStacks", at = @At("RETURN"), cancellable = true)
    private void smooththai$applyFont(String path, Predicate<ResourceLocation> filter,
                                      CallbackInfoReturnable<Map<ResourceLocation, List<Resource>>> cir) {
        Map<ResourceLocation, List<Resource>> stacks = cir.getReturnValue();
        if (stacks == null) {
            return;
        }

        List<Resource> stack = stacks.get(SMOOTHTHAI_FONT);
        if (stack == null || stack.isEmpty()) {
            return;
        }

        double scale = SmoothThaiConfig.getFontScale();
        String fileName = SmoothThaiConfig.fontFile();
        // Versions with on-demand fonts report the selected font as unavailable until it has been
        // downloaded. In that case keep the vanilla fallback providers and drop the custom ones,
        // so the game renders with the vanilla font instead of logging a failed font load.
        String availableFile = SmoothThaiConfig.isFontFileAvailable(fileName) ? fileName : null;
        for (Resource resource : stack) {
            byte[] original = readAll(resource);
            if (original == null || indexOf(original, FONT_MARKER) < 0) {
                continue;
            }

            byte[] modified = rewriteFont(original, scale, availableFile);
            if (modified == null) {
                return;
            }

            Map<ResourceLocation, List<Resource>> replacement = new HashMap<>(stacks);
            List<Resource> single = new ArrayList<>(1);
            single.add(new Resource(resource.source(), () -> new ByteArrayInputStream(modified)));
            replacement.put(SMOOTHTHAI_FONT, single);
            cir.setReturnValue(replacement);
            return;
        }
    }

    private static byte[] rewriteFont(byte[] original, double scale, String fileName) {
        try {
            JsonObject root = JsonParser.parseString(new String(original, StandardCharsets.UTF_8)).getAsJsonObject();
            rewriteVanillaProviders(root.getAsJsonArray("providers"), scale, fileName);
            rewriteCaxtonProviders(root.getAsJsonArray("caxton_providers"), scale, fileName);
            return root.toString().getBytes(StandardCharsets.UTF_8);
        } catch (Exception e) {
            Constants.LOG.warn("SmoothThai: could not apply font settings, leaving font untouched", e);
            return null;
        }
    }

    private static void rewriteVanillaProviders(JsonArray providers, double scale, String fileName) {
        if (providers == null) {
            return;
        }
        for (int i = providers.size() - 1; i >= 0; i--) {
            JsonElement element = providers.get(i);
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject provider = element.getAsJsonObject();
            if (!"ttf".equals(stringOrEmpty(provider, "type"))) {
                continue;
            }
            if (fileName == null) {
                providers.remove(i);
                continue;
            }
            provider.addProperty("file", "minecraft:" + fileName);
            if (provider.has("size")) {
                provider.addProperty("size", provider.get("size").getAsDouble() * scale);
            }
        }
    }

    private static void rewriteCaxtonProviders(JsonArray providers, double scale, String fileName) {
        if (providers == null) {
            return;
        }
        for (int i = providers.size() - 1; i >= 0; i--) {
            JsonElement element = providers.get(i);
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject provider = element.getAsJsonObject();
            if (!"caxton".equals(stringOrEmpty(provider, "type"))) {
                continue;
            }
            if (fileName == null) {
                providers.remove(i);
                continue;
            }
            for (String style : CAXTON_STYLES) {
                JsonElement styleElement = provider.get(style);
                if (styleElement == null || !styleElement.isJsonObject()) {
                    continue;
                }
                JsonObject styleObject = styleElement.getAsJsonObject();
                styleObject.addProperty("file", "minecraft:" + fileName);
                double base = styleObject.has("scale_factor") ? styleObject.get("scale_factor").getAsDouble() : 1.0;
                styleObject.addProperty("scale_factor", base * scale);
            }
        }
    }

    private static String stringOrEmpty(JsonObject object, String key) {
        JsonElement element = object.get(key);
        return element != null && element.isJsonPrimitive() ? element.getAsString() : "";
    }

    private static byte[] readAll(Resource resource) {
        try (InputStream in = resource.open()) {
            return in.readAllBytes();
        } catch (Exception e) {
            return null;
        }
    }

    private static int indexOf(byte[] data, String needle) {
        byte[] target = needle.getBytes(StandardCharsets.UTF_8);
        outer:
        for (int i = 0; i + target.length <= data.length; i++) {
            for (int j = 0; j < target.length; j++) {
                if (data[i + j] != target[j]) {
                    continue outer;
                }
            }
            return i;
        }
        return -1;
    }
}
