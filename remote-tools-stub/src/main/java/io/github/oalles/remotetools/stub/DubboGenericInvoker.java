package io.github.oalles.remotetools.stub;

import io.github.oalles.remotetools.core.ToolDescriptor;
import io.github.oalles.remotetools.stub.dubbo.DubboReferenceFactory;
import org.apache.dubbo.config.ReferenceConfig;
import org.apache.dubbo.rpc.RpcContext;
import org.apache.dubbo.rpc.service.GenericService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Performs Dubbo GenericService invocations with cached references and attachments handling.
 */
public final class DubboGenericInvoker {
    private static final Logger logger = LoggerFactory.getLogger(DubboGenericInvoker.class);

    private final ConcurrentMap<String, ReferenceConfig<GenericService>> referenceCache = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, Set<String>> refsByProvider = new ConcurrentHashMap<>();
    private final int defaultTimeoutMs;

    public DubboGenericInvoker(int defaultTimeoutMs) {
        this.defaultTimeoutMs = defaultTimeoutMs;
    }

    public void registerDescriptorProvider(ToolDescriptor descriptor, String providerApp) {
        ToolDescriptor.InvokeInfo invokeInfo = descriptor.invoke();
        if (invokeInfo == null) {
            return;
        }
        String key = DubboReferenceFactory.keyFor(invokeInfo);
        refsByProvider.computeIfAbsent(providerApp, app -> ConcurrentHashMap.newKeySet()).add(key);
    }

    public void removeReferencesForProvider(String providerApp) {
        Set<String> keys = refsByProvider.remove(providerApp);
        if (keys == null || keys.isEmpty()) {
            return;
        }
        for (String key : keys) {
            ReferenceConfig<GenericService> reference = referenceCache.remove(key);
            if (reference != null) {
                try {
                    reference.destroy();
                } catch (Exception ex) {
                    logger.warn("Failed to destroy ReferenceConfig for key {}", key, ex);
                }
            }
        }
    }

    public Object invoke(ToolDescriptor descriptor, Object[] args, Map<String, String> attachments) {
        ToolDescriptor.InvokeInfo invokeInfo = descriptor.invoke();
        if (invokeInfo == null) {
            throw new IllegalStateException("Tool invocation metadata is not available");
        }
        ReferenceConfig<GenericService> reference = referenceCache.computeIfAbsent(
                DubboReferenceFactory.keyFor(invokeInfo),
                key -> DubboReferenceFactory.buildReference(invokeInfo, defaultTimeoutMs)
        );
        GenericService service = reference.get();

        /*
         * RpcContext and attachments (explanation):
         *
         * - RpcContext is a thread-local structure used by Dubbo to propagate metadata
         *   (attachments) along the RPC invocation. Attachments are a Map<String,String>
         *   sent to the Dubbo server and can carry identity, tracing, or ad-hoc data
         *   without changing the method signature.
         *
         * - Important: RpcContext is thread-local. This means:
         *    * The attachments seen by the invocation are those of the calling thread.
         *    * There is no global atomicity across threads: each thread has its own RpcContext.
         *
         * - The invoker should:
         *    1) snapshot (defensively copy) the current attachments from the caller thread
         *       before modifying them for the invocation.
         *    2) set the invocation-specific attachments.
         *    3) invoke GenericService.$invoke(...)
         *    4) restore the previous attachments in a finally block (again with a defensive copy)
         *       to avoid leaving invocation attachments in the caller thread context.
         *
         * - Limitations and notes:
         *    * The implementation assumes synchronous invocation (same thread invokes and restores).
         *    * If asynchronous invocation or thread pools are introduced, explicit context
         *      propagation is required.
         */
        Map<String, String> previousAttachments = Map.of();
        try {
            Map<String, String> current = RpcContext.getContext().getAttachments();
            if (current != null && !current.isEmpty()) {
                previousAttachments = new HashMap<>(current);
            }
        } catch (Exception ex) {
            logger.debug("Failed to snapshot RpcContext attachments; continuing with empty snapshot", ex);
        }

        try {
            if (attachments != null && !attachments.isEmpty()) {
                RpcContext.getContext().setAttachments(new HashMap<>(attachments));
            }
            return service.$invoke(
                    invokeInfo.methodName(),
                    invokeInfo.paramTypes().toArray(String[]::new),
                    args
            );
        } catch (Exception ex) {
            logger.warn("Dubbo generic invocation failed for {}.{}", invokeInfo.interfaceName(), invokeInfo.methodName(), ex);
            throw ex;
        } finally {
            try {
                RpcContext.getContext().setAttachments(new HashMap<>(previousAttachments));
            } catch (Exception restoreEx) {
                logger.warn("Failed to restore RpcContext attachments after invocation for {}.{}",
                        invokeInfo.interfaceName(), invokeInfo.methodName(), restoreEx);
            }
        }
    }
}
