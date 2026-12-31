package com.supermartijn642.launchpads.client.screen.components;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.launchpads.client.screen.NeonGui;
import com.supermartijn642.launchpads.pad.EntityKind;
import com.supermartijn642.launchpads.pad.KindFilters;
import net.minecraft.network.chat.Component;

import java.util.Optional;

public final class FilterTexts {

    private FilterTexts(){
    }

    public static int size(KindFilters filters, EntityKind kind){
        return switch(kind){
            case PLAYERS -> filters.players().players().size();
            case ANIMALS, MONSTERS -> filters.mobFilter(kind).types().size();
            case ITEMS -> (int)filters.items().slots().stream().filter(Optional::isPresent).count();
            case OTHER -> 0;
        };
    }

    public static boolean isDeny(KindFilters filters, EntityKind kind){
        return switch(kind){
            case PLAYERS -> filters.players().deny();
            case ANIMALS, MONSTERS -> filters.mobFilter(kind).deny();
            case ITEMS -> filters.items().deny();
            case OTHER -> false;
        };
    }

    public static Component description(KindFilters filters, EntityKind kind){
        int size = size(filters, kind);
        if(size == 0)
            return TextComponents.translation("launchpads.screen.launches_all." + kind.getSerializedName()).get();
        return TextComponents.translation(isDeny(filters, kind) ? "launchpads.screen.launches_but" : "launchpads.screen.launches_only", size).get();
    }

    public static Component launched(boolean launched){
        return TextComponents.translation(launched ? "launchpads.screen.launched" : "launchpads.screen.not_launched").get().withColor(launched ? NeonGui.OK : NeonGui.BAD);
    }
}
