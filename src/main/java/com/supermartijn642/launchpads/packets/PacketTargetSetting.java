package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.pad.KindFilters;
import com.supermartijn642.launchpads.pad.TargetSlot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;

/**
 * Changes one target of a pad: its name, arc height or filters, or clears it.
 */
public class PacketTargetSetting extends PadPacket {

    public enum Setting {
        NAME, ARC_HEIGHT, FILTERS, CLEAR
    }

    /**
     * The most bytes the filters of a target may take. They are sent to every player near the pad, and too much data at once
     * disconnects them.
     */
    private static final int MAX_FILTERS_SIZE = 32 * 1024;

    private int index;
    private Setting setting;
    private String name = "";
    private int arcHeight;
    private KindFilters filters = KindFilters.DEFAULT;
    private int filtersSize;

    private PacketTargetSetting(BlockPos pos, int index, Setting setting){
        super(pos);
        this.index = index;
        this.setting = setting;
    }

    public PacketTargetSetting(){
    }

    public static PacketTargetSetting name(BlockPos pos, int index, String name){
        PacketTargetSetting packet = new PacketTargetSetting(pos, index, Setting.NAME);
        packet.name = name;
        return packet;
    }

    public static PacketTargetSetting arcHeight(BlockPos pos, int index, int arcHeight){
        PacketTargetSetting packet = new PacketTargetSetting(pos, index, Setting.ARC_HEIGHT);
        packet.arcHeight = arcHeight;
        return packet;
    }

    public static PacketTargetSetting filters(BlockPos pos, int index, KindFilters filters){
        PacketTargetSetting packet = new PacketTargetSetting(pos, index, Setting.FILTERS);
        packet.filters = filters;
        return packet;
    }

    public static PacketTargetSetting clear(BlockPos pos, int index){
        return new PacketTargetSetting(pos, index, Setting.CLEAR);
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        super.write(buffer);
        buffer.writeVarInt(this.index);
        buffer.writeEnum(this.setting);
        switch(this.setting){
            case NAME -> buffer.writeUtf(this.name, TargetSlot.MAX_NAME_LENGTH);
            case ARC_HEIGHT -> buffer.writeVarInt(this.arcHeight);
            case FILTERS -> KindFilters.STREAM_CODEC.encode((RegistryFriendlyByteBuf)buffer, this.filters);
            case CLEAR -> {
            }
        }
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        super.read(buffer);
        this.index = buffer.readVarInt();
        this.setting = buffer.readEnum(Setting.class);
        switch(this.setting){
            case NAME -> this.name = buffer.readUtf(TargetSlot.MAX_NAME_LENGTH);
            case ARC_HEIGHT -> this.arcHeight = buffer.readVarInt();
            case FILTERS -> {
                int start = buffer.readerIndex();
                this.filters = KindFilters.STREAM_CODEC.decode((RegistryFriendlyByteBuf)buffer);
                this.filtersSize = buffer.readerIndex() - start;
            }
            case CLEAR -> {
            }
        }
    }

    @Override
    protected void handle(LaunchPadBlockEntity pad, PacketContext context){
        if(!pad.isViewer(context.getPlayer()))
            return;
        switch(this.setting){
            case NAME -> pad.setTargetName(this.index, this.name);
            case ARC_HEIGHT -> pad.setArcHeight(this.index, this.arcHeight);
            case FILTERS -> {
                if(this.filtersSize <= MAX_FILTERS_SIZE && this.filters.canBeSaved(context.getWorld().registryAccess()))
                    pad.setFilters(this.index, this.filters);
            }
            case CLEAR -> pad.clearTarget(this.index);
        }
    }
}
