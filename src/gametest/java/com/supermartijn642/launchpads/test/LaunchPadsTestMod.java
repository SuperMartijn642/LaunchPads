package com.supermartijn642.launchpads.test;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.StructureUtils;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Registers the server game tests. Tests are named after their class and method, structures are read from
 * {@code src/gametest/resources/data/launchpads-test/structure}.
 */
@Mod("launchpads_test")
public class LaunchPadsTestMod {

    private static final String NAMESPACE = "launchpads-test";
    private static final Class<?>[] TEST_CLASSES = {LaunchPadsGameTests.class, LaunchPadsBehaviourTests.class};

    public LaunchPadsTestMod(IEventBus eventBus){
        // Structures saved as snbt are only read from this folder
        String structures = System.getProperty("launchpads.testStructures");
        if(structures != null)
            StructureUtils.testStructuresSourceDir = Path.of(structures);

        eventBus.addListener(RegisterEvent.class, this::registerTestFunctions);
        eventBus.addListener(RegisterGameTestsEvent.class, this::registerTests);
    }

    private void registerTestFunctions(RegisterEvent event){
        event.register(Registries.TEST_FUNCTION, helper -> testMethods().forEach((name, method) -> helper.register(name, testFunction(method))));
    }

    private void registerTests(RegisterGameTestsEvent event){
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(Identifier.fromNamespaceAndPath(NAMESPACE, "default"));
        testMethods().forEach((name, method) -> {
            GameTest test = method.getAnnotation(GameTest.class);
            TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(
                environment, Level.OVERWORLD, Identifier.parse(test.structure()), test.maxTicks(), 0, true, Rotation.NONE, false, 1, 1, false, 1
            );
            event.registerTest(name, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, name), data));
        });
    }

    private static Map<Identifier,Method> testMethods(){
        Map<Identifier,Method> methods = new LinkedHashMap<>();
        for(Class<?> testClass : TEST_CLASSES){
            Arrays.stream(testClass.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(GameTest.class))
                .sorted(Comparator.comparing(Method::getName))
                .forEach(method -> {
                    String name = (testClass.getSimpleName() + "_" + method.getName()).replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
                    methods.put(Identifier.fromNamespaceAndPath(NAMESPACE, name), method);
                });
        }
        return methods;
    }

    private static Consumer<GameTestHelper> testFunction(Method method){
        return helper -> {
            try{
                // Created when the test runs, the classes hold values which don't exist yet during registration
                method.invoke(method.getDeclaringClass().getConstructor().newInstance(), helper);
            }catch(InvocationTargetException e){
                // Keep the exceptions of the game test framework as they are
                if(e.getTargetException() instanceof RuntimeException exception)
                    throw exception;
                throw new RuntimeException(e);
            }catch(ReflectiveOperationException e){
                throw new RuntimeException(e);
            }
        };
    }
}
