package com.supermartijn642.launchpads.generators;

import com.supermartijn642.core.generator.LootTableGenerator;
import com.supermartijn642.core.generator.ResourceCache;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.LaunchPadsComponents;
import com.supermartijn642.launchpads.pad.PadType;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

public class LaunchPadsLootTableGenerator extends LootTableGenerator {

    public LaunchPadsLootTableGenerator(ResourceCache cache){
        super(LaunchPads.MODID, cache);
    }

    @Override
    public void generate(){
        // Pads drop themselves with their targets, colour and settings
        for(PadType type : PadType.values()){
            this.dropSelf(LaunchPads.getBlock(type))
                .function(CopyComponentsFunction.copyComponentsFromBlockEntity(LootContextParams.BLOCK_ENTITY).include(LaunchPadsComponents.PAD_DATA).build());
        }
    }
}
