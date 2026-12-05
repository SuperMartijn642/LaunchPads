package com.supermartijn642.launchpads.generators;

import com.supermartijn642.core.generator.ItemInfoGenerator;
import com.supermartijn642.core.generator.ResourceCache;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.client.PadItemModel;
import com.supermartijn642.launchpads.pad.NeonColor;
import com.supermartijn642.launchpads.pad.PadType;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.world.item.DyeColor;

import java.util.EnumMap;
import java.util.Map;

public class LaunchPadsItemInfoGenerator extends ItemInfoGenerator {

    public LaunchPadsItemInfoGenerator(ResourceCache cache){
        super(LaunchPads.MODID, cache);
    }

    @Override
    public void generate(){
        // Pad items show the pad at rest in the colour saved on the item
        for(PadType type : PadType.values()){
            Map<DyeColor,ItemModel.Unbaked> models = new EnumMap<>(DyeColor.class);
            for(DyeColor color : DyeColor.values())
                models.put(color, ItemModelUtils.plainModel(LaunchPads.identifier(LaunchPadsModelGenerator.itemModel(type, color))));
            this.info(LaunchPads.getItem(type)).model(new PadItemModel.Unbaked(models, models.get(NeonColor.DEFAULT)));
        }
    }
}
