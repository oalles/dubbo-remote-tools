package io.github.oalles.remotetools.stub;

import io.github.oalles.remotetools.core.ToolDescriptor;
import io.github.oalles.remotetools.core.ToolNameUtils;
import io.github.oalles.remotetools.core.util.ErrorEnvelopeUtils;
import io.github.oalles.remotetools.stub.util.JacksonToolResultConverter;
import io.github.oalles.remotetools.stub.util.ToolCallbackUtils;
import io.github.oalles.remotetools.stub.util.ToolContextToAttachmentsConverter;
import io.github.oalles.remotetools.stub.util.ToolResultConverter;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.execution.ToolCallResultConverter;
import org.springframework.ai.tool.execution.ToolExecutionException;
import org.springframework.ai.tool.metadata.ToolMetadata;

import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * ToolCallback implementation that invokes remote Dubbo tools.
 * Defaults preserve prior behavior, returning an error envelope JSON on failures.
 * ToolContext is required only when the descriptor includes the {@code requires-tool-context} tag.
 */
public final class RemoteDubboToolCallback implements ToolCallback {
    private static final Logger logger = LoggerFactory.getLogger(RemoteDubboToolCallback.class);
    private static final ToolContextToAttachmentsConverter DEFAULT_CONTEXT_CONVERTER =
            ToolCallbackUtils::extractAttachments;
    private static final ToolResultConverter DEFAULT_RESULT_CONVERTER = new JacksonToolResultConverter();
    private static final String REQUIRED_TOOL_CONTEXT_TAG = "requires-tool-context";

    private final ToolDescriptor descriptor;
    private final ToolDefinition toolDefinition;
    private final ToolArgsMapper argsMapper;
    private final DubboGenericInvoker invoker;
    private final ToolContextToAttachmentsConverter contextConverter;
    private final ToolResultConverter resultConverter;
    private final boolean requiresToolContext;
    private final boolean throwOnError;
    private final ToolMetadata toolMetadata;
    private final ToolCallResultConverter toolCallResultConverter;

