package io.github.oalles.remotetools.provider.starter;

import io.github.oalles.remotetools.core.ToolCatalogCodec;
import io.github.oalles.remotetools.provider.ToolCatalogState;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Optional HTTP endpoint that serves the latest published tool catalog.
 */
@RestController
@RequestMapping("/tools")
public class ToolCatalogEndpointController {

    private final ToolCatalogState state;
    private final ToolCatalogCodec codec;

    public ToolCatalogEndpointController(ToolCatalogState state, ToolCatalogCodec codec) {
        this.state = state;
        this.codec = codec;
    }

    @GetMapping(value = "/catalog", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> catalog() {
        return state.latest()
                .map(doc -> ResponseEntity.ok(codec.write(doc)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).body("{}"));
    }
}
