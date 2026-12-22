package com.smooththai.client;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionSerializer;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.server.packs.resources.Resource;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Synthetic {@link PackResources} passed as the source of resources created for downloaded
 * fonts. The pack never implements a real pack stack itself; the mixin
 * {@code LocalFontResourceMixin} injects its resources into {@code MultiPackResourceManager}.
 */
public final class LocalFontPack implements PackResources {

    public static final LocalFontPack INSTANCE = new LocalFontPack();

    private static final PackLocationInfo LOCATION = new PackLocationInfo(
            "smooththai_local_fonts",
            Component.literal("SmoothThai downloaded fonts"),
            PackSource.BUILT_IN,
            Optional.empty());

    private LocalFontPack() {
    }

    @Override
    public IoSupplier<InputStream> getRootResource(String... path) {
        return null;
    }

    @Override
    public IoSupplier<InputStream> getResource(PackType type, ResourceLocation location) {
        if (type != PackType.CLIENT_RESOURCES) {
            return null;
        }
        Resource resource = FontRepository.localResource(location);
        if (resource == null) {
            return null;
        }
        return () -> resource.open();
    }

    @Override
    public void listResources(PackType type, String namespace, String path, ResourceOutput output) {
        if (type != PackType.CLIENT_RESOURCES || !"minecraft".equals(namespace)) {
            return;
        }
        for (Map.Entry<ResourceLocation, Resource> entry : FontRepository.localResources(path).entrySet()) {
            ResourceLocation location = entry.getKey();
            if (!namespace.equals(location.getNamespace())) {
                continue;
            }
            Resource resource = entry.getValue();
            output.accept(location, () -> resource.open());
        }
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        return type == PackType.CLIENT_RESOURCES ? Set.of("minecraft") : Set.of();
    }

    @Override
    public <T> T getMetadataSection(MetadataSectionSerializer<T> serializer) throws IOException {
        return null;
    }

    @Override
    public PackLocationInfo location() {
        return LOCATION;
    }

    @Override
    public void close() {
    }
}
