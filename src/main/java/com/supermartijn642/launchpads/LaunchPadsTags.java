package com.supermartijn642.launchpads;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;

import java.util.EnumMap;
import java.util.Map;

public final class LaunchPadsTags {

    /**
     * Entities pads never launch: bosses, shulkers, and fixed or technical entities.
     */
    public static final TagKey<EntityType<?>> NEVER_LAUNCHED = TagKey.create(Registries.ENTITY_TYPE, LaunchPads.identifier("never_launched"));
    public static final TagKey<EntityType<?>> BOSSES = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("c", "bosses"));
    public static final TagKey<Item> LAUNCH_PADS = TagKey.create(Registries.ITEM, LaunchPads.identifier("launch_pads"));
    public static final TagKey<Item> DYES = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "dyes"));
    private static final Map<DyeColor,TagKey<Item>> DYES_BY_COLOR = new EnumMap<>(DyeColor.class);

    static{
        for(DyeColor color : DyeColor.values())
            DYES_BY_COLOR.put(color, TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "dyes/" + color.getSerializedName())));
    }

    public static TagKey<Item> dyes(DyeColor color){
        return DYES_BY_COLOR.get(color);
    }

    private LaunchPadsTags(){
    }
}
