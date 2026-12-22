package com.supermartijn642.launchpads.test.client;

/**
 * A client game test, written like one for Fabric's client game test API, which the other loaders don't have. Everything in
 * this package is the part of that API the tests use and only needs Minecraft, the test mixins and something that calls
 * {@link ClientTestRunner#schedule(ClientGameTest)}.
 */
public interface ClientGameTest {

    void runTest(ClientGameTestContext context);
}
