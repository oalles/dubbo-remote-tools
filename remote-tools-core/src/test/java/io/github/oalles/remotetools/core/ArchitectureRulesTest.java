package io.github.oalles.remotetools.core;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class ArchitectureRulesTest {

    @Test
    void coreDoesNotReferenceProviderOrStubPackages() throws IOException {
        Path sourceRoot = Path.of("src/main/java/io/github/oalles/remotetools/core");
        assertThat(sourceRoot).exists();
        try (var stream = Files.walk(sourceRoot)) {
            boolean hasForbiddenImport = stream
                    .filter(path -> path.toString().endsWith(".java"))
                    .anyMatch(this::containsForbiddenPackage);
            assertThat(hasForbiddenImport)
                    .as("core should not depend on provider or stub packages")
                    .isFalse();
        }
    }

    private boolean containsForbiddenPackage(Path path) {
        try {
            return Files.readAllLines(path).stream()
                    .anyMatch(line -> line.contains("remotetools.provider") || line.contains("remotetools.stub"));
        } catch (IOException ex) {
            return true;
        }
    }
}
