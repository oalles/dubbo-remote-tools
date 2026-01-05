package io.github.oalles.remotetools.stub;

import com.alibaba.nacos.api.naming.NamingService;
import com.alibaba.nacos.api.naming.pojo.Instance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Discovers provider instances via Nacos Naming and subscribes to their catalogs.
 */
public final class NacosProviderDiscoveryService {
    private static final Logger logger = LoggerFactory.getLogger(NacosProviderDiscoveryService.class);

    private final NamingService namingService;
    private final NacosToolCatalogSubscriberService subscriberService;
    private final RemoteToolCatalog catalog;
    private final String discoveryServiceName;
    private final String group;
    private final Set<String> knownApps = ConcurrentHashMap.newKeySet();

    public NacosProviderDiscoveryService(
            NamingService namingService,
            NacosToolCatalogSubscriberService subscriberService,
            RemoteToolCatalog catalog,
            String discoveryServiceName,
            String group
    ) {
        this.namingService = namingService;
        this.subscriberService = subscriberService;
        this.catalog = catalog;
        this.discoveryServiceName = discoveryServiceName;
        this.group = group;
    }

    public void start() {
        try {
            namingService.subscribe(discoveryServiceName, group, event -> refreshInstances());
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to subscribe to Nacos naming", ex);
        }
        refreshInstances();
    }

    public void refreshInstances() {
        List<Instance> instances;
        try {
            instances = namingService.getAllInstances(discoveryServiceName, group);
        } catch (Exception ex) {
            logger.warn("Failed to fetch instances from Nacos naming", ex);
            return;
        }
        Map<String, CatalogRef> refsByApp = new HashMap<>();
        for (Instance instance : instances) {
            String appName = instance.getMetadata().get("remoteTools.app");
            String catalogRef = instance.getMetadata().get("tools.catalogRef");
            if (appName == null || catalogRef == null) {
                continue;
            }
            refsByApp.put(appName, parseCatalogRef(catalogRef));
        }
        Set<String> currentApps = new HashSet<>(refsByApp.keySet());
        for (Map.Entry<String, CatalogRef> entry : refsByApp.entrySet()) {
            CatalogRef ref = entry.getValue();
            subscriberService.subscribe(entry.getKey(), ref.dataId(), ref.group());
        }
        Set<String> removedApps = new HashSet<>(knownApps);
        removedApps.removeAll(currentApps);
        for (String removedApp : removedApps) {
            subscriberService.unsubscribe(removedApp);
            knownApps.remove(removedApp);
        }
        knownApps.addAll(currentApps);
    }

    private CatalogRef parseCatalogRef(String catalogRef) {
        int split = catalogRef.indexOf('/');
        if (split <= 0 || split == catalogRef.length() - 1) {
            return new CatalogRef(group, catalogRef);
        }
        String refGroup = catalogRef.substring(0, split);
        String dataId = catalogRef.substring(split + 1);
        return new CatalogRef(refGroup, dataId);
    }

    private record CatalogRef(String group, String dataId) {
    }
}
