package com.supermartijn642.launchpads.client;

import com.supermartijn642.launchpads.LaunchPadsComponents;
import com.supermartijn642.launchpads.generators.LaunchPadsModelGenerator;
import com.supermartijn642.launchpads.pad.NeonColor;
import com.supermartijn642.launchpads.pad.PadData;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ClampedItemPropertyFunction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Item model property {@code launchpads:pad_color}: the pad items' models have an override for each colour. A pad isn't a dye, so
 * vanilla has no property for its colour.
 */
public class PadItemModel implements ClampedItemPropertyFunction {

    public static final String TYPE = "pad_color";

    @Override
    public float unclampedCall(ItemStack item, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed){
        PadData data = item.get(LaunchPadsComponents.PAD_DATA);
        return LaunchPadsModelGenerator.colorValue(data == null ? NeonColor.DEFAULT : data.color());
    }
}
