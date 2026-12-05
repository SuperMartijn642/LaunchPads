package com.supermartijn642.launchpads.generators;

import com.supermartijn642.core.generator.ResourceCache;
import com.supermartijn642.core.generator.TagGenerator;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.LaunchPadsTags;
import com.supermartijn642.launchpads.pad.PadType;
import net.minecraft.world.entity.EntityTypes;

public class LaunchPadsTagGenerator extends TagGenerator {

    public LaunchPadsTagGenerator(ResourceCache cache){
        super(LaunchPads.MODID, cache);
    }

    @Override
    public void generate(){
        for(PadType type : PadType.values()){
            this.blockMineableWithPickaxe().add(LaunchPads.getBlock(type));
            this.itemTag("launch_pads").add(LaunchPads.getItem(type));
        }
        // Bosses, shulkers, and fixed or technical entities
        this.entityTag("never_launched")
            .addOptionalReference(LaunchPadsTags.BOSSES)
            .add(EntityTypes.ENDER_DRAGON)
            .add(EntityTypes.WITHER)
            .add(EntityTypes.SHULKER)
            .add(EntityTypes.ITEM_FRAME)
            .add(EntityTypes.GLOW_ITEM_FRAME)
            .add(EntityTypes.PAINTING)
            .add(EntityTypes.LEASH_KNOT)
            .add(EntityTypes.END_CRYSTAL)
            .add(EntityTypes.BLOCK_DISPLAY)
            .add(EntityTypes.ITEM_DISPLAY)
            .add(EntityTypes.TEXT_DISPLAY)
            .add(EntityTypes.INTERACTION)
            .add(EntityTypes.MARKER)
            .add(EntityTypes.AREA_EFFECT_CLOUD);
    }
}
