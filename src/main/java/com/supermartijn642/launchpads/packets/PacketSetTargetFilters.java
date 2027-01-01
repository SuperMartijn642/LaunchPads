package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.pad.KindFilters;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;

public class PacketSetTargetFilters extends PadPacket {

    /**
     * The most bytes the filters of a target may take. They are sent to every player near the pad, and too much data at once
     * disconnects them.
     */
    private static final int MAX_FILTERS_SIZE = 32 * 1024;

    private int index;
    private KindFilters filters;
    private int filtersSize;

    public PacketSetTargetFilters(BlockPos pos, int index, KindFilters filters){
        super(pos);
        this.index = index;
        this.filters = filters;
    }

    public PacketSetTargetFilters(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        super.write(buffer);
        buffer.writeVarInt(this.index);
        KindFilters.STREAM_CODEC.encode((RegistryFriendlyByteBuf)buffer, this.filters);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        super.read(buffer);
        this.index = buffer.readVarInt();
        int start = buffer.readerIndex();
        this.filters = KindFilters.STREAM_CODEC.decode((RegistryFriendlyByteBuf)buffer);
        this.filtersSize = buffer.readerIndex() - start;
    }

    @Override
    public boolean verify(PacketContext context){
        return this.index >= 0 && this.filtersSize <= MAX_FILTERS_SIZE && this.filters.canBeSaved(context.getWorld().registryAccess());
    }

    @Override
    protected void handle(LaunchPadBlockEntity pad, PacketContext context){
        if(pad.isViewer(context.getPlayer()))
            pad.setFilters(this.index, this.filters);
    }
}
