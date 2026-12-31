package com.supermartijn642.launchpads.client.screen.components;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.launchpads.client.screen.NeonGui;
import com.supermartijn642.launchpads.client.screen.PadPreview;
import com.supermartijn642.launchpads.client.screen.PadScreen;
import com.supermartijn642.launchpads.pad.PadType;
import com.supermartijn642.launchpads.pad.TargetSlot;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

public class InfoBar extends PadWidget {

    public static final int HEIGHT = 26;

    private final int barWidth;
    private final PadType type;
    private final PadPreview preview;
    private TargetSlot slot = TargetSlot.EMPTY;
    private ItemStack icon = ItemStack.EMPTY;
    private boolean renaming;

    public InfoBar(PadScreen screen, int x, int y, int barWidth, PadType type, PadPreview preview){
        // The buttons to rename and clear the target are behind the text
        super(screen, x, y, barWidth - (type.isAdvanced() ? 40 : 24), HEIGHT);
        this.barWidth = barWidth;
        this.type = type;
        this.preview = preview;
    }

    public void update(TargetSlot slot, boolean renaming){
        if(slot.block() != this.slot.block())
            this.icon = NeonGui.blockIcon(slot.block());
        this.slot = slot;
        this.renaming = renaming;
    }

    /**
     * Without a width there's no tooltip.
     */
    @Override
    public int width(){
        return this.slot.hasTarget() && !this.renaming ? super.width() : 0;
    }

    @Override
    public Component getNarrationMessage(){
        return this.slot.displayName();
    }

    private Component coordinates(){
        BlockPos pos = this.slot.pos().get().pos();
        return TextComponents.translation("launchpads.screen.target_coordinates", pos.getX(), pos.getY(), pos.getZ()).get();
    }

    private @Nullable Component flight(){
        double time = this.preview.flightTime();
        return time < 0 ? null : TextComponents.translation("launchpads.aim.flight", String.format(Locale.ROOT, "%.1f", time / 20)).get();
    }

    @Override
    public List<Component> tooltip(){
        List<Component> lines = this.titled(this.slot.displayName(), this.coordinates());
        Component flight = this.flight();
        if(flight != null)
            lines.add(flight);
        lines.add(this.preview.shownCheck().statusText(this.type).copy().withColor(this.preview.isReachable() ? NeonGui.OK : NeonGui.BAD));
        return lines;
    }

    @Override
    protected void draw(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY){
        GuiGraphicsExtractor graphics = context.guiGraphics();
        Font font = context.font();
        if(!this.slot.hasTarget()){
            NeonGui.text(graphics, font, TextComponents.translation("launchpads.target.none").get(), this.x + 6, this.y + 5, NeonGui.INK);
            NeonGui.text(graphics, font, NeonGui.ellipsize(font, TextComponents.translation("launchpads.screen.no_target.hint").get(), this.barWidth - 12), this.x + 6, this.y + 14, NeonGui.MUTED);
            return;
        }
        graphics.item(this.icon, this.x + 5, this.y + 5);
        if(this.renaming)
            return;

        int textX = this.x + 26, right = this.x + this.width;
        boolean reachable = this.preview.isReachable();
        NeonGui.Icon mark = reachable ? NeonGui.Icon.CHECK : NeonGui.Icon.BAD;
        mark.drawCentered(graphics, right - mark.width(), this.y, mark.width(), this.height, reachable ? NeonGui.OK : NeonGui.BAD);
        NeonGui.text(graphics, font, NeonGui.ellipsize(font, this.slot.displayName(), right - 12 - textX), textX, this.y + 5, NeonGui.INK);
        Component coordinates = this.coordinates(), flight = this.flight();
        Component line = flight == null ? coordinates : TextComponents.translation("launchpads.aim.line", coordinates, flight).get();
        NeonGui.text(graphics, font, font.width(line) <= right - textX ? line : NeonGui.ellipsize(font, coordinates, right - textX), textX, this.y + 14, NeonGui.MUTED);
    }
}
