package com.supermartijn642.launchpads.generators;

import com.supermartijn642.core.generator.AdvancementGenerator;
import com.supermartijn642.core.generator.ResourceCache;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.LaunchPadsTriggers;
import net.minecraft.advancements.criterion.PlayerTrigger;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

import java.util.Optional;

public class LaunchPadsAdvancementGenerator extends AdvancementGenerator {

    public LaunchPadsAdvancementGenerator(ResourceCache cache){
        super(LaunchPads.MODID, cache);
    }

    @Override
    public void generate(){
        // The tab, unlocked by getting a Launch Pad
        this.advancement("root")
            .icon(LaunchPads.launch_pad_item)
            .background("minecraft", "block/polished_blackstone")
            .dontShowToast()
            .dontAnnounceToChat()
            .hasItemsCriterion("has_launch_pad", LaunchPads.launch_pad_item);

        this.task("liftoff", "root", Items.WIND_CHARGE, LaunchPadsTriggers.LIFTOFF);
        this.task("pinpoint", "liftoff", Items.TARGET, LaunchPadsTriggers.PINPOINT);
        this.task("sorting_office", "liftoff", LaunchPads.advanced_launch_pad_item, LaunchPadsTriggers.SORTING_OFFICE);
    }

    private void task(String name, String parent, ItemLike icon, PlayerTrigger trigger){
        this.advancement(name)
            .parent(parent)
            .icon(icon)
            .criterion(name, trigger, new PlayerTrigger.TriggerInstance(Optional.empty()));
    }
}
