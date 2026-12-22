package com.supermartijn642.launchpads.test.client;

import com.mojang.authlib.services.MinecraftServicesDiscoveryService;
import com.mojang.serialization.Lifecycle;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.Services;
import net.minecraft.server.WorldLoader;
import net.minecraft.server.WorldStem;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.dedicated.DedicatedServerProperties;
import net.minecraft.server.dedicated.DedicatedServerSettings;
import net.minecraft.server.jsonrpc.JsonRpc;
import net.minecraft.server.jsonrpc.ManagementServer;
import net.minecraft.server.notifications.NotificationManager;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.util.Util;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.gamerules.GameRuleMap;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.WorldGenSettings;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelDataAndDimensions;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.minecraft.world.level.storage.SavedDataStorage;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.net.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Properties;

/**
 * Starts the worlds of client game tests, with the settings Fabric's client game tests use: a superflat world with seed 1, no
 * structures, no mobs and no passing of time or weather.
 */
public class TestWorldBuilder {

    private final ClientGameTestContext context;

    TestWorldBuilder(ClientGameTestContext context){
        this.context = context;
    }

    /**
     * Creates a singleplayer world through the create world screen.
     */
    public TestSingleplayerContext create(){
        this.context.runOnClient(client -> {
            Screen oldScreen = client.gui.screen();
            CreateWorldScreen.openFresh(client, () -> client.gui.setScreen(oldScreen));
            WorldCreationUiState creator = ((CreateWorldScreen)client.gui.screen()).getUiState();
            Holder<WorldPreset> flat = creator.getSettings().worldgenLoadContext().lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT);
            creator.setWorldType(new WorldCreationUiState.WorldTypeEntry(flat));
            creator.setSeed("1");
            creator.setGenerateStructures(false);
            creator.getGameRules().set(GameRules.ADVANCE_TIME, false, null);
            creator.getGameRules().set(GameRules.ADVANCE_WEATHER, false, null);
            creator.getGameRules().set(GameRules.SPAWN_MOBS, false, null);
            creator.getGameRules().set(GameRules.RESPAWN_RADIUS, 0, null);
        });
        this.context.clickScreenButton("selectWorld.create");
        waitForWorld(this.context);
        return new TestSingleplayerContext(this.context, this.context.computeOnClient(Minecraft::getSingleplayerServer));
    }

    /**
     * Starts a dedicated server with a new world in the game's folder, without joining it.
     */
    public TestDedicatedServerContext createServer(Properties properties){
        Path directory = this.context.computeOnClient(client -> client.gameDirectory.toPath().toAbsolutePath());
        DedicatedServer server;
        try{
            server = startServer(directory, properties);
        }catch(Exception e){
            throw new AssertionError("Could not start the dedicated server", e);
        }
        TestDedicatedServerContext serverContext = new TestDedicatedServerContext(this.context, server);
        this.context.waitFor(client -> {
            if(server.isShutdown())
                throw new AssertionError("The dedicated server stopped while starting");
            return server.isReady();
        }, 2400);
        return serverContext;
    }

    static void waitForWorld(ClientGameTestContext context){
        context.waitFor(client -> {
            Screen screen = client.gui.screen();
            if(screen instanceof ConfirmScreen && screen.getTitle().equals(Component.translatable("selectWorld.warning.experimental.title")))
                ClientGameTestContext.pressButton(client, "gui.yes");
            else if(screen instanceof BackupConfirmScreen)
                ClientGameTestContext.pressButton(client, "selectWorld.backupJoinSkipButton");
            else if(screen instanceof DisconnectedScreen)
                throw new AssertionError("Disconnected while joining the world");
            return client.level != null && !(client.gui.screen() instanceof LevelLoadingScreen);
        }, 2400);
    }

    /**
     * Does what the server's main method does for a new world, apart from reading 'eula.txt' and loading the mods, which have
     * already been loaded.
     */
    private static DedicatedServer startServer(Path directory, Properties testProperties) throws Exception{
        Properties properties = new Properties();
        properties.setProperty("online-mode", "false");
        properties.setProperty("sync-chunk-writes", "true");
        properties.setProperty("spawn-protection", "0");
        properties.setProperty("max-players", "1");
        properties.setProperty("white-list", "false");
        properties.setProperty("pause-when-empty-seconds", "0");
        properties.setProperty("difficulty", "normal");
        properties.setProperty("server-ip", "127.0.0.1");
        properties.setProperty("level-type", "minecraft:flat");
        properties.setProperty("level-seed", "1");
        properties.setProperty("generate-structures", "false");
        properties.putAll(testProperties);
        Path propertiesFile = directory.resolve("server.properties");
        try(Writer writer = Files.newBufferedWriter(propertiesFile)){
            properties.store(writer, null);
        }catch(IOException e){
            throw new UncheckedIOException(e);
        }

        Path universe = directory.resolve("server");
        DedicatedServerSettings settings = new DedicatedServerSettings(propertiesFile);
        LevelStorageSource.LevelStorageAccess access = LevelStorageSource.createDefault(universe).validateAndCreateAccess(settings.getProperties().levelName);
        Services services = Services.create(MinecraftServicesDiscoveryService.create(Proxy.NO_PROXY, SharedConstants.getCurrentVersion().id()), new File(universe.toString()));
        NotificationManager notificationManager = new NotificationManager();
        ManagementServer managementServer = JsonRpc.create(settings, notificationManager);
        PackRepository packRepository = ServerPacksSource.createPackRepository(access);
        WorldStem worldStem = loadNewWorld(settings.getProperties(), packRepository);
        access.saveDataTag(worldStem.worldDataAndGenSettings().data());
        saveGameRules(access, worldStem);

        return MinecraftServer.spin(thread -> {
            DedicatedServer server = new DedicatedServer(
                thread, access, packRepository, worldStem, Optional.empty(), settings, DataFixers.getDataFixer(), services, managementServer, notificationManager
            );
            notificationManager.setServer(server);
            return server;
        });
    }

    private static WorldStem loadNewWorld(DedicatedServerProperties properties, PackRepository packRepository) throws Exception{
        WorldLoader.InitConfig config = new WorldLoader.InitConfig(
            new WorldLoader.PackConfig(packRepository, new WorldDataConfiguration(properties.initialDataPackConfiguration, FeatureFlags.DEFAULT_FLAGS), false, true),
            Commands.CommandSelection.DEDICATED,
            properties.functionPermissions
        );
        return Util.<WorldStem>blockUntilDone(executor -> WorldLoader.load(
            config,
            context -> {
                Registry<LevelStem> datapackDimensions = context.datapackDimensions().lookupOrThrow(Registries.LEVEL_STEM);
                LevelSettings levelSettings = new LevelSettings(
                    properties.levelName,
                    properties.gameMode.get(),
                    new LevelSettings.DifficultySettings(properties.difficulty.get(), properties.hardcore, false),
                    false,
                    context.dataConfiguration()
                );
                WorldDimensions dimensions = properties.createDimensions(context.datapackWorldRegistries());
                WorldDimensions.Complete complete = dimensions.bake(datapackDimensions);
                Lifecycle lifecycle = complete.lifecycle().add(context.datapackWorldRegistries().allRegistriesLifecycle());
                PrimaryLevelData levelData = new PrimaryLevelData(levelSettings, complete.specialWorldProperty(), lifecycle);
                return new WorldLoader.DataLoadOutput<>(
                    new LevelDataAndDimensions.WorldDataAndGenSettings(levelData, new WorldGenSettings(properties.worldOptions, dimensions)),
                    complete.dimensionsRegistryAccess()
                );
            },
            WorldStem::new,
            Util.backgroundExecutor(),
            executor
        )).get();
    }

    private static void saveGameRules(LevelStorageSource.LevelStorageAccess access, WorldStem worldStem){
        GameRuleMap rules = GameRuleMap.of();
        rules.set(GameRules.ADVANCE_TIME, false);
        rules.set(GameRules.ADVANCE_WEATHER, false);
        rules.set(GameRules.SPAWN_MOBS, false);
        rules.set(GameRules.RESPAWN_RADIUS, 0);
        try(SavedDataStorage storage = new SavedDataStorage(access.getLevelPath(LevelResource.DATA), DataFixers.getDataFixer(), worldStem.registries().compositeAccess())){
            storage.set(GameRuleMap.TYPE, rules);
            storage.saveAndJoin();
        }
    }
}
