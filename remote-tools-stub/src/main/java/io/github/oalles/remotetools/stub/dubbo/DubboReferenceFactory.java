package io.github.oalles.remotetools.stub.dubbo;

import io.github.oalles.remotetools.core.ToolDescriptor;
import org.apache.dubbo.config.ReferenceConfig;
import org.apache.dubbo.rpc.service.GenericService;

import java.util.Objects;

/**
 * Factory for creating Dubbo ReferenceConfig<GenericService> and keys for caches.
 */
public final class DubboReferenceFactory {
    private DubboReferenceFactory() {
    }

    public static ReferenceConfig<GenericService> buildReference(ToolDescriptor.InvokeInfo info, int defaultTimeoutMs) {
        ReferenceConfig<GenericService> reference = new ReferenceConfig<>();
        reference.setInterface(info.interfaceName());
        reference.setGeneric("true");
        if (info.group() != null) {
            reference.setGroup(info.group());
        }
        if (info.version() != null) {
            reference.setVersion(info.version());
        }
        int timeout = info.timeoutMs() == null ? defaultTimeoutMs : info.timeoutMs();
        reference.setTimeout(timeout);
        return reference;
    }

    public static String keyFor(ToolDescriptor.InvokeInfo info) {
        return info.interfaceName()
                + "|"
                + Objects.toString(info.group(), "")
                + "|"
                + Objects.toString(info.version(), "");
    }
}
