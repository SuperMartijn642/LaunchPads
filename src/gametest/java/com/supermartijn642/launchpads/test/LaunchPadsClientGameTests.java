package com.supermartijn642.launchpads.test;

import com.supermartijn642.core.gui.WidgetScreen;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.block.LaunchPadBlock;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.client.PadScreens;
import com.supermartijn642.launchpads.client.screen.PadScreen;
import com.supermartijn642.launchpads.flight.Flights;
import com.supermartijn642.launchpads.pad.EntityKind;
import com.supermartijn642.launchpads.pad.KindFilters;
import com.supermartijn642.launchpads.pad.TargetCheck;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Client game tests: a player lands on the target in singleplayer and on a dedicated server without being kicked or pulled
 * back, and screenshots of every pad screen page at a 320x240 GUI. Run with {@code gradlew runClientGameTest}.
 */
public class LaunchPadsClientGameTests implements FabricClientGameTest {

    private static final Logger LOGGER = LoggerFactory.getLogger("launchpads-test");
    private static final double LANDING_TOLERANCE = 0.5;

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
            singleplayer.getConnection().waitForChunksDownload();
            context.runOnClient(client -> client.options.renderDistance().set(8));
            context.waitTicks(20);
            this.playerLanes(context, singleplayer.getServer(), singleplayer.getConnection(), "singleplayer", failures);
            this.screenshots(context, singleplayer.getServer(), singleplayer.getConnection());
        }

        context.runOnClient(client -> client.options.renderDistance().set(5));
        try(TestDedicatedServerContext server = context.worldBuilder().createServer()){
            try(TestDedicatedServerConnection connection = server.connect()){
                connection.waitForChunksDownload();
                context.runOnClient(client -> client.options.renderDistance().set(8));
                context.waitTicks(20);
                this.playerLanes(context, server, connection, "dedicated server", failures);
            }
        }

        if(!failures.isEmpty())
            throw new AssertionError("Player landings failed:\n" + String.join("\n", failures));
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

    private void playerLanes(ClientGameTestContext context, TestServerContext server, TestServerConnection connection, String side, List<String> failures){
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
            int launchTicks = server.waitFor(s -> Flights.isFlying(connection.getServerPlayer()), 100);
            int flightTicks = server.waitFor(s -> !Flights.isFlying(connection.getServerPlayer()), 400);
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
    }

    /**
     * Every page of the Launch Pad and Advanced Launch Pad screens, at a 320x240 GUI.
     */
    private void screenshots(ClientGameTestContext context, TestServerContext server, TestServerConnection connection){
        BlockPos origin = server.computeOnServer(s -> connection.getServerPlayer().blockPosition().offset(-3, 0, 0));
        BlockPos pad = origin;
        BlockPos advanced = origin.offset(0, 0, -3);
        server.runOnServer(s -> {
            ServerLevel level = connection.getServerLevel();
            level.setBlockAndUpdate(pad, LaunchPads.launch_pad.defaultBlockState());
            level.setBlockAndUpdate(advanced, LaunchPads.advanced_launch_pad.defaultBlockState());
            for(int i = 0; i < 3; i++)
                level.setBlockAndUpdate(origin.offset(-8 - 4 * i, 0, -3), Blocks.STONE.defaultBlockState());
            ((LaunchPadBlockEntity)level.getBlockEntity(pad)).setTarget(0, origin.offset(-8, 0, -3), 8);
            LaunchPadBlockEntity advancedPad = (LaunchPadBlockEntity)level.getBlockEntity(advanced);
            for(int i = 0; i < 3; i++)
                advancedPad.setTarget(i, origin.offset(-8 - 4 * i, 0, -3), 4 + 8 * i);
            advancedPad.setTargetName(1, "Stone pile");
        });
        context.waitTick();
        connection.waitForClientboundPackets();

        context.runOnClient(client -> client.options.guiScale().set(2));
        context.getInput().resizeWindow(640, 480);
        context.waitTicks(2);
        this.screenshotPages(context, pad, "pad");
        this.screenshotPages(context, advanced, "advanced");
    }

    private void screenshotPages(ClientGameTestContext context, BlockPos pos, String name){
        context.runOnClient(client -> PadScreens.open((LaunchPadBlockEntity)client.level.getBlockEntity(pos)));
        context.waitTicks(5);
        context.takeScreenshot("launchpads_" + name + "_main");
        for(String page : new String[]{"ITEMS", "ANIMALS", "MONSTERS", "PLAYERS"}){
            context.runOnClient(client -> this.openPage(client, page));
            context.waitTicks(5);
            context.takeScreenshot("launchpads_" + name + "_" + page.toLowerCase(Locale.ROOT));
        }
        context.setScreen(() -> null);
        context.waitTick();
    }

    /**
     * Switches the open pad screen to one of its filter pages.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void openPage(Minecraft client, String page){
        Screen screen = client.gui.screen();
        if(!(screen instanceof WidgetScreen<?>))
            throw new AssertionError("No pad screen open: " + screen);
        try{
            Field widgetField = WidgetScreen.class.getDeclaredField("widget");
            widgetField.setAccessible(true);
            Object widget = widgetField.get(screen);
            if(!(widget instanceof PadScreen))
                throw new AssertionError("Not a pad screen: " + widget);
            Class<? extends Enum> pageClass = (Class<? extends Enum>)Class.forName(PadScreen.class.getName() + "$Page");
            Method openPage = PadScreen.class.getDeclaredMethod("openPage", pageClass);
            openPage.setAccessible(true);
            openPage.invoke(widget, Enum.valueOf(pageClass, page));
        }catch(ReflectiveOperationException e){
            throw new AssertionError("Could not open the " + page + " page", e);
        }
    }
}
