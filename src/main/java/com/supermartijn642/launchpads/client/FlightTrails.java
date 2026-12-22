package com.supermartijn642.launchpads.client;

import com.supermartijn642.launchpads.LaunchPadsConfig;
import com.supermartijn642.launchpads.flight.Flights;
import com.supermartijn642.launchpads.flight.LaunchFlight;
import com.supermartijn642.launchpads.pad.NeonColor;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The trail of dust in the pad's colour behind flying entities, see {@link LaunchPadsConfig#flightTrails}.
 */
public final class FlightTrails {

    /**
     * Distance between two trail particles, in blocks.
     */
    private static final double SPACING = 0.4;
    private static final int MAX_PER_TICK = 12;
    /**
     * Particles closer than this to the camera of a player watching their own flight are left out, so they don't block the view.
     */
    private static final double CAMERA_CLEARANCE = 2;

    private static final Map<Entity,LaunchFlight> FLYING = Collections.synchronizedMap(new WeakHashMap<>());

    public static void track(Entity entity, LaunchFlight flight){
        FLYING.put(entity, flight);
    }

    public static void tick(){
        Minecraft minecraft = Minecraft.getInstance();
        if(minecraft.level == null || minecraft.isPaused()){
            if(minecraft.level == null)
                FLYING.clear();
            return;
        }
        boolean enabled = LaunchPadsConfig.flightTrails.get();
        synchronized(FLYING){
            Iterator<Map.Entry<Entity,LaunchFlight>> iterator = FLYING.entrySet().iterator();
            while(iterator.hasNext()){
                Map.Entry<Entity,LaunchFlight> entry = iterator.next();
                Entity entity = entry.getKey();
                if(entity.isRemoved() || entity.level() != minecraft.level || Flights.get(entity) != entry.getValue()){
                    iterator.remove();
                    continue;
                }
                if(enabled)
                    trail(minecraft, entity, entry.getValue());
            }
        }
    }

    private static void trail(Minecraft minecraft, Entity entity, LaunchFlight flight){
        Vec3 offset = new Vec3(0, entity.getBbHeight() / 2, 0);
        Vec3 from = new Vec3(entity.xo, entity.yo, entity.zo).add(offset), to = entity.position().add(offset);
        double distance = from.distanceTo(to);
        if(distance < 1e-3)
            return;
        Camera camera = minecraft.gameRenderer.getMainCamera();
        boolean ownView = camera.getEntity() == entity && !camera.isDetached();
        Vec3 cameraPos = camera.getPosition();

        DustParticleOptions dust = new DustParticleOptions(Vec3.fromRGB24(NeonColor.of(flight.color).core()).toVector3f(), 1);
        int count = Math.min(MAX_PER_TICK, Math.max(1, (int)(distance / SPACING)));
        for(int i = 0; i < count; i++){
            Vec3 point = from.lerp(to, (i + entity.getRandom().nextDouble()) / count);
            if(ownView && point.distanceToSqr(cameraPos) < CAMERA_CLEARANCE * CAMERA_CLEARANCE)
                continue;
            double spread = entity.getBbWidth() / 4;
            minecraft.level.addParticle(dust,
                point.x + (entity.getRandom().nextDouble() - 0.5) * spread,
                point.y + (entity.getRandom().nextDouble() - 0.5) * spread,
                point.z + (entity.getRandom().nextDouble() - 0.5) * spread,
                0, 0, 0);
        }
    }
}
