package com.supermartijn642.launchpads.generators;

import com.supermartijn642.core.generator.ResourceCache;
import com.supermartijn642.core.generator.TagGenerator;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.LaunchPadsTags;
import com.supermartijn642.launchpads.pad.PadType;
import net.minecraft.world.entity.EntityType;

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
            .add(EntityType.ENDER_DRAGON)
            .add(EntityType.WITHER)
            .add(EntityType.SHULKER)
            .add(EntityType.ITEM_FRAME)
            .add(EntityType.GLOW_ITEM_FRAME)
            .add(EntityType.PAINTING)
            .add(EntityType.LEASH_KNOT)
            .add(EntityType.END_CRYSTAL)
            .add(EntityType.BLOCK_DISPLAY)
            .add(EntityType.ITEM_DISPLAY)
            .add(EntityType.TEXT_DISPLAY)
            .add(EntityType.INTERACTION)
            .add(EntityType.MARKER)
            .add(EntityType.AREA_EFFECT_CLOUD);
    }
}
