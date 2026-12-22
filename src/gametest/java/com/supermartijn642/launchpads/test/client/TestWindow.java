package com.supermartijn642.launchpads.test.client;

/**
 * Added to the game's window by a test mixin.
 */
public interface TestWindow {

    /**
     * Makes the game behave as if its window has this size, whatever size the hidden window really has.
     */
    void launchpadsTest$resize(int width, int height);
}
