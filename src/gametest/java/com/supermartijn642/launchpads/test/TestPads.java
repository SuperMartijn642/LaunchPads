package com.supermartijn642.launchpads.test;

import com.supermartijn642.launchpads.block.LaunchPadBlock;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.pad.TargetCheck;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;

class TestPads {

    static LaunchPadBlockEntity placePad(GameTestHelper helper, LaunchPadBlock block, BlockPos padPos, int arc, BlockPos... targets){
        for(BlockPos target : targets)
            helper.setBlock(target, Blocks.STONE);
        helper.setBlock(padPos, block);
        LaunchPadBlockEntity pad = helper.getBlockEntity(padPos, LaunchPadBlockEntity.class);
        for(int i = 0; i < targets.length; i++){
            TargetCheck failed = pad.setTarget(i, helper.absolutePos(targets[i]), arc);
            if(failed != null)
                helper.fail(Component.literal("Could not set target %s to %s: %s".formatted(i + 1, targets[i].toShortString(), failed.status())));
        }
        return pad;
    }
}
