package com.supermartijn642.launchpads.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.LaunchPadsComponents;
import com.supermartijn642.launchpads.block.LaunchPadBlock;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.client.AimMode;
import com.supermartijn642.launchpads.flight.Flights;
import com.supermartijn642.launchpads.pad.EntityKind;
import com.supermartijn642.launchpads.pad.FilterItem;
import com.supermartijn642.launchpads.pad.ItemFilter;
import com.supermartijn642.launchpads.pad.KindFilters;
import com.supermartijn642.launchpads.pad.PadData;
import com.supermartijn642.launchpads.pad.PadType;
import com.supermartijn642.launchpads.pad.PowerMode;
import com.supermartijn642.launchpads.pad.TargetCheck;
import com.supermartijn642.launchpads.pad.TargetMode;
import com.supermartijn642.launchpads.pad.TrajectoryMode;
import com.supermartijn642.launchpads.recipe.PadUpgradeRecipe;
import com.supermartijn642.papyrus.api.Papyrus;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.function.Predicate;

/**
 * Client game tests: a player lands on the target in singleplayer and on a dedicated server without being kicked or pulled
 * back, and screenshots of every pad screen page at a 320x240 GUI. Run with {@code gradlew runClientGameTest}.
 */
public class LaunchPadsClientGameTests implements FabricClientGameTest {

    private static final Logger LOGGER = LoggerFactory.getLogger("launchpads-test");
    private static final double LANDING_TOLERANCE = 0.5;
    /**
     * Skips the player landings, for a quick look at the screens: {@code gradlew runClientGameTest -PonlyScreens}
     */
    private static final boolean ONLY_SCREENS = Boolean.getBoolean("launchpads.onlyScreens");

    private record PlayerLane(LaunchPadBlock block, BlockPos pad, BlockPos target, int arc) {

        String describe(){
            return "%s from %s to %s, arc %s".formatted(this.block == LaunchPads.advanced_launch_pad ? "advanced" : "pad", this.pad.toShortString(), this.target.toShortString(), this.arc);
        }
    }

    @Override
    public void runTest(ClientGameTestContext context){
        List<String> failures = new ArrayList<>();

        try(TestSingleplayerContext singleplayer = context.worldBuilder().create()){
            // The chunk waits time out at a raised render distance, so raise it after, for the 96 block lanes
            singleplayer.getClientLevel().waitForChunksDownload();
            context.runOnClient(client -> client.options.renderDistance().set(8));
            context.waitTicks(20);
            Connection connection = Connection.of(context, singleplayer.getServer());
            this.configScreen(context);
            this.screenshots(context, singleplayer.getServer(), connection);
            if(ONLY_SCREENS)
                return;
            this.playerLanes(context, singleplayer.getServer(), connection, "singleplayer", failures);
        }

        context.runOnClient(client -> client.options.renderDistance().set(5));
        // On a free port, so several test runs don't clash
        Properties serverProperties = new Properties();
        serverProperties.setProperty("server-port", String.valueOf(freePort()));
        try(TestDedicatedServerContext server = context.worldBuilder().createServer(serverProperties)){
            try(TestServerConnection serverConnection = server.connect()){
                serverConnection.getClientLevel().waitForChunksDownload();
                context.runOnClient(client -> client.options.renderDistance().set(8));
                context.waitTicks(20);
                if(!context.computeOnClient(client -> client.getConnection().recipes().getSynchronizedRecipes().recipes().stream().anyMatch(recipe -> recipe.value() instanceof PadUpgradeRecipe)))
                    throw new AssertionError("The pad upgrade recipe was not synced to the client");
                this.playerLanes(context, server, Connection.of(context, server), "dedicated server", failures);
            }
        }

        if(!failures.isEmpty())
            throw new AssertionError("Player landings failed:\n" + String.join("\n", failures));
    }

    /**
     * What later versions of the game test API have on a server connection. Here packets are always handled within a tick.
     */
    private record Connection(ClientGameTestContext context, TestServerContext server, MinecraftServer minecraftServer) {

        static Connection of(ClientGameTestContext context, TestServerContext server){
            return new Connection(context, server, server.computeOnServer(s -> s));
        }

        ServerPlayer getServerPlayer(){
            return this.minecraftServer.getPlayerList().getPlayers().getFirst();
        }

        ServerLevel getServerLevel(){
            return this.getServerPlayer().level();
        }

