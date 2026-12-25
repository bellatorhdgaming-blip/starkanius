package net.starkfusion.gametest;

import java.util.function.Consumer;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.starkfusion.StarkFusion;
import net.starkfusion.power.SuitUp;

/** Shared plumbing for the code-registered GameTests. */
final class GameTestSupport {
    private GameTestSupport() {
    }

    static void add(RegisterGameTestsEvent event, TestData<Holder<TestEnvironmentDefinition<?>>> data,
                    String name, Consumer<GameTestHelper> body) {
        event.registerTest(StarkFusion.id(name), new CodeTest(data, body));
    }

    /**
     * Lets a player who just put on a suit skip the time that takes, for tests of what the suit can do afterwards. It is
     * what a login does. The waiting itself is tested in {@link SuitUpGameTests}.
     */
    static void finishSuitUp(Player player) {
        SuitUp.finish(player);
    }

    /** A test instance whose body is a Java lambda. It lives only in the code-registered registry, never in data. */
    private static final class CodeTest extends GameTestInstance {
        private final Consumer<GameTestHelper> body;

        CodeTest(TestData<Holder<TestEnvironmentDefinition<?>>> info, Consumer<GameTestHelper> body) {
            super(info);
            this.body = body;
        }

        @Override
        public void run(GameTestHelper helper) {
            body.accept(helper);
        }

        @Override
        public MapCodec<? extends GameTestInstance> codec() {
            throw new UnsupportedOperationException("code-registered test, not serializable");
        }

        @Override
        protected MutableComponent typeDescription() {
            return Component.literal("stark_fusion code test");
        }
    }
}
