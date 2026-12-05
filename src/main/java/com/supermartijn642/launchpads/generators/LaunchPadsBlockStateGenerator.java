package com.supermartijn642.launchpads.generators;

import com.supermartijn642.core.generator.BlockStateGenerator;
import com.supermartijn642.core.generator.ResourceCache;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.block.LaunchPadBlock;
import com.supermartijn642.launchpads.pad.PadType;

public class LaunchPadsBlockStateGenerator extends BlockStateGenerator {

    public LaunchPadsBlockStateGenerator(ResourceCache cache){
        super(LaunchPads.MODID, cache);
    }

    @Override
    public void generate(){
        // The base shows the pad's colour and whether it's ready, the moving parts are drawn by LaunchPadRenderer
        for(PadType type : PadType.values()){
            this.blockState(LaunchPads.getBlock(type)).variantsForAll((state, variant) -> variant.model(
                LaunchPadsModelGenerator.blockModel(type, state.get(LaunchPadBlock.COLOR), state.get(LaunchPadBlock.LIT))
            ));
        }
    }
}