        void waitForClientboundPackets(){
            this.context.waitTick();
        }

        void waitForServerboundPackets(){
            this.context.waitTick();
        }

        int waitFor(Predicate<MinecraftServer> predicate, int timeout){
            for(int i = 0; i < timeout; i++){
                if(this.server.computeOnServer(predicate::test))
                    return i;
                this.context.waitTick();
            }
            if(!this.server.computeOnServer(predicate::test))
                throw new AssertionError("Timed out waiting for predicate");
            return timeout;
        }
    }

    private static int freePort(){
        try(ServerSocket socket = new ServerSocket(0)){
            return socket.getLocalPort();
        }catch(IOException e){
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Lanes 4, 16 and 32 blocks across, each 16 down, level and 16 up, and two 96 block lanes on Advanced pads.
     */
    private List<PlayerLane> lanes(BlockPos origin){
        List<PlayerLane> lanes = new ArrayList<>();
        int z = 0;
        for(int distance : new int[]{4, 16, 32}){
            for(int height : new int[]{-16, 0, 16}){
                lanes.add(new PlayerLane(LaunchPads.launch_pad, origin.offset(0, 0, z), origin.offset(distance, height, z), 8));
                z += 3;
            }
        }
        lanes.add(new PlayerLane(LaunchPads.advanced_launch_pad, origin.offset(0, 0, z), origin.offset(96, 0, z), 2));
        z += 3;
        lanes.add(new PlayerLane(LaunchPads.advanced_launch_pad, origin.offset(0, 0, z), origin.offset(96, 0, z), 64));
        return lanes;
    }

    private void playerLanes(ClientGameTestContext context, TestServerContext server, Connection connection, String side, List<String> failures){
        BlockPos origin = server.computeOnServer(s -> connection.getServerPlayer().blockPosition().offset(3, 20, 3));
        List<PlayerLane> lanes = this.lanes(origin);
        server.runOnServer(s -> {
            ServerLevel level = connection.getServerLevel();
            for(PlayerLane lane : lanes){
                level.setBlockAndUpdate(lane.target(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(lane.pad(), lane.block().defaultBlockState());
                LaunchPadBlockEntity pad = (LaunchPadBlockEntity)level.getBlockEntity(lane.pad());
                TargetCheck failed = pad.setTarget(0, lane.target(), lane.arc());
                if(failed != null)
                    throw new AssertionError("Could not set the target of %s: %s".formatted(lane.describe(), failed.status()));
                pad.setFilters(0, KindFilters.DEFAULT.withKind(EntityKind.PLAYERS, true));
            }
        });
        context.waitTick();
        connection.waitForClientboundPackets();

        for(PlayerLane lane : lanes){
            Vec3 target = Vec3.atBottomCenterOf(lane.target().above());
            server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f -90 0", lane.pad().getX() + 0.5, lane.pad().getY() + 1, lane.pad().getZ() + 0.5));
            int launchTicks = connection.waitFor(s -> Flights.isFlying(connection.getServerPlayer()), 100);
            int flightTicks = connection.waitFor(s -> !Flights.isFlying(connection.getServerPlayer()), 400);
            context.waitTicks(5);
            connection.waitForServerboundPackets();
            Vec3 serverPosition = server.computeOnServer(s -> connection.getServerPlayer().position());
            boolean connected = context.computeOnClient(client -> client.getConnection() != null && client.player != null);
            if(!connected){
                failures.add("%s: disconnected after %s".formatted(side, lane.describe()));
                return;
            }
            Vec3 clientPosition = context.computeOnClient(client -> client.player.position());
            double horizontal = Math.sqrt(Math.pow(serverPosition.x - target.x, 2) + Math.pow(serverPosition.z - target.z, 2));
            double vertical = Math.abs(serverPosition.y - target.y);
            double desync = serverPosition.distanceTo(clientPosition);
            String result = "%s: %s launched after %s ticks, flew %s ticks, landed %.2f across and %.2f up or down from the target, client %.2f from the server"
                .formatted(side, lane.describe(), launchTicks, flightTicks, horizontal, vertical, desync);
            LOGGER.info(result);
            if(horizontal > LANDING_TOLERANCE || vertical > LANDING_TOLERANCE || desync > 0.1)
                failures.add(result);
        }
        this.walkOn(context, server, connection, side, lanes.get(4), failures);
    }

    /**
     * Lands with the forward key held since before the launch: the player walks on without standing still first.
     */
    private void walkOn(ClientGameTestContext context, TestServerContext server, Connection connection, String side, PlayerLane lane, List<String> failures){
        server.runOnServer(s -> {
            for(int i = 1; i <= 10; i++)
                connection.getServerLevel().setBlockAndUpdate(lane.target().east(i), Blocks.STONE.defaultBlockState());
        });
        server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f -90 0", lane.pad().getX() + 0.5, lane.pad().getY() + 1, lane.pad().getZ() + 0.5));
        // Late enough to still be on the pad when it launches
        context.waitTicks(4);
        if(context.computeOnClient(client -> Flights.isFlying(client.player)))
            throw new AssertionError("Launched before the forward key was held");
        context.getInput().holdKey(options -> options.keyUp);
        context.waitFor(client -> Flights.isFlying(client.player), 100);
        double before = 0;
        while(context.computeOnClient(client -> Flights.isFlying(client.player))){
            before = context.computeOnClient(client -> client.player.getX());
            context.waitTick();
        }
        StringBuilder steps = new StringBuilder();
        double slowest = Double.MAX_VALUE;
        for(int i = 0; i < 6; i++){
            double x = context.computeOnClient(client -> client.player.getX());
            steps.append(String.format(Locale.ROOT, " %.2f", x - before));
            // The first is the landing itself, which only covers the rest of the arc
            if(i > 0)
                slowest = Math.min(slowest, x - before);
            before = x;
            context.waitTick();
        }
        context.getInput().releaseKey(options -> options.keyUp);
        context.waitTicks(10);
        connection.waitForServerboundPackets();
        double desync = server.computeOnServer(s -> connection.getServerPlayer().position()).distanceTo(context.computeOnClient(client -> client.player.position()));
        String result = "%s: walking on after landing moved%s blocks per tick, client %.2f from the server".formatted(side, steps, desync);
        LOGGER.info(result);
        if(slowest < 0.18 || desync > 0.1)
            failures.add(result);
    }

    /**
     * Every page of the Launch Pad and Advanced Launch Pad screens at a 320x240 GUI, used with real clicks, and the pads in the
     * world.
     */
    private void screenshots(ClientGameTestContext context, TestServerContext server, Connection connection){
        BlockPos origin = server.computeOnServer(s -> connection.getServerPlayer().blockPosition().offset(-3, 40, 0));
        BlockPos pad = origin;
        BlockPos advanced = origin.offset(0, 0, -3);
        BlockPos empty = origin.offset(3, 0, -3);
        this.placeScreenshotPads(context, server, connection, origin, pad, advanced, empty);
        this.heldPads(context);

        // Spectators don't see the hand and the hotbar
        GameType gameType = server.computeOnServer(s -> connection.getServerPlayer().gameMode.getGameModeForPlayer());
        server.runOnServer(s -> connection.getServerPlayer().setGameMode(GameType.SPECTATOR));
        this.worldPads(context, server, origin, pad, advanced);
        this.trajectories(context, server, connection, advanced);
        this.launch(context, server, connection, advanced);
        server.runOnServer(s -> {
            ServerPlayer player = connection.getServerPlayer();
            player.setGameMode(gameType);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        });
        server.runCommand(String.format(Locale.ROOT, "tp @a %d %d %d 135 35", origin.getX() + 4, origin.getY(), origin.getZ() + 2));
        context.waitTicks(10);

        context.runOnClient(client -> LOGGER.info("Client window hidden: {}", GLFW.glfwGetWindowAttrib(client.getWindow().handle(), GLFW.GLFW_VISIBLE) == GLFW.GLFW_FALSE));
        context.runOnClient(client -> client.options.guiScale().set(2));
        context.getInput().resizeWindow(640, 480);
        context.waitTicks(2);
        this.launchPadScreen(context, server, connection, empty, pad);
        this.advancedLaunchPadScreen(context, server, connection, advanced);
        this.playerFilterScreen(context);
        this.mobFilterScreens(context, server, connection, advanced);
        this.itemFilterScreen(context, server, connection, advanced);
        this.aimMode(context, server, connection, origin);
        this.changeServerWhileAiming(context, advanced);
    }

    private void placeScreenshotPads(ClientGameTestContext context, TestServerContext server, Connection connection, BlockPos origin, BlockPos pad, BlockPos advanced, BlockPos empty){
        server.runOnServer(s -> {
            ServerLevel level = connection.getServerLevel();
            for(BlockPos pos : BlockPos.betweenClosed(origin.offset(-20, -1, -8), origin.offset(8, -1, 6)))
                level.setBlockAndUpdate(pos, Blocks.GRASS_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(pad, LaunchPads.launch_pad.defaultBlockState());
            level.setBlockAndUpdate(advanced, LaunchPads.advanced_launch_pad.defaultBlockState());
            level.setBlockAndUpdate(empty, LaunchPads.launch_pad.defaultBlockState());
            Block[] blocks = {Blocks.OAK_PLANKS, Blocks.COBBLESTONE, Blocks.HAY_BLOCK};
            for(int i = 0; i < 3; i++)
                level.setBlockAndUpdate(origin.offset(-8 - 4 * i, 0, -3), blocks[i].defaultBlockState());
            ((LaunchPadBlockEntity)level.getBlockEntity(pad)).setTarget(0, origin.offset(-8, 0, -3), 8);
            LaunchPadBlockEntity advancedPad = (LaunchPadBlockEntity)level.getBlockEntity(advanced);
            for(int i = 0; i < 3; i++)
                advancedPad.setTarget(i, origin.offset(-8 - 4 * i, 0, -3), 4 + 8 * i);
            advancedPad.setTargetName(1, "Stone pile");
            advancedPad.setActiveTarget(0);
            Player player = connection.getServerPlayer();
            Item[] items = {Items.WHEAT, Items.DIAMOND_SWORD, Items.COBBLESTONE, Items.APPLE, Items.OAK_LOG, Items.REDSTONE};
            for(int i = 0; i < items.length; i++)
                player.getInventory().setItem(i < 3 ? i : 6 + i, new ItemStack(items[i], i == 1 ? 1 : 12));
            // Pads that keep their settings, for their tooltips, and one to hold
            ItemStack advancedItem = new ItemStack(LaunchPads.advanced_launch_pad), padItem = new ItemStack(LaunchPads.launch_pad);
            advancedItem.set(LaunchPadsComponents.PAD_DATA, advancedPad.getData());
            padItem.set(LaunchPadsComponents.PAD_DATA, ((LaunchPadBlockEntity)level.getBlockEntity(pad)).getData());
            player.getInventory().setItem(12, advancedItem);
            player.getInventory().setItem(13, padItem);
            player.getInventory().setItem(6, new ItemStack(LaunchPads.launch_pad));
            player.getInventory().setItem(7, new ItemStack(LaunchPads.advanced_launch_pad));
        });
        server.runCommand("time set noon");
        server.runCommand(String.format(Locale.ROOT, "tp @a %d %d %d 135 35", origin.getX() + 4, origin.getY(), origin.getZ() + 2));
        context.waitTicks(20);
        connection.waitForClientboundPackets();
    }

    private void heldPads(ClientGameTestContext context){
        context.getInput().resizeWindow(1280, 720);
        context.runOnClient(client -> client.gui.getChat().clearMessages(false));
        for(int slot : new int[]{6, 7, 8}){
            context.runOnClient(client -> client.player.getInventory().setSelectedSlot(slot));
            context.waitTicks(15);
            if(slot != 8)
                this.screenshot(context, slot == 6 ? "held_pad" : "held_advanced");
            if(slot == 7){
                context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
                context.waitTicks(5);
                this.screenshot(context, "held_third_person");
                context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
            }
        }
    }

    private void worldPads(ClientGameTestContext context, TestServerContext server, BlockPos origin, BlockPos pad, BlockPos advanced){
        this.look(context, server, origin.getX() + 3.2, origin.getY() + 0.6, origin.getZ() + 1.2, 135, 35);
        this.screenshot(context, "world_pads");
        this.look(context, server, pad.getX() + 0.5, pad.getY() + 0.2, pad.getZ() + 0.5, 180, 90);
        this.screenshot(context, "world_pad_top");
        this.look(context, server, advanced.getX() + 0.5, advanced.getY() + 0.2, advanced.getZ() + 0.5, 180, 90);
        this.screenshot(context, "world_advanced_top");
        this.look(context, server, advanced.getX() + 0.5, advanced.getY() - 0.6, advanced.getZ() + 2.4, 180, 25);
        this.screenshot(context, "world_advanced");
        // The lit parts of the sides in the dark, from angles at which overlapping faces flicker
        server.runCommand("time set midnight");
        context.waitTicks(10);
        this.look(context, server, pad.getX() + 2.3, pad.getY() - 0.8, pad.getZ() + 1.9, 128, 20);
        this.screenshot(context, "night_pad_near");
        this.look(context, server, pad.getX() + 5.5, pad.getY() + 0.5, pad.getZ() + 3.5, 122, 18);
        this.screenshot(context, "night_pad_far");
        this.look(context, server, pad.getX() + 2.5, pad.getY() - 1.1, pad.getZ() + 0.5, 90, 10);
        this.screenshot(context, "night_pad_side");
        this.look(context, server, advanced.getX() + 2.3, advanced.getY() - 0.8, advanced.getZ() + 1.9, 128, 20);
        this.screenshot(context, "night_advanced_near");
        server.runCommand("time set noon");
        context.waitTicks(10);
    }

    private void trajectories(ClientGameTestContext context, TestServerContext server, Connection connection, BlockPos advanced){
        server.runOnServer(s -> ((LaunchPadBlockEntity)connection.getServerLevel().getBlockEntity(advanced)).setTrajectory(TrajectoryMode.ALL));
        this.look(context, server, advanced.getX() - 7, advanced.getY() + 5, advanced.getZ() + 13, 180, 5);
        for(int i = 0; i < 4; i++){
            int index = i;
            server.runOnServer(s -> {
                LaunchPadBlockEntity entity = (LaunchPadBlockEntity)connection.getServerLevel().getBlockEntity(advanced);
                if(index < 3)
                    entity.setActiveTarget(index);
                else
                    entity.setTargetMode(TargetMode.SORT_BY_FILTER);
            });
            context.waitTicks(5);
            connection.waitForClientboundPackets();
            context.waitTicks(2);
            this.screenshot(context, i < 3 ? "trajectories_active_" + (i + 1) : "trajectories_sorting");
        }
        server.runOnServer(s -> {
            LaunchPadBlockEntity entity = (LaunchPadBlockEntity)connection.getServerLevel().getBlockEntity(advanced);
            entity.setTargetMode(TargetMode.MANUAL);
            entity.setActiveTarget(0);
            entity.setTrajectory(TrajectoryMode.OFF);
        });
    }

    private void launch(ClientGameTestContext context, TestServerContext server, Connection connection, BlockPos advanced){
        this.look(context, server, advanced.getX() + 0.5, advanced.getY() - 0.6, advanced.getZ() + 2.4, 180, 25);
        Entity chicken = server.computeOnServer(s -> {
            LaunchPadBlockEntity entity = (LaunchPadBlockEntity)connection.getServerLevel().getBlockEntity(advanced);
            entity.setLaunchDelay(4);
            entity.setFilters(0, KindFilters.DEFAULT.withKind(EntityKind.ANIMALS, true));
            // It would sometimes walk off the pad during the countdown
            Chicken spawned = EntityType.CHICKEN.spawn(connection.getServerLevel(), advanced.above(), EntitySpawnReason.COMMAND);
            spawned.removeFreeWill();
            return spawned;
        });
        context.waitTicks(20);
        this.screenshot(context, "world_countdown");
        connection.waitFor(s -> Flights.isFlying(chicken), 100);
        this.screenshot(context, "world_launch");
        context.waitTicks(4);
        // The client doesn't move the chicken, but has to keep up with its flight, a few ticks behind at most
        int serverMoves = server.computeOnServer(s -> Flights.get(chicken).moves());
        int clientMoves = context.computeOnClient(client -> Flights.get(client.level.getEntity(chicken.getId())).moves());
        if(clientMoves <= 0 || Math.abs(serverMoves - clientMoves) > 3)
            throw new AssertionError("The flight of the chicken is at move %s on the client and %s on the server".formatted(clientMoves, serverMoves));
        this.screenshot(context, "world_launch_after");
        connection.waitFor(s -> !Flights.isFlying(chicken), 200);
        server.runOnServer(s -> {
            chicken.discard();
            ((LaunchPadBlockEntity)connection.getServerLevel().getBlockEntity(advanced)).setFilters(0, KindFilters.DEFAULT);
        });
    }

    private void launchPadScreen(ClientGameTestContext context, TestServerContext server, Connection connection, BlockPos empty, BlockPos pad){
        PowerMode defaultPower = PadData.defaultFor(PadType.LAUNCH_PAD).power();
        this.openScreen(context, server, connection, empty);
        this.screenshot(context, "empty_main");
        this.openScreen(context, server, connection, pad);
        this.screenshot(context, "pad_main");
        this.click(context, InputConstants.MOUSE_BUTTON_LEFT, 316, 224, 230, 46);
        this.expect(server, connection, pad, "players switched", entity -> entity.getData().target(0).filters().has(EntityKind.PLAYERS) != KindFilters.DEFAULT.has(EntityKind.PLAYERS));
        this.click(context, InputConstants.MOUSE_BUTTON_LEFT, 316, 224, 250, 160);
        this.expect(server, connection, pad, "next power mode", entity -> entity.getData().power() == defaultPower.next());
        this.click(context, InputConstants.MOUSE_BUTTON_RIGHT, 316, 224, 250, 160);
        this.expect(server, connection, pad, "previous power mode", entity -> entity.getData().power() == defaultPower);
        this.screenshot(context, "pad_clicked");
        this.moveCursor(context, 316, 224, 40, 210);
        context.getInput().scroll(1, 0);
        context.waitTicks(5);
        this.expect(server, connection, pad, "same arc height after scrolling sideways", entity -> entity.getData().target(0).arcHeight() == 8);
        context.getInput().scroll(1);
        context.waitTicks(5);
        this.expect(server, connection, pad, "higher arc after scrolling up", entity -> entity.getData().target(0).arcHeight() == 9);
        context.getInput().scroll(-1);
        context.waitTicks(5);
        this.expect(server, connection, pad, "lower arc after scrolling down", entity -> entity.getData().target(0).arcHeight() == 8);
        // Turned by dragging: the scale stays the same
        this.moveCursor(context, 316, 224, 60, 80);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        for(int i = 1; i <= 3; i++){
            this.moveCursor(context, 316, 224, 60 + 25 * i, 80 + 5 * i);
            this.screenshot(context, "pad_dragged_" + i);
        }
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }

    private void advancedLaunchPadScreen(ClientGameTestContext context, TestServerContext server, Connection connection, BlockPos advanced){
        this.openScreen(context, server, connection, advanced);
        this.click(context, InputConstants.MOUSE_BUTTON_LEFT, 316, 236, 180, 32);
        // Away from the tabs, so no tooltip covers the page
        this.moveCursor(context, 316, 236, 200, 8);
        this.screenshot(context, "advanced_tab_2");
        this.click(context, InputConstants.MOUSE_BUTTON_LEFT, 316, 236, 280, 57);
        this.screenshot(context, "advanced_rename");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        this.click(context, InputConstants.MOUSE_BUTTON_LEFT, 316, 236, 290, 32);
        this.screenshot(context, "advanced_tab_empty");
        this.click(context, InputConstants.MOUSE_BUTTON_LEFT, 316, 236, 140, 32);
        this.moveCursor(context, 316, 236, 200, 8);
        this.screenshot(context, "advanced_main");
    }

    private void playerFilterScreen(ClientGameTestContext context){
        this.openFilter(context, 0);
        this.screenshot(context, "players");
        this.back(context, 294, 155);
    }

    private void mobFilterScreens(ClientGameTestContext context, TestServerContext server, Connection connection, BlockPos advanced){
        this.openFilter(context, 1);
        this.click(context, InputConstants.MOUSE_BUTTON_LEFT, 294, 213, 40, 90);
        this.click(context, InputConstants.MOUSE_BUTTON_LEFT, 294, 213, 110, 155);
        this.expect(server, connection, advanced, "2 animals selected", entity -> entity.getData().target(0).filters().mobFilter(EntityKind.ANIMALS).types().size() == 2);
        this.moveCursor(context, 294, 213, 40, 90);
        this.screenshot(context, "animals");
        this.back(context, 294, 213);
        this.openFilter(context, 2);
        this.click(context, InputConstants.MOUSE_BUTTON_LEFT, 294, 213, 40, 90);
        this.click(context, InputConstants.MOUSE_BUTTON_LEFT, 294, 213, 250, 32);
        this.expect(server, connection, advanced, "monster deny list", entity -> entity.getData().target(0).filters().mobFilter(EntityKind.MONSTERS).deny());
        this.click(context, InputConstants.MOUSE_BUTTON_LEFT, 294, 213, 284, 180);
        this.screenshot(context, "monsters");
        this.back(context, 294, 213);
    }

    private void itemFilterScreen(ClientGameTestContext context, TestServerContext server, Connection connection, BlockPos advanced){
        this.openFilter(context, 3);
        this.screenshot(context, "items_empty");
        this.click(context, InputConstants.MOUSE_BUTTON_LEFT, 192, 218, 16, 190);
        this.click(context, InputConstants.MOUSE_BUTTON_LEFT, 192, 218, 36, 190);
        this.expect(server, connection, advanced, "2 items listed", entity -> entity.getData().target(0).filters().items().count() == 2);
        this.screenshot(context, "items");
        this.moveCursor(context, 192, 218, 76, 128);
        this.screenshot(context, "tooltip_advanced");
        this.moveCursor(context, 192, 218, 96, 128);
        this.screenshot(context, "tooltip_pad");
        // An item of a removed mod can only come from saved data
        server.runOnServer(s -> {
            LaunchPadBlockEntity entity = (LaunchPadBlockEntity)connection.getServerLevel().getBlockEntity(advanced);
            FilterItem missing = FilterItem.CODEC.parse(s.registryAccess().createSerializationContext(NbtOps.INSTANCE), StringTag.valueOf("removedmod:gadget")).getOrThrow();
            KindFilters filters = entity.getData().target(0).filters();
            entity.setFilters(0, filters.withItems(filters.items().withSlot(2, missing)));
        });
        context.waitTicks(5);
        connection.waitForClientboundPackets();
        this.moveCursor(context, 192, 218, 56, 45);
        this.screenshot(context, "items_missing");
        this.click(context, InputConstants.MOUSE_BUTTON_LEFT, 192, 218, 56, 45);
        this.expect(server, connection, advanced, "missing item removed", entity -> {
            ItemFilter items = entity.getData().target(0).filters().items();
            return items.count() == 2 && items.slots().get(2) == null;
        });
        this.back(context, 192, 218);
        this.screenshot(context, "advanced_filtered");
    }

    private void aimMode(ClientGameTestContext context, TestServerContext server, Connection connection, BlockPos origin){
        this.click(context, InputConstants.MOUSE_BUTTON_LEFT, 316, 236, 280, 157);
        context.getInput().resizeWindow(1280, 720);
        server.runCommand(String.format(Locale.ROOT, "tp @a %d %d %d 100 12", origin.getX() + 4, origin.getY(), origin.getZ() + 1));
        context.waitTicks(20);
        this.screenshot(context, "aim");
        // Something in the way, above the line of sight
        server.runOnServer(s -> {
            for(BlockPos pos : BlockPos.betweenClosed(origin.offset(-2, 3, -4), origin.offset(-2, 6, 2)))
                connection.getServerLevel().setBlockAndUpdate(pos, Blocks.GLASS.defaultBlockState());
        });
        context.waitTicks(20);
        this.screenshot(context, "aim_blocked");
        server.runOnServer(s -> {
            for(BlockPos pos : BlockPos.betweenClosed(origin.offset(-2, 3, -4), origin.offset(-2, 6, 2)))
                connection.getServerLevel().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        });
        context.waitTicks(10);

        // A rejected click at the sky leaves the toggled key on, the next click turns it off and should still set the target
        context.runOnClient(client -> client.options.toggleUse().set(true));
        this.look(context, server, origin.getX() + 4.5, origin.getY(), origin.getZ() + 1.5, 100, -60);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(5);
        this.look(context, server, origin.getX() + 4.5, origin.getY(), origin.getZ() + 1.5, 100, 12);

        int setTick = context.computeOnClient(client -> client.player.tickCount);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        for(int i = 0; i < 5; i++){
            context.waitTicks(i == 0 ? 1 : 2);
            this.screenshot(context, "aim_set_" + i);
        }
        // Screenshots take more ticks on a busy computer, the target takes 28 ticks to fade out
        if(context.computeOnClient(client -> client.screen != null && client.player.tickCount - setTick < 28))
            throw new AssertionError("The screen opened before the target faded out");
        context.waitTicks(25);
        connection.waitForClientboundPackets();
        context.waitTicks(5);
        if(context.computeOnClient(client -> client.screen == null))
            throw new AssertionError("The screen didn't open again after setting a target");
        this.screenshot(context, "aim_reopened");
        // An open screen takes the forward key the player landings hold
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.runOnClient(client -> client.options.toggleUse().set(false));
    }

    /**
     * Changing servers clears the level and the player without logging out, all in one call so the client never ticks without them.
     */
    private void changeServerWhileAiming(ClientGameTestContext context, BlockPos advanced){
        context.runOnClient(client -> {
            ClientLevel level = client.level;
            LocalPlayer player = client.player;
            AimMode.start((LaunchPadBlockEntity)level.getBlockEntity(advanced), 0);
            try{
                client.level = null;
                client.player = null;
                AimMode.tick();
            }finally{
                client.level = level;
                client.player = player;
            }
            if(AimMode.isAiming())
                throw new AssertionError("Still aiming after the level was cleared");
        });
    }

    /**
     * The config screen in a small and a large window, with both tabs and the mouse on rows with a preview.
     */
    private void configScreen(ClientGameTestContext context){
        for(int[] size : new int[][]{{1280, 720}, {1920, 1080}}){
            String name = "config_" + size[0] + "_";
            context.getInput().resizeWindow(size[0], size[1]);
            context.waitTicks(5);
            if(!context.computeOnClient(client -> Papyrus.openConfigScreen(LaunchPads.MODID)))
                throw new AssertionError("There is no config screen");
            context.waitTicks(10);
            this.screenshot(context, name + "client");
            this.configRows(context, name + "client", size);
            context.getInput().setCursorPos(size[0] == 1280 ? 237 : 420, size[0] == 1280 ? 170 : 227);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(10);
            this.screenshot(context, name + "world");
            this.configRows(context, name + "world", size);
            context.runOnClient(client -> client.setScreen(null));
        }
        context.getInput().resizeWindow(640, 480);
        context.waitTicks(5);
    }

    private void configRows(ClientGameTestContext context, String name, int[] size){
        context.getInput().setCursorPos(size[0] * 0.45, size[1] * 0.6);
        for(int i = 1; i < 5; i++){
            context.getInput().scroll(-3);
            context.waitTicks(25);
            this.screenshot(context, name + "_" + i);
        }
    }

    private void screenshot(ClientGameTestContext context, String name){
        context.runOnClient(client -> client.getToastManager().clear());
        context.waitTicks(2);
        context.takeScreenshot("launchpads_" + name);
    }

    /**
     * Opens a pad's screen from the server, as a click on the pad does, since the server only takes changes from players it
     * opened the screen for.
     */
    private void openScreen(ClientGameTestContext context, TestServerContext server, Connection connection, BlockPos pos){
        server.runOnServer(s -> ((LaunchPadBlockEntity)connection.getServerLevel().getBlockEntity(pos)).openScreen(connection.getServerPlayer()));
        connection.waitForClientboundPackets();
        context.waitTicks(5);
    }

    private void look(ClientGameTestContext context, TestServerContext server, double x, double y, double z, int yaw, int pitch){
        server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %d %d", x, y, z, yaw, pitch));
        context.waitTicks(10);
    }

    /**
     * Clicks in the open pad screen, which is centred in a 320x240 GUI at scale 2.
     * @param width  the width of the open page
     * @param height the height of the open page
     */
    private void click(ClientGameTestContext context, int button, int width, int height, int x, int y){
        this.moveCursor(context, width, height, x, y);
        context.getInput().pressMouse(button);
        context.waitTicks(5);
    }

    private void moveCursor(ClientGameTestContext context, int width, int height, int x, int y){
        context.getInput().setCursorPos(2 * ((320 - width) / 2 + x) + 1, 2 * ((240 - height) / 2 + y) + 1);
        context.waitTicks(2);
    }

    /**
     * Opens a filter page of the Advanced Launch Pad's screen.
     */
    private void openFilter(ClientGameTestContext context, int kind){
        this.click(context, InputConstants.MOUSE_BUTTON_LEFT, 316, 236, 125 + 91 * (kind % 2) + 80, 178 + 19 * (kind / 2));
    }

    private void back(ClientGameTestContext context, int width, int height){
        this.click(context, InputConstants.MOUSE_BUTTON_LEFT, width, height, 12, 11);
    }

    private void expect(TestServerContext server, Connection connection, BlockPos pos, String description, Predicate<LaunchPadBlockEntity> check){
        connection.waitForServerboundPackets();
        if(!server.computeOnServer(s -> check.test((LaunchPadBlockEntity)connection.getServerLevel().getBlockEntity(pos))))
            throw new AssertionError("Clicking in the screen didn't work: " + description);
    }
}
