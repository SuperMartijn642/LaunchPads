package com.supermartijn642.launchpads.test;

import com.supermartijn642.core.CommonUtils;
import net.minecraft.SharedConstants;
import net.minecraft.gametest.framework.StructureUtils;
import net.minecraftforge.fml.common.Mod;

import java.nio.file.Path;

/**
 * The test mod. Forge registers the server game tests of the classes marked with {@code GameTestHolder}, their structures are
 * read from {@code src/gametest/resources/data/launchpads-test/structure}.
 */
@Mod("launchpads_test")
public class LaunchPadsTestMod {

    public LaunchPadsTestMod(){
        // Structures saved as snbt are only read from this folder
        String structures = System.getProperty("launchpads.testStructures");
        if(structures != null){
            StructureUtils.testStructuresDir = Path.of(structures, "data", "launchpads-test", "structure").toString();
            // And only when the game is running in an ide, which Forge never says it is
            SharedConstants.IS_RUNNING_IN_IDE = true;
        }

        if(CommonUtils.getEnvironmentSide().isClient())
            LaunchPadsClientTestMod.register();
    }
}
