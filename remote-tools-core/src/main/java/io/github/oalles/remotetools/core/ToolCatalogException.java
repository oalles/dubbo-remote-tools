package io.github.oalles.remotetools.core;

/**
 * Runtime exception for tool catalog serialization or parsing failures.
 */
public class ToolCatalogException extends RuntimeException {
    public ToolCatalogException(String message, Throwable cause) {
        super(message, cause);
    }
}
