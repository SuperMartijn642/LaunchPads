package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.pad.PowerMode;
import com.supermartijn642.launchpads.pad.TargetMode;
import com.supermartijn642.launchpads.pad.TrajectoryMode;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Changes one of a pad's settings from its screen, or tells the server the screen closed. Only players the server opened the
 * screen for can change settings, so a protected pad stays as it is.
 */
public class PacketPadSetting extends PadPacket {

    public enum Setting {
        POWER, TRAJECTORY, TARGET_MODE, GROUP_LAUNCH, LAUNCH_DELAY, ACTIVE_TARGET, SCREEN_CLOSED
    }

    private Setting setting;
    private int value;

    public PacketPadSetting(BlockPos pos, Setting setting, int value){
        super(pos);
        this.setting = setting;
        this.value = value;
    }

    public PacketPadSetting(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        super.write(buffer);
        buffer.writeEnum(this.setting);
        buffer.writeVarInt(this.value);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        super.read(buffer);
        this.setting = buffer.readEnum(Setting.class);
        this.value = buffer.readVarInt();
    }

    @Override
    protected double maxDistance(LaunchPadBlockEntity pad){
        return this.setting == Setting.SCREEN_CLOSED ? Double.MAX_VALUE : super.maxDistance(pad);
    }

    @Override
    protected void handle(LaunchPadBlockEntity pad, PacketContext context){
        if(this.setting != Setting.SCREEN_CLOSED && !pad.isViewer(context.getPlayer()))
            return;
        switch(this.setting){
            case POWER -> {
                if(this.value >= 0 && this.value < PowerMode.values().length)
                    pad.setPower(PowerMode.values()[this.value]);
            }
            case TRAJECTORY -> {
                if(this.value >= 0 && this.value < TrajectoryMode.values().length)
                    pad.setTrajectory(TrajectoryMode.values()[this.value]);
            }
            case TARGET_MODE -> {
                if(pad.getPadType().isAdvanced() && this.value >= 0 && this.value < TargetMode.values().length)
                    pad.setTargetMode(TargetMode.values()[this.value]);
            }
            case GROUP_LAUNCH -> {
                if(pad.getPadType().isAdvanced())
                    pad.setGroupLaunch(this.value != 0);
            }
            case LAUNCH_DELAY -> {
                if(pad.getPadType().isAdvanced())
                    pad.setLaunchDelay(this.value);
            }
            case ACTIVE_TARGET -> pad.setActiveTarget(this.value);
            case SCREEN_CLOSED -> pad.closeScreen(context.getPlayer());
        }
    }
}
