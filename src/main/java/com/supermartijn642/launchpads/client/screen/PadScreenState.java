package com.supermartijn642.launchpads.client.screen;

import com.supermartijn642.core.util.playerprofile.PlayerProfileCache;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.pad.*;
import net.minecraft.Util;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * What stays the same when another page of a pad's screen opens.
 */
public final class PadScreenState {

    private static final long PENDING_TIME = 1000;

    final Pending<PowerMode> power = new Pending<>();
    final Pending<TrajectoryMode> trajectory = new Pending<>();
    final Pending<TargetMode> targetMode = new Pending<>();
    final Pending<Boolean> groupLaunch = new Pending<>();
    final Pending<Integer> launchDelay = new Pending<>();
    final Pending<Integer> activeTarget = new Pending<>();
    final List<Pending<Integer>> arcHeights = new ArrayList<>();
    final List<Pending<KindFilters>> filters = new ArrayList<>();
    final List<Pending<String>> names = new ArrayList<>();

    final PadPreview preview = new PadPreview();
    final Map<EntityKind,List<MobFilterScreen.MobEntry>> catalogs = new EnumMap<>(EntityKind.class);
    final Map<EntityType<?>,ModelBounds> mobBounds = new HashMap<>();
    final Map<PlayerProfileCache.Skin.ModelType,PlayerModel<LivingEntity>> playerModels = new EnumMap<>(PlayerProfileCache.Skin.ModelType.class);
    int shownTarget;

    public PadScreenState(LaunchPadBlockEntity pad){
        this.shownTarget = Math.clamp(pad.getData().activeTarget(), 0, pad.getPadType().targets() - 1);
        for(int i = 0; i < PadType.ADVANCED_LAUNCH_PAD.targets(); i++){
            this.arcHeights.add(new Pending<>());
            this.filters.add(new Pending<>());
            this.names.add(new Pending<>());
        }
    }

    PadData apply(PadData actual){
        List<TargetSlot> targets = new ArrayList<>(actual.targets());
        for(int i = 0; i < targets.size(); i++){
            TargetSlot slot = targets.get(i);
            targets.set(i, slot.withArcHeight(this.arcHeights.get(i).get(slot.arcHeight()))
                .withFilters(this.filters.get(i).get(slot.filters()))
                .withName(this.names.get(i).get(slot.name())));
        }
        return new PadData(actual.color(), this.power.get(actual.power()), this.trajectory.get(actual.trajectory()), targets,
            this.activeTarget.get(actual.activeTarget()), this.targetMode.get(actual.targetMode()), this.groupLaunch.get(actual.groupLaunch()),
            this.launchDelay.get(actual.launchDelay()), actual.roundTrip());
    }

    static final class Pending<V> {

        private @Nullable V value;
        private long time;

        void set(V value){
            this.value = value;
            this.time = Util.getMillis();
        }

        V get(V actual){
            if(this.value != null && (this.value.equals(actual) || Util.getMillis() - this.time > PENDING_TIME))
                this.value = null;
            return this.value == null ? actual : this.value;
        }
    }
}
