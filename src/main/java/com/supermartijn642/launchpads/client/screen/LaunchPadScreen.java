package com.supermartijn642.launchpads.client.screen;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.client.screen.components.SettingRow;
import com.supermartijn642.launchpads.pad.EntityKind;
import com.supermartijn642.launchpads.pad.KindFilters;
import com.supermartijn642.launchpads.pad.PadData;
import com.supermartijn642.launchpads.pad.TrajectoryMode;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public class LaunchPadScreen extends MainPadScreen {

    private static final int SETTINGS_X = 202, SETTINGS_WIDTH = 107;

    private SettingRow trajectoryRow;
    private int behaviourY;

    public LaunchPadScreen(LaunchPadBlockEntity pad, PadScreenState state){
        super(pad, state, 224, 7, 24, 190, 145);
    }

    @Override
    protected void addWidgets(LaunchPadBlockEntity pad){
        super.addWidgets(pad);
        int y = 37;
        for(EntityKind kind : EntityKind.values()){
            if(!KindFilters.isKindAllowedByConfig(kind))
                continue;
            this.addKindButton(kind, SETTINGS_X, y, SETTINGS_WIDTH);
            y += 19;
        }
        this.behaviourY = y + 5;
        y += 16;
        this.addPowerRow(SETTINGS_X, y, SETTINGS_WIDTH, 28);
        this.trajectoryRow = this.addWidget(new SettingRow(this, SETTINGS_X, y + 30, SETTINGS_WIDTH, 28, "launchpads.screen.show_trajectory", 2, this::toggleTrajectory, this::toggleTrajectory));
        this.addRangeLine(SETTINGS_X, y + 63, SETTINGS_WIDTH);
    }

    @Override
    protected void renderPage(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY, LaunchPadBlockEntity pad, PadData data){
        super.renderPage(context, helper, mouseX, mouseY, pad, data);
        GuiGraphicsExtractor graphics = context.guiGraphics();
        NeonGui.text(graphics, context.font(), TextComponents.translation("launchpads.screen.launches").get(), SETTINGS_X, 26, NeonGui.MUTED);
        NeonGui.text(graphics, context.font(), TextComponents.translation("launchpads.screen.behaviour").get(), SETTINGS_X, this.behaviourY, NeonGui.MUTED);
        boolean shown = data.trajectory() != TrajectoryMode.OFF;
        this.trajectoryRow.update(shown ? 1 : 0, TextComponents.translation(shown ? "launchpads.screen.on" : "launchpads.screen.off").get(),
            () -> TextComponents.translation("launchpads.screen.show_trajectory.tooltip").get());
    }

    private void toggleTrajectory(){
        this.setTrajectory(this.data().trajectory() == TrajectoryMode.OFF ? TrajectoryMode.ACTIVE : TrajectoryMode.OFF);
    }
}
