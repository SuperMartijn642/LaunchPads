package com.supermartijn642.launchpads.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.supermartijn642.launchpads.LaunchPadsComponents;
import com.supermartijn642.launchpads.pad.NeonColor;
import com.supermartijn642.launchpads.pad.PadData;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemModels;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * Item model {@code launchpads:pad_color}: shows the model of the pad item's colour. A pad isn't a dye, so vanilla's
 * {@code dye} component can't be used to select on.
 */
public class PadItemModel implements ItemModel {

    public static final String TYPE = "pad_color";

    private final Map<DyeColor,ItemModel> models;
    private final ItemModel fallback;

    private PadItemModel(Map<DyeColor,ItemModel> models, ItemModel fallback){
        this.models = models;
        this.fallback = fallback;
    }

    @Override
    public void update(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver, ItemDisplayContext displayContext, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed){
        output.appendModelIdentityElement(this);
        PadData data = item.get(LaunchPadsComponents.PAD_DATA);
        DyeColor color = data == null ? NeonColor.DEFAULT : data.color();
        this.models.getOrDefault(color, this.fallback).update(output, item, resolver, displayContext, level, owner, seed);
    }

    public record Unbaked(Map<DyeColor,ItemModel.Unbaked> models, ItemModel.Unbaked fallback) implements ItemModel.Unbaked {

        public static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.unboundedMap(DyeColor.CODEC, ItemModels.CODEC).fieldOf("models").forGetter(Unbaked::models),
            ItemModels.CODEC.fieldOf("fallback").forGetter(Unbaked::fallback)
        ).apply(instance, Unbaked::new));

        @Override
        public MapCodec<Unbaked> type(){
            return CODEC;
        }

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver){
            this.models.values().forEach(model -> model.resolveDependencies(resolver));
            this.fallback.resolveDependencies(resolver);
        }

        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation){
            Map<DyeColor,ItemModel> baked = new EnumMap<>(DyeColor.class);
            this.models.forEach((color, model) -> baked.put(color, model.bake(context, transformation)));
            return new PadItemModel(baked, this.fallback.bake(context, transformation));
        }
    }
}
