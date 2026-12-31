package com.supermartijn642.launchpads.client.screen.components;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorType;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.CursorTypes;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.BaseWidget;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.launchpads.client.screen.NeonGui;
import com.supermartijn642.launchpads.client.screen.PadScreen;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public abstract class PadWidget extends BaseWidget {

    private static final int TOOLTIP_WIDTH = 200;

    protected final PadScreen screen;
    private final @Nullable Runnable leftAction, rightAction;
    private boolean visible = true;

    public PadWidget(PadScreen screen, int x, int y, int width, int height, @Nullable Runnable leftAction, @Nullable Runnable rightAction){
        super(x, y, width, height);
        this.screen = screen;
        this.leftAction = leftAction;
        this.rightAction = rightAction;
    }

    public PadWidget(PadScreen screen, int x, int y, int width, int height){
        this(screen, x, y, width, height, null, null);
    }

    /**
     * Hidden widgets have no width, so Core Lib doesn't focus them.
     */
    @Override
    public int width(){
        return this.visible ? super.width() : 0;
    }

    public void setVisible(boolean visible){
        this.visible = visible;
    }

    public boolean isVisible(){
        return this.visible;
    }

    public boolean contains(int mouseX, int mouseY){
        return NeonGui.inside(mouseX, mouseY, this.x, this.y, this.width(), this.height);
    }

    protected boolean isClickable(){
        return this.leftAction != null || this.rightAction != null;
    }

    protected void leftClicked(int mouseX){
        if(this.leftAction != null)
            this.leftAction.run();
    }

    protected void rightClicked(){
        if(this.rightAction != null)
            this.rightAction.run();
    }

    public List<Component> tooltip(){
        return List.of();
    }

    protected abstract void draw(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY);

    @Override
    public void render(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY){
        if(this.visible)
            this.draw(context, helper, mouseX, mouseY);
    }

    @Override
    public @Nullable CursorType curser(int mouseX, int mouseY){
        return this.isClickable() ? CursorTypes.pointingHand() : null;
    }

    @Override
    public boolean mousePressed(int mouseX, int mouseY, MouseButtonInfo info, boolean isDoubleClick, boolean hasBeenHandled){
        if(hasBeenHandled || !this.contains(mouseX, mouseY) || !this.isClickable())
            return false;
        if(info.button() == InputConstants.MOUSE_BUTTON_LEFT)
            this.leftClicked(mouseX);
        else if(info.button() == InputConstants.MOUSE_BUTTON_RIGHT)
            this.rightClicked();
        return true;
    }

    protected static List<Component> wrap(Component text){
        List<Component> lines = new ArrayList<>();
        for(FormattedText line : ClientUtils.getFontRenderer().getSplitter().splitLines(text, TOOLTIP_WIDTH, Style.EMPTY))
            lines.add(TextComponents.string(line.getString(Integer.MAX_VALUE)).get());
        return lines;
    }

    protected List<Component> titled(Component title, @Nullable Component text){
        List<Component> lines = new ArrayList<>();
        lines.add(title.copy().withColor(NeonGui.core(this.screen.color())));
        if(text != null)
            lines.addAll(wrap(text));
        return lines;
    }
}
