package com.supermartijn642.launchpads.test;

import com.google.gson.JsonObject;
import com.supermartijn642.core.CommonUtils;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.StructureUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.RegisterEvent;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Registers the server game tests. Tests are named after their class and method, structures are read from
 * {@code src/gametest/resources/data/launchpads-test/structure}.
 */
@Mod("launchpads_test")
public class LaunchPadsTestMod {

    private static final String NAMESPACE = "launchpads-test";
    private static final Class<?>[] TEST_CLASSES = {LaunchPadsGameTests.class, LaunchPadsBehaviourTests.class};

    public LaunchPadsTestMod(FMLJavaModLoadingContext context){
        // Structures saved as snbt are only read from this folder
        String structures = System.getProperty("launchpads.testStructures");
        if(structures != null){
            StructureUtils.testStructuresDir = Path.of(structures, "data", NAMESPACE, "structure");
            // And only when the game is running in an ide, which Forge never says it is
            SharedConstants.IS_RUNNING_IN_IDE = true;
        }

        // Forge has no event to register game tests, so they're added with a data pack
        Path dataPack = FMLPaths.GAMEDIR.get().resolve("launchpads-test-datapack");
        writeTests(dataPack);

        RegisterEvent.getBus(context.getModBusGroup()).addListener(this::registerTestFunctions);
        AddPackFindersEvent.getBus(context.getModBusGroup()).addListener(event -> addTests(event, dataPack));

        if(CommonUtils.getEnvironmentSide().isClient())
            LaunchPadsClientTestMod.register();
    }

    private void registerTestFunctions(RegisterEvent event){
        event.register(Registries.TEST_FUNCTION, helper -> testMethods().forEach((name, method) -> helper.register(name, testFunction(method))));
    }

    private static void addTests(AddPackFindersEvent event, Path dataPack){
        if(event.getPackType() != PackType.SERVER_DATA)
            return;

        Pack pack = Pack.readMetaAndCreate(
            new PackLocationInfo(NAMESPACE, Component.literal("Launch Pads game tests"), PackSource.BUILT_IN, Optional.empty()),
            new PathPackResources.PathResourcesSupplier(dataPack),
            PackType.SERVER_DATA,
            new PackSelectionConfig(true, Pack.Position.TOP, false)
        );
        event.addRepositorySource(packs -> packs.accept(pack));
    }

    private static void writeTests(Path dataPack){
        Path data = dataPack.resolve("data").resolve(NAMESPACE);
        try{
            // Tests of an earlier run might not exist anymore
            if(Files.exists(dataPack)){
                try(Stream<Path> files = Files.walk(dataPack)){
                    List<Path> paths = files.sorted(Comparator.reverseOrder()).toList();
                    for(Path path : paths)
                        Files.delete(path);
                }
            }
            Files.createDirectories(data.resolve("test_environment"));
            Files.createDirectories(data.resolve("test_instance"));

            Files.writeString(dataPack.resolve("pack.mcmeta"), """
                {"pack":{"description":"Launch Pads game tests","pack_format":15,"supported_formats":[15,1000],"min_format":15,"max_format":1000}}
                """);
            Files.writeString(data.resolve("test_environment/default.json"), """
                {"type":"minecraft:all_of","definitions":[]}
                """);
            for(Map.Entry<ResourceLocation,Method> entry : testMethods().entrySet()){
                GameTest test = entry.getValue().getAnnotation(GameTest.class);
                JsonObject json = new JsonObject();
                json.addProperty("type", "minecraft:function");
                json.addProperty("function", entry.getKey().toString());
                json.addProperty("environment", NAMESPACE + ":default");
                json.addProperty("structure", test.structure());
                json.addProperty("max_ticks", test.maxTicks());
                Files.writeString(data.resolve("test_instance/" + entry.getKey().getPath() + ".json"), json.toString());
            }
        }catch(IOException e){
            throw new UncheckedIOException(e);
        }
    }

    private static Map<ResourceLocation,Method> testMethods(){
        Map<ResourceLocation,Method> methods = new LinkedHashMap<>();
        for(Class<?> testClass : TEST_CLASSES){
            Arrays.stream(testClass.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(GameTest.class))
                .sorted(Comparator.comparing(Method::getName))
                .forEach(method -> {
                    String name = (testClass.getSimpleName() + "_" + method.getName()).replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
                    methods.put(ResourceLocation.fromNamespaceAndPath(NAMESPACE, name), method);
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
