package io.github.oalles.remotetools.stub.util;

import io.github.oalles.remotetools.core.util.JacksonUtils;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Type;

/**
 * Default ToolResultConverter backed by JacksonUtils.
 */
public final class JacksonToolResultConverter implements ToolResultConverter {
    @Override
    public String convert(@Nullable Object result, @Nullable Type returnType) {
        if (result == null) {
            return "{}";
        }
        if (result instanceof String resultString) {
            return resultString;
        }
        return JacksonUtils.toJson(result);
    }
}
