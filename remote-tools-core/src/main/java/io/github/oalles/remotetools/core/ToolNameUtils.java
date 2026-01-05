package io.github.oalles.remotetools.core;

import org.springframework.util.StringUtils;

/**
 * Helper utilities for naming conventions used by tool callbacks.
 */
public final class ToolNameUtils {

    public static final String SEPARATOR = "--";

    private ToolNameUtils() {
    }

    /**
     * Builds a prefixed tool name using the convention &lt;providerApp&gt;::&lt;toolName&gt;.
     *
     * @param providerApp provider application name (optional)
     * @param toolName canonical tool name
     * @return prefixed display name
     */
    public static String prefixedToolName(String providerApp, String toolName) {
        String app = StringUtils.hasText(providerApp) ? providerApp : "unknown";
        return app + SEPARATOR + toolName;
    }

    /**
     * Returns the original tool name from a prefixed display name.
     *
     * @param prefixed prefixed display name
     * @return original tool name
     */
    public static String originalToolName(String prefixed) {
        int idx = prefixed.indexOf(SEPARATOR);
        return idx < 0 ? prefixed : prefixed.substring(idx + SEPARATOR.length());
    }
}
