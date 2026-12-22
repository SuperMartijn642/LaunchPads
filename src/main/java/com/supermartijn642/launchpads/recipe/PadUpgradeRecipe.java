package com.supermartijn642.launchpads.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.supermartijn642.launchpads.LaunchPadsComponents;
import com.supermartijn642.launchpads.block.LaunchPadBlock;
import com.supermartijn642.launchpads.pad.ItemStackTemplate;
import com.supermartijn642.launchpads.pad.PadData;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

/**
 * A shaped recipe whose result, a pad, takes over the data of the pad among its ingredients: colour, power mode and trajectory,
 * and its target becomes target 1. Uses the same json as a shaped recipe.
 */
public class PadUpgradeRecipe implements CraftingRecipe {

    public static final MapCodec<PadUpgradeRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(
        instance -> instance.group(
            Codec.BOOL.optionalFieldOf("show_notification", true).forGetter(recipe -> recipe.showNotification),
            CraftingBookCategory.CODEC.fieldOf("category").orElse(CraftingBookCategory.MISC).forGetter(recipe -> recipe.category),
            Codec.STRING.optionalFieldOf("group", "").forGetter(recipe -> recipe.group),
            ShapedRecipePattern.MAP_CODEC.forGetter(recipe -> recipe.pattern),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(recipe -> recipe.result)
        ).apply(instance, PadUpgradeRecipe::new)
    );
    public static final StreamCodec<RegistryFriendlyByteBuf,PadUpgradeRecipe> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, recipe -> recipe.showNotification,
        CraftingBookCategory.STREAM_CODEC, recipe -> recipe.category,
        ByteBufCodecs.STRING_UTF8, recipe -> recipe.group,
        ShapedRecipePattern.STREAM_CODEC, recipe -> recipe.pattern,
        ItemStackTemplate.STREAM_CODEC, recipe -> recipe.result,
        PadUpgradeRecipe::new
    );
    public static final RecipeSerializer<PadUpgradeRecipe> SERIALIZER = new RecipeSerializer<>() {
        @Override
        public MapCodec<PadUpgradeRecipe> codec(){
            return MAP_CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf,PadUpgradeRecipe> streamCodec(){
            return STREAM_CODEC;
        }
    };

    private final boolean showNotification;
    private final CraftingBookCategory category;
    private final String group;
    private final ShapedRecipePattern pattern;
    private final ItemStackTemplate result;

    public PadUpgradeRecipe(boolean showNotification, CraftingBookCategory category, String group, ShapedRecipePattern pattern, ItemStackTemplate result){
        this.showNotification = showNotification;
        this.category = category;
        this.group = group;
        this.pattern = pattern;
        this.result = result;
    }

    @Override
    public RecipeSerializer<PadUpgradeRecipe> getSerializer(){
        return SERIALIZER;
    }

    @Override
    public boolean showNotification(){
        return this.showNotification;
    }

    @Override
    public CraftingBookCategory category(){
        return this.category;
    }

    @Override
    public String getGroup(){
        return this.group;
    }

    @Override
    public NonNullList<Ingredient> getIngredients(){
        return this.pattern.ingredients();
    }

    @Override
    public boolean matches(CraftingInput input, Level level){
        return this.pattern.matches(input);
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries){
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
    public ItemStack getResultItem(HolderLookup.Provider registries){
        return this.result.create();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height){
        return width >= this.pattern.width() && height >= this.pattern.height();
    }

    @Override
    public boolean isIncomplete(){
        // The empty spots of the pattern are ingredients without items
        NonNullList<Ingredient> ingredients = this.getIngredients();
        return ingredients.isEmpty() || ingredients.stream().filter(ingredient -> !ingredient.isEmpty()).anyMatch(ingredient -> ingredient.getItems().length == 0);
    }
}
