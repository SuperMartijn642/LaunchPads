package com.supermartijn642.launchpads.generators;

import com.supermartijn642.core.generator.ModelGenerator;
import com.supermartijn642.core.generator.ResourceCache;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.pad.PadType;
import net.minecraft.world.item.DyeColor;

/**
 * The pad models only fill in the hand-written templates in 'models/block/&lt;pad&gt;' and 'models/item/&lt;pad&gt;' with the dyed
 * sprites made by {@link com.supermartijn642.launchpads.client.NeonSprites} from the cyan
 * textures in 'textures/pad'. The plate, chevrons and sleeves of a placed pad are drawn by the block entity renderer.
 */
public class LaunchPadsModelGenerator extends ModelGenerator {

    public LaunchPadsModelGenerator(ResourceCache cache){
        super(LaunchPads.MODID, cache);
    }

    @Override
    public void generate(){
        for(PadType type : PadType.values()){
            String side = sideTexture(type);
            for(DyeColor color : DyeColor.values()){
                for(boolean lit : new boolean[]{false, true}){
                    String sideSprite = sprite(color, lit ? side : side + "_off");
                    this.model(blockModel(type, color, lit))
                        .parent("block/" + type.identifier() + "/base")
                        .texture("top", "block/lp_top")
                        .texture("side", sideSprite)
                        .texture("side_neon", sideSprite + "_neon");
                }

                String sideSprite = sprite(color, side), plate = sprite(color, plateTexture(type)), chevrons = sprite(color, "lp_chevrons");
                this.model(itemModel(type, color))
                    .parent("item/" + type.identifier() + "/base")
                    .texture("top", "block/lp_top")
                    .texture("side", sideSprite)
                    .texture("side_neon", sideSprite + "_neon")
                    .texture("plate", plate)
                    .texture("plate_neon", plate + "_neon")
                    .texture("chevrons", chevrons)
                    .texture("chevrons_neon", chevrons + "_neon");
            }
        }
    }

    public static String blockModel(PadType type, DyeColor color, boolean lit){
        return "block/" + type.identifier() + "/" + color.getName() + (lit ? "_lit" : "");
    }

    public static String itemModel(PadType type, DyeColor color){
        return "item/" + type.identifier() + "/" + color.getName();
    }

    /**
     * The texture of the pad's sides, the '_off' variant shows the neon unlit.
     */
    public static String sideTexture(PadType type){
        return type.isAdvanced() ? "adv_side" : "lp_side";
    }

    /**
     * The texture of the launch plate, with '_ready', '_none', '_range', '_off', '_flash' (and '_countdown' for the Advanced pad)
     * variants for the pad's states.
     */
    public static String plateTexture(PadType type){
        return type.isAdvanced() ? "lp_twin_plate" : "lp_ring_plate";
    }

    /**
     * A dyed pad sprite, see {@link com.supermartijn642.launchpads.client.NeonSprites#sprite}.
     */
    private static String sprite(DyeColor color, String name){
        return "block/pad/" + color.getName() + "/" + name;
    }
}
