package com.smooththai.client;

/**
 * Small bridge between the loader-agnostic client code in {@code common} and the loader it runs
 * on. Implemented once in the Fabric and once in the NeoForge source set.
 */
public interface PlatformAdapter {

    /** Lower-case loader name, matching the keys in {@code downloads.json} ("fabric"/"neoforge"). */
    String loaderName();

    /** Whether a mod with the given id is currently loaded. */
    boolean isModLoaded(String modId);
}
