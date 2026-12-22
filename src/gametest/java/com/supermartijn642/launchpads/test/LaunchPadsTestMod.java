package com.supermartijn642.launchpads.test;

import net.minecraft.gametest.framework.StructureUtils;
import net.neoforged.fml.common.Mod;

import java.nio.file.Path;

/**
 * The test mod. NeoForge registers the server game tests of the classes marked with {@code GameTestHolder}, their structures are
 * read from {@code src/gametest/resources/data/launchpads-test/structure}.
 */
@Mod("launchpads_test")
public class LaunchPadsTestMod {

    public LaunchPadsTestMod(){
        // Structures saved as snbt are only read from this folder
        String structures = System.getProperty("launchpads.testStructures");
        if(structures != null)
            StructureUtils.testStructuresDir = Path.of(structures, "data", "launchpads-test", "structure").toString();
    }
}
