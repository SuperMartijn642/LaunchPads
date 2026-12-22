package com.supermartijn642.launchpads.test.client;

import net.minecraft.client.CloudStatus;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.sounds.SoundSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.Semaphore;
import java.util.function.Function;

/**
 * Runs a client game test on its own thread, which takes turns with the client: after each client tick, before the frame is
 * rendered, the test gets a turn and the client runs what the test asks of it until the test waits for the next tick.
 */
public final class ClientTestRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger("launchpads-test");
    private static final boolean ENABLED = Boolean.getBoolean("launchpads.clientGameTest");
    private static final Runnable END_TURN = () -> {};
    private static final Semaphore TEST_TURN = new Semaphore(0);
    private static final BlockingQueue<Runnable> CLIENT_TASKS = new LinkedBlockingQueue<>();

    private static ClientGameTest scheduled;
    private static volatile boolean running;

    private ClientTestRunner(){
    }

    public static boolean isEnabled(){
        return ENABLED;
    }

    /**
     * Runs the test once the client has finished loading, then stops the client.
     */
    public static void schedule(ClientGameTest test){
        scheduled = test;
    }

    /**
     * Called on the client thread after every client tick.
     */
    public static void afterClientTick(Minecraft client){
        if(scheduled != null && client.getOverlay() == null){
            ClientGameTest test = scheduled;
            scheduled = null;
            running = true;
            Thread thread = new Thread(() -> run(test), "Client game test");
            thread.setDaemon(true);
            thread.start();
        }
        if(!running)
            return;

        TEST_TURN.release();
        try{
            Runnable task;
            while((task = CLIENT_TASKS.take()) != END_TURN)
                task.run();
        }catch(InterruptedException e){
            throw new IllegalStateException(e);
        }
    }

    private static void run(ClientGameTest test){
        TEST_TURN.acquireUninterruptibly();
        try{
            ClientGameTestContext context = new ClientGameTestContext();
            context.runOnClient(ClientTestRunner::prepare);
            context.waitTicks(5);
            test.runTest(context);
            LOGGER.info("Client gametests passed");
        }catch(Throwable e){
            LOGGER.error("Client gametests failed", e);
        }finally{
            running = false;
            CLIENT_TASKS.add(() -> Minecraft.getInstance().stop());
            CLIENT_TASKS.add(END_TURN);
        }
    }

    /**
     * The settings Fabric's client game tests start with.
     */
    private static void prepare(Minecraft client){
        Options options = client.options;
        options.tutorialStep = TutorialSteps.NONE;
        options.onboardAccessibility = false;
        options.pauseOnLostFocus = false;
        options.cloudStatus().set(CloudStatus.OFF);
        options.textureFiltering().set(TextureFilteringMethod.NONE);
        options.chunkSectionFadeInTime().set(0D);
        options.renderDistance().set(5);
        options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
        options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(0D);
        client.setScreen(new TitleScreen());
    }

    /**
     * Runs a function on the client thread and waits for its result. Only to be called from the test thread.
     */
    static <T> T onClient(Function<Minecraft,T> function){
        FutureTask<T> task = new FutureTask<>(() -> function.apply(Minecraft.getInstance()));
        CLIENT_TASKS.add(task);
        try{
            return task.get();
        }catch(InterruptedException e){
            throw new IllegalStateException(e);
        }catch(ExecutionException e){
            throw unwrap(e);
        }
    }

    /**
     * Lets the client continue until after its next tick. Only to be called from the test thread.
     */
    static void endTurn(){
        CLIENT_TASKS.add(END_TURN);
        TEST_TURN.acquireUninterruptibly();
    }

    /**
     * The exception thrown on another thread, so a failed assertion stays one.
     */
    static RuntimeException unwrap(Exception exception){
        if(exception.getCause() instanceof Error error)
            throw error;
        if(exception.getCause() instanceof RuntimeException cause)
            return cause;
        return new IllegalStateException(exception.getCause());
    }
}