    private RemoteDubboToolCallback(Builder builder) {
        this.descriptor = Objects.requireNonNull(builder.descriptor, "descriptor");
        this.argsMapper = Objects.requireNonNull(builder.argsMapper, "argsMapper");
        this.invoker = Objects.requireNonNull(builder.invoker, "invoker");
        this.contextConverter = builder.contextConverter == null
                ? DEFAULT_CONTEXT_CONVERTER
                : builder.contextConverter;
        this.resultConverter = builder.resultConverter == null
                ? DEFAULT_RESULT_CONVERTER
                : builder.resultConverter;
        Function<ToolDescriptor, String> nameResolver = builder.toolNameResolver == null
                ? ToolDescriptor::toolName
                : builder.toolNameResolver;
        this.toolDefinition = ToolDefinition.builder()
                .name(nameResolver.apply(descriptor))
                .description(descriptor.description())
                .inputSchema(descriptor.inputSchema().toString())
                .build();
        this.requiresToolContext = requiresToolContext(descriptor);
        this.throwOnError = builder.throwOnError;
        this.toolMetadata = builder.toolMetadata == null
                ? ToolMetadata.builder().build()
                : builder.toolMetadata;
        if (builder.toolCallResultConverter != null) {
            this.toolCallResultConverter = builder.toolCallResultConverter;
        } else {
            this.toolCallResultConverter = new ToolCallResultConverter() {
                @Override
                public String convert(@Nullable Object result, @Nullable Type returnType) {
                    return resultConverter.convert(result, returnType);
                }
            };
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    private static boolean requiresToolContext(ToolDescriptor descriptor) {
        List<String> tags = descriptor.tags();
        if (tags == null || tags.isEmpty()) {
            return false;
        }
        for (String tag : tags) {
            if (REQUIRED_TOOL_CONTEXT_TAG.equalsIgnoreCase(tag)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public ToolDefinition getToolDefinition() {
        return toolDefinition;
    }

    public ToolMetadata getToolMetadata() {
        return toolMetadata;
    }

    @Override
    public String call(@Nullable String toolInput) {
        return call(toolInput, null);
    }

    @Override
    public String call(@Nullable String toolInput, @Nullable ToolContext toolContext) {
        validateContextIfRequired(toolContext);
        if (toolInput == null || toolInput.isBlank()) {
            logger.debug("Tool input is null/empty for {}; using empty JSON object", descriptor.toolName());
            toolInput = "{}";
        }
        logger.debug("Starting remote invocation of tool {}", descriptor.toolName());
        try {
            ToolDescriptor.InvokeInfo invokeInfo = descriptor.invoke();
            if (invokeInfo == null || invokeInfo.interfaceName().isBlank() || invokeInfo.methodName().isBlank()) {
                return errorEnvelope(new IllegalStateException("Tool invocation metadata is not available"));
            }
            Object[] args = argsMapper.map(toolInput, descriptor);
            Map<String, String> attachments = contextConverter.convert(toolContext);
            Object result = invoker.invoke(descriptor, args, attachments);
            String converted = toolCallResultConverter.convert(result, null);
            logger.debug("Successful remote invocation of tool {}", descriptor.toolName());
            return converted;
        } catch (Exception ex) {
            if (ex instanceof ToolInputValidationException validationException) {
                logger.debug("Tool input validation failed for {}: {}", descriptor.toolName(), validationException.getMessage());
                return ErrorEnvelopeUtils.validationErrorEnvelope(validationException.getMessage(), descriptor);
            }
            if (throwOnError) {
                throw new ToolExecutionException(getToolDefinition(), ex);
            }
            logger.warn("Remote tool invocation failed for {}", descriptor.toolName(), ex);
            return errorEnvelope(ex);
        }
    }

    private void validateContextIfRequired(@Nullable ToolContext toolContext) {
        if (!requiresToolContext) {
            return;
        }
        if (toolContext == null) {
            throw new IllegalArgumentException("ToolContext is required for tool " + descriptor.toolName());
        }
    }

    private String errorEnvelope(Exception ex) {
        return ErrorEnvelopeUtils.toErrorEnvelopeJson(ex, descriptor);
    }

    public static final class Builder {
        private ToolDescriptor descriptor;
        private ToolArgsMapper argsMapper;
        private DubboGenericInvoker invoker;
        private ToolContextToAttachmentsConverter contextConverter;
        private ToolResultConverter resultConverter;
        private Function<ToolDescriptor, String> toolNameResolver;
        private boolean throwOnError;
        private ToolMetadata toolMetadata;
        private ToolCallResultConverter toolCallResultConverter;

        private Builder() {
        }

        public Builder descriptor(ToolDescriptor descriptor) {
            this.descriptor = descriptor;
            return this;
        }

        public Builder argsMapper(ToolArgsMapper argsMapper) {
            this.argsMapper = argsMapper;
            return this;
        }

        public Builder invoker(DubboGenericInvoker invoker) {
            this.invoker = invoker;
            return this;
        }

        /**
         * Override the default ToolContext to attachment conversion (must be thread-safe).
         */
        public Builder contextConverter(ToolContextToAttachmentsConverter contextConverter) {
            this.contextConverter = contextConverter;
            return this;
        }

        /**
         * Override the default result converter (JacksonToolResultConverter) (must be thread-safe).
         */
        public Builder resultConverter(ToolResultConverter resultConverter) {
            this.resultConverter = resultConverter;
            return this;
        }

        /**
         * Override the Spring ToolCallResultConverter (must be thread-safe).
         */
        public Builder toolCallResultConverter(ToolCallResultConverter toolCallResultConverter) {
            this.toolCallResultConverter = toolCallResultConverter;
            return this;
        }

        /**
         * Provide ToolMetadata to expose via getToolMetadata().
         */
        public Builder toolMetadata(ToolMetadata toolMetadata) {
            this.toolMetadata = toolMetadata;
            return this;
        }

        /**
         * Override the display name used by the ToolDefinition.
         */
        public Builder toolNameResolver(Function<ToolDescriptor, String> toolNameResolver) {
            this.toolNameResolver = toolNameResolver;
            return this;
        }

        /**
         * Apply the standard &lt;providerApp&gt;::&lt;toolName&gt; prefix for display names.
         */
        public Builder prefixedToolName(String providerApp) {
            return toolNameResolver(descriptor -> ToolNameUtils.prefixedToolName(providerApp, descriptor.toolName()));
        }

        /**
         * When enabled, rethrow invocation exceptions instead of returning an error envelope.
         */
        public Builder throwOnError(boolean throwOnError) {
            this.throwOnError = throwOnError;
            return this;
        }

        public RemoteDubboToolCallback build() {
            return new RemoteDubboToolCallback(this);
        }
    }
}
