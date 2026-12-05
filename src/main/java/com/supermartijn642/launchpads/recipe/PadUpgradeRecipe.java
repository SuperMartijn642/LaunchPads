package com.supermartijn642.launchpads.recipe;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.supermartijn642.launchpads.LaunchPadsComponents;
import com.supermartijn642.launchpads.block.LaunchPadBlock;
import com.supermartijn642.launchpads.pad.PadData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * A shaped recipe whose result, a pad, takes over the data of the pad among its ingredients: colour, power mode and trajectory,
 * and its target becomes target 1. Uses the same json as a shaped recipe.
 */
public class PadUpgradeRecipe extends NormalCraftingRecipe {

    public static final MapCodec<PadUpgradeRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(
        instance -> instance.group(
            Recipe.CommonInfo.MAP_CODEC.forGetter(recipe -> recipe.commonInfo),
            CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter(recipe -> recipe.bookInfo),
            ShapedRecipePattern.MAP_CODEC.forGetter(recipe -> recipe.pattern),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(recipe -> recipe.result)
        ).apply(instance, PadUpgradeRecipe::new)
    );
    public static final StreamCodec<RegistryFriendlyByteBuf,PadUpgradeRecipe> STREAM_CODEC = StreamCodec.composite(
        Recipe.CommonInfo.STREAM_CODEC, recipe -> recipe.commonInfo,
        CraftingRecipe.CraftingBookInfo.STREAM_CODEC, recipe -> recipe.bookInfo,
        ShapedRecipePattern.STREAM_CODEC, recipe -> recipe.pattern,
        ItemStackTemplate.STREAM_CODEC, recipe -> recipe.result,
        PadUpgradeRecipe::new
    );
    public static final RecipeSerializer<PadUpgradeRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    private final ShapedRecipePattern pattern;
    private final ItemStackTemplate result;

    public PadUpgradeRecipe(Recipe.CommonInfo commonInfo, CraftingRecipe.CraftingBookInfo bookInfo, ShapedRecipePattern pattern, ItemStackTemplate result){
        super(commonInfo, bookInfo);
        this.pattern = pattern;
        this.result = result;
    }

    @Override
    public RecipeSerializer<PadUpgradeRecipe> getSerializer(){
        return SERIALIZER;
    }

    @Override
    protected PlacementInfo createPlacementInfo(){
        return PlacementInfo.createFromOptionals(this.pattern.ingredients());
    }

    @Override
    public boolean matches(CraftingInput input, Level level){
        return this.pattern.matches(input);
    }

    @Override
    public ItemStack assemble(CraftingInput input){
        ItemStack result = this.result.create();
        if(!(result.getItem() instanceof BlockItem resultItem) || !(resultItem.getBlock() instanceof LaunchPadBlock resultBlock))
            return result;
        for(ItemStack stack : input.items()){
            PadData data = stack.get(LaunchPadsComponents.PAD_DATA);
            if(data == null)
                continue;
            PadData normalized = data.normalized(resultBlock.getType());
            if(!normalized.equals(PadData.defaultFor(resultBlock.getType())))
                result.set(LaunchPadsComponents.PAD_DATA, normalized);
            break;
        }
        return result;
    }

    @Override
    public List<RecipeDisplay> display(){
        return List.of(
            new ShapedCraftingRecipeDisplay(
                this.pattern.width(),
                this.pattern.height(),
                this.pattern.ingredients().stream().map(ingredient -> ingredient.map(Ingredient::display).orElse(SlotDisplay.Empty.INSTANCE)).toList(),
                new SlotDisplay.ItemStackSlotDisplay(this.result),
                new SlotDisplay.ItemSlotDisplay(Items.CRAFTING_TABLE)
            )
        );
    }
}
