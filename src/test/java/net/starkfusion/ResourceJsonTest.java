package net.starkfusion;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Every JSON file shipped in src/main/resources must parse; a broken lang or data file silently loses content. */
class ResourceJsonTest {
    @Test
    void allResourceJsonParses() throws IOException {
        Path root = Path.of(System.getProperty("stark_fusion.project", "."), "src/main/resources");
        List<Path> files;
        try (Stream<Path> walk = Files.walk(root)) {
            files = walk.filter(p -> p.toString().endsWith(".json") || p.toString().endsWith(".mcmeta")).toList();
        }
        assertFalse(files.isEmpty(), "no resource JSON found; test is running from the wrong directory");
        for (Path file : files) {
            try (Reader reader = Files.newBufferedReader(file)) {
                assertDoesNotThrow(() -> JsonParser.parseReader(reader), "invalid JSON: " + file);
            }
        }
    }
}
