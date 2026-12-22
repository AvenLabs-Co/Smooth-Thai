package com.smooththai.mixin1201;

import com.smooththai.client.FontRepository;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.Resource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Makes the selected on-demand font (stored under {@code config/smooththai/fonts/}) visible to
 * {@link MultiPackResourceManager}. The font files need three resource locations:
 * {@code minecraft:font/<id>.ttf} for the vanilla TrueType provider, and
 * {@code minecraft:textures/font/<id>.ttf} plus {@code .ttf.json} for Caxton. They are served
 * only when the font is the currently selected, installed font.
 */
@Mixin(MultiPackResourceManager.class)
public abstract class LocalFontResourceMixin {

    @Inject(method = "getResource", at = @At("HEAD"), cancellable = true)
    private void smooththai$localFontResource(ResourceLocation location,
                                              CallbackInfoReturnable<Optional<Resource>> cir) {
        Resource local = FontRepository.localResource(location);
        if (local != null) {
            cir.setReturnValue(Optional.of(local));
        }
    }

    @Inject(method = "getResourceStack", at = @At("HEAD"), cancellable = true)
    private void smooththai$localFontResourceStack(ResourceLocation location,
                                                   CallbackInfoReturnable<List<Resource>> cir) {
        Resource local = FontRepository.localResource(location);
        if (local != null) {
            cir.setReturnValue(List.of(local));
        }
    }

    @Inject(method = "listResourceStacks", at = @At("RETURN"))
    private void smooththai$listLocalFontStacks(String path, Predicate<ResourceLocation> filter,
                                                CallbackInfoReturnable<Map<ResourceLocation, List<Resource>>> cir) {
        Map<ResourceLocation, List<Resource>> stacks = cir.getReturnValue();
        if (stacks == null) {
            return;
        }
        for (Map.Entry<ResourceLocation, Resource> entry : FontRepository.localResources(path).entrySet()) {
            if (filter.test(entry.getKey())) {
                stacks.put(entry.getKey(), List.of(entry.getValue()));
            }
        }
    }

    @Inject(method = "listResources", at = @At("RETURN"))
    private void smooththai$listLocalFontResources(String path, Predicate<ResourceLocation> filter,
                                                   CallbackInfoReturnable<Map<ResourceLocation, Resource>> cir) {
        Map<ResourceLocation, Resource> resources = cir.getReturnValue();
        if (resources == null) {
            return;
        }
        for (Map.Entry<ResourceLocation, Resource> entry : FontRepository.localResources(path).entrySet()) {
            if (filter.test(entry.getKey())) {
                resources.put(entry.getKey(), entry.getValue());
            }
        }
    }
}
