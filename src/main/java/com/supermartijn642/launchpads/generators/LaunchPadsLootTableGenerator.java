package com.supermartijn642.launchpads.generators;

import com.supermartijn642.core.generator.LootTableGenerator;
import com.supermartijn642.core.generator.ResourceCache;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.LaunchPadsComponents;
import com.supermartijn642.launchpads.pad.PadType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.ExplosionCondition;

public class LaunchPadsLootTableGenerator extends LootTableGenerator {

    public LaunchPadsLootTableGenerator(ResourceCache cache){
        super(LaunchPads.MODID, cache);
    }

    @Override
    public void generate(){
        // Pads drop themselves with their targets, colour and settings. The condition and function sit on the entry: Core Lib
        // writes table and pool level ones as 'functions' and 'conditions', which 26.3 no longer reads
        for(PadType type : PadType.values()){
            Block block = LaunchPads.getBlock(type);
            this.lootTable(block).blockParameters().pool(pool -> pool.entry(() -> LootItem.lootTableItem(block)
                .when(ExplosionCondition.survivesExplosion())
                .apply(CopyComponentsFunction.copyComponentsFromBlockEntity(LootContextParams.BLOCK_ENTITY).include(LaunchPadsComponents.PAD_DATA))
                .build()));
        }
    }
}
