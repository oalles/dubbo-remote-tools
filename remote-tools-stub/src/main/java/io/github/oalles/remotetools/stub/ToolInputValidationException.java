package io.github.oalles.remotetools.stub;

final class ToolInputValidationException extends RuntimeException {
    ToolInputValidationException(String message) {
        super(message);
    }

    ToolInputValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}
