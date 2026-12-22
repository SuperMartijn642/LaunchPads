package com.supermartijn642.launchpads.compat.jei;

import com.supermartijn642.core.gui.WidgetScreen;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.client.screen.PadScreen;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Lets items be dragged from JEI into the pad screen's item filter slots. The recipes show up in JEI's own crafting category.
 */
@JeiPlugin
public class LaunchPadsJEIPlugin implements IModPlugin {

    @Override
    public ResourceLocation getPluginUid(){
        return LaunchPads.identifier("plugin");
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void registerGuiHandlers(IGuiHandlerRegistration registration){
        registration.addGhostIngredientHandler((Class<WidgetScreen<?>>)(Class)WidgetScreen.class, new GhostHandler());
    }

    private static class GhostHandler implements IGhostIngredientHandler<WidgetScreen<?>> {

        @Override
        public <I> List<Target<I>> getTargetsTyped(WidgetScreen<?> screen, ITypedIngredient<I> ingredient, boolean doStart){
            if(!(screen.getWidget() instanceof PadScreen pad))
                return List.of();
            Optional<ItemStack> stack = ingredient.getItemStack();
            if(stack.isEmpty() || stack.get().isEmpty())
                return List.of();
            int offsetX = (screen.width - pad.width()) / 2 + pad.left();
            int offsetY = (screen.height - pad.height()) / 2 + pad.top();
            List<int[]> slots = pad.ghostItemSlots();
            List<Target<I>> targets = new ArrayList<>(slots.size());
            for(int i = 0; i < slots.size(); i++){
                int[] slot = slots.get(i);
                int index = i;
                Rect2i area = new Rect2i(offsetX + slot[0], offsetY + slot[1], slot[2], slot[3]);
                targets.add(new Target<>() {
                    @Override
                    public Rect2i getArea(){
                        return area;
                    }

                    @Override
                    public void accept(I ignored){
                        pad.acceptGhostItem(index, stack.get());
                    }
                });
            }
            return targets;
        }

        @Override
        public void onComplete(){
        }
    }
}
