package net.starkfusion;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.starkfusion.logic.SoundNames;
import org.junit.jupiter.api.Test;

/**
 * The registry, {@code sounds.json}, the .ogg files and the subtitles must name the same sounds; a mismatch is only a
 * log line or silence in the game.
 */
class SoundResourcesTest {
    private static final Path RESOURCES = Path.of(System.getProperty("stark_fusion.project", "."), "src/main/resources");
    private static final Path ASSETS = RESOURCES.resolve("assets/stark_fusion");
    private static final String SUBTITLE = "subtitles.stark_fusion.";

    private static JsonObject json(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static Set<String> registered() {
        return new TreeSet<>(SoundNames.ALL);
    }

    @Test
    void everyFileIsRegisteredAndEveryRegisteredSoundHasItsFile() throws IOException {
        Path root = ASSETS.resolve("sounds");
        try (Stream<Path> walk = Files.walk(root)) {
            Set<String> files = walk.filter(p -> p.toString().endsWith(".ogg"))
                .map(p -> root.relativize(p).toString().replace(".ogg", "").replace('\\', '.').replace('/', '.'))
                .collect(Collectors.toCollection(TreeSet::new));
            assertEquals(31, files.size());
            assertEquals(files, registered());
        }
    }

    @Test
    void soundsJsonMatchesTheRegistry() throws IOException {
        JsonObject sounds = json(ASSETS.resolve("sounds.json"));
        assertEquals(registered(), new TreeSet<>(sounds.keySet()));
        for (String name : sounds.keySet()) {
            JsonObject entry = sounds.getAsJsonObject(name);
            assertEquals(SUBTITLE + name, entry.get("subtitle").getAsString());
            assertEquals(1, entry.getAsJsonArray("sounds").size(), name);
            JsonElement sound = entry.getAsJsonArray("sounds").get(0);
            String file = sound.isJsonObject() ? sound.getAsJsonObject().get("name").getAsString() : sound.getAsString();
            assertEquals("stark_fusion:" + name.replace('.', '/'), file);
        }
    }

    @Test
    void everySoundHasASubtitleInBothLanguages() throws IOException {
        for (String language : List.of("en_us", "nb_no")) {
            JsonObject lang = json(ASSETS.resolve("lang/" + language + ".json"));
            Set<String> subtitles = lang.keySet().stream().filter(k -> k.startsWith(SUBTITLE))
                .map(k -> k.substring(SUBTITLE.length())).collect(Collectors.toCollection(TreeSet::new));
            assertEquals(registered(), subtitles, language);
            for (String name : subtitles) {
                assertFalse(lang.get(SUBTITLE + name).getAsString().isBlank(), language + " " + name);
            }
        }
    }

    /** Collects every {@code stark_fusion:} value under a key that names a sound ("sound", "opening_sound", ...). */
    private static void collect(JsonElement element, String where, Map<String, String> found) {
        if (element.isJsonArray()) {
            element.getAsJsonArray().forEach(e -> collect(e, where, found));
        } else if (element.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
                JsonElement value = entry.getValue();
                if ((entry.getKey().equals("sound") || entry.getKey().endsWith("_sound")) && value.isJsonPrimitive()
                    && value.getAsString().startsWith("stark_fusion:")) {
                    found.put(value.getAsString().substring("stark_fusion:".length()), where);
                }
                collect(value, where, found);
            }
        }
    }

    @Test
    void soundsNamedInDataFilesAreRegistered() throws IOException {
        Map<String, String> found = new TreeMap<>();
        for (String folder : List.of("data", "addon")) {
            try (Stream<Path> walk = Files.walk(RESOURCES.resolve(folder))) {
                for (Path file : walk.filter(p -> p.toString().endsWith(".json")).toList()) {
                    try (Reader reader = Files.newBufferedReader(file)) {
                        collect(JsonParser.parseReader(reader), file.toString(), found);
                    }
                }
            }
        }
        found.forEach((name, file) -> assertTrue(registered().contains(name), name + " in " + file + " is not registered"));
        assertEquals(new TreeSet<>(Set.of("weapon.repulsor", "weapon.unibeam", "weapon.missile", "weapon.laser_loop",
            "weapon.flamethrower_loop", "flight.start", "flight.loop", "suit.helmet_open", "suit.helmet_close")), found.keySet());
    }
}
