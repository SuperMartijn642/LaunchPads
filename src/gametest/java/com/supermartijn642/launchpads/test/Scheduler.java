package com.supermartijn642.launchpads.test;

import net.minecraft.gametest.framework.GameTestHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Vanilla's {@link GameTestHelper#runAfterDelay} can't be called from inside a scheduled action (it adds to the map it's
 * iterating), so the tests schedule through this, driven by one {@link GameTestHelper#onEachTick}.
 */
class Scheduler {

    private final List<Task> tasks = new ArrayList<>();
    private int tick;
    private boolean failed;

    Scheduler(GameTestHelper helper){
        helper.onEachTick(this::tick);
    }

    int now(){
        return this.tick;
    }

    void after(int delay, Runnable action){
        this.tasks.add(new Task(this.tick + delay, () -> {
            action.run();
            return true;
        }));
    }

    /**
     * Runs the action every tick until it returns {@code true}.
     */
    void until(BooleanSupplier action){
        this.tasks.add(new Task(this.tick + 1, action));
    }

    /**
     * Vanilla keeps only the last error of a test, so after the first failure nothing runs anymore.
     */
    private void tick(){
        if(this.failed)
            return;
        this.tick++;
        for(Task task : List.copyOf(this.tasks)){
            if(task.tick > this.tick)
                continue;
            try{
                if(task.action.getAsBoolean())
                    this.tasks.remove(task);
            }catch(RuntimeException | AssertionError e){
                this.failed = true;
                this.tasks.clear();
                throw e;
            }
        }
    }

    private static class Task {

        final int tick;
        final BooleanSupplier action;

        Task(int tick, BooleanSupplier action){
            this.tick = tick;
            this.action = action;
        }
    }
}
