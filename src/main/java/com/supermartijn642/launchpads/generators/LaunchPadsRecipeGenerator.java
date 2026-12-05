package com.supermartijn642.launchpads.generators;

import com.supermartijn642.core.generator.RecipeGenerator;
import com.supermartijn642.core.generator.ResourceCache;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.recipe.PadUpgradeRecipe;
import net.minecraft.world.item.Items;

public class LaunchPadsRecipeGenerator extends RecipeGenerator {

    public LaunchPadsRecipeGenerator(ResourceCache cache){
        super(LaunchPads.MODID, cache);
    }

    @Override
    public void generate(){
        this.shaped(LaunchPads.launch_pad_item)
            .pattern("III", "GWG", "BBB")
            .input('I', Items.IRON_INGOT)
            .input('G', Items.GLOWSTONE)
            .input('W', Items.WIND_CHARGE)
            .input('B', Items.POLISHED_BLACKSTONE)
            .unlockedBy(Items.WIND_CHARGE);
        // Upgrading keeps the pad's data
        this.shaped(LaunchPads.advanced_launch_pad_item)
            .pattern("IWI", "DPD", "IWI")
            .input('I', Items.IRON_INGOT)
            .input('W', Items.WIND_CHARGE)
            .input('D', Items.DIAMOND)
            .input('P', LaunchPads.launch_pad_item)
            .unlockedBy(LaunchPads.launch_pad_item)
            .customSerializer(PadUpgradeRecipe.SERIALIZER);
    }
}
