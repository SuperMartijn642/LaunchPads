package com.supermartijn642.launchpads.client;

import com.supermartijn642.launchpads.LaunchPadsComponents;
import com.supermartijn642.launchpads.pad.NeonColor;
import com.supermartijn642.launchpads.pad.PadData;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ClampedItemPropertyFunction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class PadItemModel implements ClampedItemPropertyFunction {

    /**
     * A pad isn't a dye, so vanilla has no property for its colour.
     */
    public static final String TYPE = "pad_color";

    /**
     * Property values are clamped to 1.
     */
    public static float colorValue(DyeColor color){
        return color.getId() / 16f;
    }

    @Override
    public float unclampedCall(ItemStack item, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed){
        PadData data = item.get(LaunchPadsComponents.PAD_DATA);
        return colorValue(data == null ? NeonColor.DEFAULT : data.color());
    }
}
