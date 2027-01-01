package com.supermartijn642.launchpads.client.screen;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.LaunchPadsConfig;
import com.supermartijn642.launchpads.LaunchPadsSounds;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.client.screen.components.SettingRow;
import com.supermartijn642.launchpads.client.screen.components.TargetTab;
import com.supermartijn642.launchpads.packets.PacketSetActiveTarget;
import com.supermartijn642.launchpads.packets.PacketSetGroupLaunch;
import com.supermartijn642.launchpads.packets.PacketSetLaunchDelay;
import com.supermartijn642.launchpads.packets.PacketSetTargetMode;
import com.supermartijn642.launchpads.pad.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public class AdvancedLaunchPadScreen extends MainPadScreen {

    private static final int SETTINGS_X = 7, SETTINGS_WIDTH = 108, SETTING_HEIGHT = 34;
    private static final int PANEL_X = 120, PANEL_Y = 41, PANEL_WIDTH = 189;
    private static final int LAUNCH_DELAYS = PadData.MAX_LAUNCH_DELAY + 1;

    private final List<TargetTab> tabs = new ArrayList<>();
    private SettingRow targetModeRow, groupLaunchRow, launchDelayRow, trajectoryRow;

    public AdvancedLaunchPadScreen(LaunchPadBlockEntity pad, PadScreenState state){
        super(pad, state, 236, PANEL_X + 5, 46, PANEL_WIDTH - 10, 70);
    }

    @Override
    protected void addWidgets(LaunchPadBlockEntity pad){
        super.addWidgets(pad);
        this.targetModeRow = this.addSetting(37, "launchpads.screen.target_mode", TargetMode.values().length,
            () -> this.setTargetMode(this.data().targetMode().next()), () -> this.setTargetMode(this.data().targetMode().previous()));
        this.groupLaunchRow = this.addSetting(73, "launchpads.screen.group_launch", 2, this::toggleGroupLaunch, this::toggleGroupLaunch);
        this.launchDelayRow = this.addSetting(109, "launchpads.screen.launch_delay", LAUNCH_DELAYS, () -> this.cycleLaunchDelay(1), () -> this.cycleLaunchDelay(-1));
        this.addPowerRow(SETTINGS_X, 145, SETTINGS_WIDTH, SETTING_HEIGHT);
        this.trajectoryRow = this.addSetting(181, "launchpads.screen.show_trajectory", TrajectoryMode.values().length, () -> this.cycleTrajectory(1), () -> this.cycleTrajectory(-1));
        this.addRangeLine(SETTINGS_X, 221, SETTINGS_WIDTH);

        int targets = pad.getPadType().targets();
        for(int i = 0; i < targets; i++){
            int index = i;
            int from = Math.round(i * (PANEL_WIDTH + 2) / (float)targets), to = Math.round((i + 1) * (PANEL_WIDTH + 2) / (float)targets) - 2;
            this.tabs.add(this.addWidget(new TargetTab(this, PANEL_X + from, PANEL_Y, to - from, i, () -> this.selectTarget(index))));
        }
        int index = 0;
        for(EntityKind kind : EntityKind.values()){
            if(!KindFilters.isKindAllowedByConfig(kind))
                continue;
            this.addKindButton(kind, PANEL_X + 5 + 91 * (index % 2), 169 + 19 * (index / 2), 88);
            index++;
        }
    }

    private SettingRow addSetting(int y, String translationKey, int options, Runnable next, Runnable previous){
        return this.addWidget(new SettingRow(this, SETTINGS_X, y, SETTINGS_WIDTH, SETTING_HEIGHT, translationKey, options, next, previous));
    }

    @Override
    protected void renderPage(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY, LaunchPadBlockEntity pad, PadData data){
        super.renderPage(context, helper, mouseX, mouseY, pad, data);
        GuiGraphicsExtractor graphics = context.guiGraphics();
        NeonGui.text(graphics, context.font(), TextComponents.translation("launchpads.screen.whole_pad").get(), SETTINGS_X, 26, NeonGui.MUTED);
        graphics.outline(PANEL_X, PANEL_Y, PANEL_WIDTH, 188, NeonGui.core(this.color()));

        TargetMode targetMode = data.targetMode();
        this.targetModeRow.update(targetMode.ordinal(), TextComponents.translation(targetMode.translationKey()).get(),
            () -> TextComponents.translation(targetMode.translationKey() + ".tooltip").get());
        boolean groupLaunch = data.groupLaunch();
        this.groupLaunchRow.update(groupLaunch ? 1 : 0, TextComponents.translation(groupLaunch ? "launchpads.screen.on" : "launchpads.screen.off").get(),
            () -> TextComponents.translation("launchpads.screen.group_launch.tooltip", LaunchPadsConfig.groupLaunchMaxEntities.get(), LaunchPadsConfig.groupLaunchMaxPlayers.get()).get());
        this.launchDelayRow.update(data.launchDelay(), delayText(data.launchDelay()),
            () -> TextComponents.translation("launchpads.screen.launch_delay.tooltip").get());
        this.trajectoryRow.update(data.trajectory().ordinal(), TextComponents.translation(data.trajectory().translationKey()).get(),
            () -> TextComponents.translation("launchpads.screen.show_trajectory.tooltip").get());

        // A pad that was just replaced by a Launch Pad has fewer targets
        int targets = Math.min(this.tabs.size(), data.targets().size());
        for(int i = 0; i < targets; i++)
            this.tabs.get(i).update(data.target(i), i == this.state.shownTarget, i == data.activeTarget());
    }

    private static Component delayText(int delay){
        if(delay == 0)
            return TextComponents.translation("launchpads.screen.off").get();
        String seconds = (delay / 2) + (delay % 2 == 1 ? ".5" : "");
        return TextComponents.translation("launchpads.screen.launch_delay.seconds", seconds).get();
    }

    private void setTargetMode(TargetMode targetMode){
        this.state.targetMode.set(targetMode);
        LaunchPads.CHANNEL.sendToServer(new PacketSetTargetMode(this.blockEntityPos, targetMode));
        this.play(LaunchPadsSounds.SCREEN_ON);
    }

    private void toggleGroupLaunch(){
        PadData data = this.data();
        PadData toggled = data.withGroupLaunch(!data.groupLaunch());
        boolean groupLaunch = toggled.groupLaunch();
        this.state.groupLaunch.set(groupLaunch);
        // The server changes the delay in the same way
        if(toggled.launchDelay() != data.launchDelay())
            this.state.launchDelay.set(toggled.launchDelay());
        LaunchPads.CHANNEL.sendToServer(new PacketSetGroupLaunch(this.blockEntityPos, groupLaunch));
        this.play(groupLaunch ? LaunchPadsSounds.SCREEN_ON : LaunchPadsSounds.SCREEN_OFF);
    }

    private void cycleLaunchDelay(int step){
        int launchDelay = Math.floorMod(this.data().launchDelay() + step, LAUNCH_DELAYS);
        this.state.launchDelay.set(launchDelay);
        LaunchPads.CHANNEL.sendToServer(new PacketSetLaunchDelay(this.blockEntityPos, launchDelay));
        this.play(launchDelay == 0 ? LaunchPadsSounds.SCREEN_OFF : LaunchPadsSounds.SCREEN_ON);
    }

    private void cycleTrajectory(int step){
        TrajectoryMode[] trajectories = TrajectoryMode.values();
        this.setTrajectory(trajectories[Math.floorMod(this.data().trajectory().ordinal() + step, trajectories.length)]);
    }

    private void selectTarget(int index){
        if(index != this.state.shownTarget){
            this.arcHeightSlider.release();
            this.state.shownTarget = index;
            this.play(LaunchPadsSounds.SCREEN_ON);
        }
        PadData data = this.data();
        if(data.targetMode() == TargetMode.MANUAL && data.target(index).hasTarget() && data.activeTarget() != index){
            this.state.activeTarget.set(index);
            LaunchPads.CHANNEL.sendToServer(new PacketSetActiveTarget(this.blockEntityPos, index));
        }
    }
}
