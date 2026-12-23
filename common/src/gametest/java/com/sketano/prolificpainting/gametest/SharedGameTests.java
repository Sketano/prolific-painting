package com.sketano.prolificpainting.gametest;

import com.sketano.prolificpainting.ProlificPainting;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.StructureUtils;
import net.minecraft.gametest.framework.TestFunction;

/**
 * Turns the shared test classes into test functions for whichever loader runs them. The loaders
 * find tests differently (NeoForge by annotation scanning with its own annotations, Fabric through
 * an entry point), so each has one small @GameTestGenerator that returns {@link #all()}.
 *
 * <p>Test names and rooms match what NeoForge used before the tests were shared: the test is the
 * method name in lower case, and the room is {@code prolificpainting:<template>} from
 * data/prolificpainting/structure.
 */
public final class SharedGameTests {
    private static final List<Class<?>> CLASSES = List.of(PaintingGameTests.class, ToolGameTests.class, RegistryGameTests.class,
            SavedDataGameTests.class, InvisibilityGameTests.class, PaintStorageGameTests.class, FacePaintGameTests.class,
            FacePaintMoveGameTests.class, DetailBrushGameTests.class);

    private SharedGameTests() {}

    public static List<TestFunction> all() {
        List<TestFunction> tests = new ArrayList<>();
        for (Class<?> testClass : CLASSES) {
            Arrays.stream(testClass.getDeclaredMethods())
                    .filter(method -> method.isAnnotationPresent(GameTest.class) && Modifier.isStatic(method.getModifiers()))
                    .sorted(Comparator.comparing(Method::getName))
                    .forEach(method -> tests.add(toFunction(method)));
        }
        return tests;
    }

    private static TestFunction toFunction(Method method) {
        GameTest test = method.getAnnotation(GameTest.class);
        String name = method.getName().toLowerCase();
        String room = ProlificPainting.MOD_ID + ":" + (test.template().isEmpty() ? name : test.template());
        return new TestFunction(test.batch(), name, room, StructureUtils.getRotationForRotationSteps(test.rotationSteps()),
                test.timeoutTicks(), test.setupTicks(), test.required(), test.manualOnly(), test.attempts(), test.requiredSuccesses(),
                test.skyAccess(), helper -> run(method, helper));
    }

    private static void run(Method method, GameTestHelper helper) {
        try {
            method.invoke(null, helper);
        } catch (InvocationTargetException e) {
            // Pass assertion failures through unchanged so the test report shows the real message.
            if (e.getCause() instanceof RuntimeException runtime) throw runtime;
            throw new RuntimeException(e.getCause());
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }
}
