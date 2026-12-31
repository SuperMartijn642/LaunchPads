package com.supermartijn642.launchpads.compat.jei;

import com.supermartijn642.core.gui.WidgetScreen;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.client.screen.ItemFilterScreen;
import com.supermartijn642.launchpads.client.screen.PadScreen;
import com.supermartijn642.launchpads.client.screen.components.ItemSlot;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.gui.handlers.IGuiProperties;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@JeiPlugin
public class LaunchPadsJEIPlugin implements IModPlugin {

    @Override
    public ResourceLocation getPluginUid(){
        return LaunchPads.identifier("plugin");
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void registerGuiHandlers(IGuiHandlerRegistration registration){
        Class<WidgetScreen<?>> screenClass = (Class<WidgetScreen<?>>)(Class)WidgetScreen.class;
        // JEI only shows its item list next to screens without slots when it knows their size
        registration.addGuiScreenHandler(screenClass, screen -> screen.getWidget() instanceof PadScreen pad ? ScreenArea.of(screen, pad) : null);
        registration.addGhostIngredientHandler(screenClass, new GhostHandler());
    }

    private record ScreenArea(Class<? extends Screen> screenClass, int guiLeft, int guiTop, int guiXSize, int guiYSize, int screenWidth, int screenHeight) implements IGuiProperties {

        static ScreenArea of(WidgetScreen<?> screen, PadScreen pad){
            int left = (screen.width - pad.width()) / 2 + pad.left();
            int top = (screen.height - pad.height()) / 2 + pad.top();
            return new ScreenArea(screen.getClass(), left, top, pad.width(), pad.height(), screen.width, screen.height);
        }
    }

    private static class GhostHandler implements IGhostIngredientHandler<WidgetScreen<?>> {

        @Override
        public <I> List<Target<I>> getTargetsTyped(WidgetScreen<?> screen, ITypedIngredient<I> ingredient, boolean doStart){
            if(!(screen.getWidget() instanceof ItemFilterScreen pad))
                return List.of();
            Optional<ItemStack> stack = ingredient.getItemStack();
            if(stack.isEmpty() || stack.get().isEmpty())
                return List.of();
            ScreenArea screenArea = ScreenArea.of(screen, pad);
            List<ItemSlot> slots = pad.filterSlots();
            List<Target<I>> targets = new ArrayList<>(slots.size());
            for(int i = 0; i < slots.size(); i++){
                ItemSlot slot = slots.get(i);
                int index = i;
                Rect2i area = new Rect2i(screenArea.guiLeft() + slot.left(), screenArea.guiTop() + slot.top(), slot.width(), slot.height());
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
