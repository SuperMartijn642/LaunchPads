package com.supermartijn642.launchpads;

import com.supermartijn642.core.registry.RegistrationHandler;
import com.supermartijn642.launchpads.pad.PadData;
import net.minecraft.core.component.DataComponentType;

public final class LaunchPadsComponents {

    /**
     * Everything a broken pad keeps. Only set when it differs from a new pad's data, so new pads stack.
     */
    public static final DataComponentType<PadData> PAD_DATA = DataComponentType.<PadData>builder().persistent(PadData.CODEC).networkSynchronized(PadData.STREAM_CODEC).build();

    static void register(RegistrationHandler handler){
        handler.registerDataComponentType("pad_data", PAD_DATA);
    }

    private LaunchPadsComponents(){
    }
}
