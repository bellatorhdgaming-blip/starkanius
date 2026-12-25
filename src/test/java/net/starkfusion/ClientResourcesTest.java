package net.starkfusion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelDispatcher;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.resources.model.cuboid.CuboidModel;
import net.minecraft.client.renderer.item.ItemModels;
import net.starkfusion.block.SFBlocks;
import net.threetag.palladium.client.model.BedrockModel;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Reads the files only the client reads with the game's own codecs: a mistake in them is otherwise first seen in the game. */
class ClientResourcesTest {
    private static final Path ASSETS = Path.of(System.getProperty("stark_fusion.project", "."), "src/main/resources/assets/stark_fusion");

    @BeforeAll
    static void registerItemModels() {
        ItemModels.bootstrap();
    }

    private static List<Path> files(String folder) throws IOException {
        try (Stream<Path> files = Files.walk(ASSETS.resolve(folder))) {
            List<Path> found = files.filter(path -> path.toString().endsWith(".json")).toList();
            assertFalse(found.isEmpty(), folder);
            return found;
        }
    }

    private static <T> T read(Path path, Codec<T> codec) throws IOException {
        return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(path)))
            .getOrThrow(message -> new AssertionError(path + ": " + message));
    }

    @Test
    void blockStatesFitTheirBlocks() throws IOException {
        for (Path path : files("blockstates")) {
            read(path, BlockStateModelDispatcher.CODEC);
        }
        BlockStateModelDispatcher gantry = read(ASSETS.resolve("blockstates/suit_gantry.json"), BlockStateModelDispatcher.CODEC);
        var states = SFBlocks.SUIT_GANTRY.get().getStateDefinition();
        assertEquals(Set.copyOf(states.getPossibleStates()), gantry.instantiate(states, () -> "suit_gantry").keySet(), "a model for every state");
    }

    @Test
    void itemsAndModels() throws IOException {
        for (Path path : files("items")) {
            read(path, ClientItem.CODEC);
        }
        for (Path path : files("models")) {
            try (Reader reader = Files.newBufferedReader(path)) {
                CuboidModel model = CuboidModel.fromStream(reader);
                assertTrue(model.parent() != null || model.geometry() != null, path.toString());
            }
        }
    }

    @Test
    void entityModels() throws IOException {
        for (Path path : files("palladium/model_layers")) {
            read(path, BedrockModel.CODEC).buildLayerDefinition().bakeRoot();
        }
        ModelPart arm = read(ASSETS.resolve("palladium/model_layers/suit_gantry_arm.json"), BedrockModel.CODEC).buildLayerDefinition().bakeRoot();
        for (String part : List.of("base", "upper", "fore", "tool", "light")) {
            assertTrue(arm.hasChild(part), part);
            assertEquals(0.0F, Math.abs(arm.getChild(part).x) + Math.abs(arm.getChild(part).y) + Math.abs(arm.getChild(part).z), part + " turns at its joint");
        }
        assertTrue(Files.exists(ASSETS.resolve("textures/entity/suit_gantry_arm.png")));
    }
}
