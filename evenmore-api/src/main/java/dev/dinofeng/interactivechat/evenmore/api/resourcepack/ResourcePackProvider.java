package dev.dinofeng.interactivechat.evenmore.api.resourcepack;

import java.io.File;
import java.util.Collections;
import java.util.List;

/**
 * Pluggable source of custom resource packs to load automatically into DiscordAddon rendering.
 */
public interface ResourcePackProvider {

    String getId();

    boolean isAvailable();

    /** Returns local resource pack zip files or unpacked resource pack directories to load. */
    default List<File> getLocalPacks() {
        return Collections.emptyList();
    }

    /** Optional direct URL to download a resource pack from if no local pack is used. */
    default String getPackUrl() {
        return null;
    }

}
