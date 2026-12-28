package com.supermartijn642.launchpads.flight;

import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.LaunchPadsConfig;
import com.supermartijn642.launchpads.LaunchPadsTriggers;
import com.supermartijn642.launchpads.block.LaunchPadBlock;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.packets.PacketFlightEnd;
import com.supermartijn642.launchpads.packets.PacketLaunch;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Starts, moves and ends flights. The server decides when a flight starts and, for entities it moves itself, when it ends.
 * Entities moved by a client (players and the vehicles they control) get the launch velocity on that client only; the server
 * follows their position packets and ends the flight when the client reports a landing.
 */
public final class Flights {

    /**
     * Extra ticks after the arc's duration before the server gives up on a flight.
     */
    private static final int TIMEOUT_MARGIN = 200;
    /**
     * Highest horizontal speed a player keeps after landing, in blocks per tick.
     */
    private static final double MAX_LANDING_SPEED = 1;
    /**
     * Horizontal movement of a player walking at a steady speed on normal ground, before drag, relative to their speed attribute.
     */
    private static final double WALKING_SPEED = 1.295;
    /**
     * How far above the ground a player who reached the target point counts as standing on it.
     */
    private static final double GROUND_DISTANCE = 1e-3;
    /**
     * A pad that launches to within this distance of where a player came from only takes them back.
     */
    private static final double RETURN_DISTANCE = 2;

    private static int nextId = 1;

    public enum EndReason {
        LANDED, LIQUID, TELEPORT, MOUNT, ELYTRA, TIMEOUT, SERVER, FLYING
    }

    public static @Nullable LaunchFlight get(Entity entity){
        return FlightEntity.of(entity).launchpads$getFlight();
    }

    public static boolean isFlying(Entity entity){
        return get(entity) != null;
    }

    public static boolean hasSafeFlight(Entity entity){
        return FlightEntity.of(entity).launchpads$hasSafeFlight();
    }

    /**
     * Whether the server leaves an entity's movement to a client.
     */
    public static boolean isClientMovedOnServer(Entity entity){
        return !entity.level().isClientSide() && isClientControlled(entity);
    }

    /**
     * Whether this side moves an entity itself: a client its player and what they control, the server the rest.
     */
    public static boolean isMovedHere(Entity entity){
        // Not isControlledByLocalInstance on the server, which counts players as its own in this version
        return entity.level().isClientSide() ? entity.isControlledByLocalInstance() : !isClientControlled(entity);
    }

    /**
     * Whether an entity is a player or is ridden by one.
     */
    private static boolean isClientControlled(Entity entity){
        return entity instanceof Player || entity.getControllingPassenger() instanceof Player;
    }

    /**
     * Launches an entity towards a target. Server only.
     * @return whether the entity was launched
     */
    public static boolean launch(Entity entity, @Nullable BlockPos pad, DyeColor color, Vec3 target, double apexY){
        if(entity.level().isClientSide() || isFlying(entity))
            return false;
        // Projectiles that rest on the ground without being arrows only exist in other mods: they get a push and fly on their own
        if(entity instanceof Projectile && !(entity instanceof AbstractArrow)){
            Trajectory trajectory = Trajectory.create(entity.position(), target, apexY, Trajectory.gravityOf(entity));
            entity.setDeltaMovement(trajectory.launchVelocity());
            entity.hasImpulse = true;
            return true;
        }

        Trajectory trajectory = Trajectory.create(entity.position(), target, apexY, Trajectory.gravityOf(entity));
        LaunchFlight flight = new LaunchFlight(nextId++, trajectory, pad, color, entity.tickCount);
        flight.confirmed = !isClientMovedOnServer(entity);
        start(entity, flight);
        boolean safe = LaunchPadsConfig.safeFlight.get();
        setSafeFlight(entity, safe);
        for(Entity passenger : entity.getIndirectPassengers())
            setSafeFlight(passenger, safe);
        FlightEntity.of(entity).launchpads$setLanding(null);

        PacketLaunch packet = launchPacket(entity, flight);
        LaunchPads.CHANNEL.sendToAllTrackingEntity(entity, packet);
        if(entity instanceof ServerPlayer player)
            LaunchPads.CHANNEL.sendToPlayer(player, packet);
        for(Entity passenger : entity.getIndirectPassengers()){
            if(passenger instanceof ServerPlayer player)
                LaunchPads.CHANNEL.sendToPlayer(player, packet);
        }
        return true;
    }

    private static PacketLaunch launchPacket(Entity entity, LaunchFlight flight){
        Trajectory trajectory = flight.trajectory;
        return new PacketLaunch(entity.getId(), flight.id, trajectory.start(), trajectory.target(), trajectory.apexY(), trajectory.gravity(), flight.color, hasSafeFlight(entity), flight.moves());
    }

    /**
     * Called on the server when a player starts to see an entity, which may be in flight already.
     */
    public static void onStartTracking(Entity entity, ServerPlayer player){
        LaunchFlight flight = get(entity);
        if(flight != null)
            LaunchPads.CHANNEL.sendToPlayer(player, launchPacket(entity, flight));
    }

    /**
     * Called on the server when the client of a player knows about the launch of the player or the vehicle they control.
     */
    public static void confirm(Player player, int flightId){
        LaunchFlight flight = get(player.getRootVehicle());
        if(flight != null && flight.id == flightId)
            flight.confirmed = true;
    }

    /**
     * Puts an entity in flight, on either side.
     */
    public static void start(Entity entity, LaunchFlight flight){
        FlightEntity.of(entity).launchpads$setFlight(flight);
        entity.setDeltaMovement(Vec3.ZERO);
        entity.setOnGround(false);
        entity.resetFallDistance();
        if(entity instanceof AbstractArrow arrow){
            FlightArrow.of(arrow).launchpads$release();
            // It would take about ten ticks to turn around by itself
            Vec3 velocity = flight.velocity();
            arrow.setYRot((float)Math.toDegrees(Mth.atan2(velocity.x, velocity.z)));
            arrow.setXRot((float)Math.toDegrees(Mth.atan2(velocity.y, velocity.horizontalDistance())));
            arrow.yRotO = arrow.getYRot();
            arrow.xRotO = arrow.getXRot();
        }
    }

    /**
     * Whether an entity is an arrow or trident that sticks in a block.
     */
    public static boolean isStuckArrow(Entity entity){
        return entity instanceof AbstractArrow arrow && FlightArrow.of(arrow).launchpads$isStuck();
    }

    /**
     * Called before an arrow moves: it flies with the speed of the arc instead of its own, which air drag slows down.
     */
    public static void beforeArrowTick(AbstractArrow arrow){
        LaunchFlight flight = get(arrow);
        if(flight == null)
            return;
        // A trident with Loyalty flies back to its owner by itself
        if(arrow.isNoPhysics())
            end(arrow, EndReason.SERVER);
        else if(!isStuckArrow(arrow))
            arrow.setDeltaMovement(flight.velocity());
    }

    /**
     * Called after an arrow moved. An arrow lands where it gets stuck.
     */
    public static void afterArrowTick(AbstractArrow arrow){
        LaunchFlight flight = get(arrow);
        if(flight == null)
            return;
        if(!isStuckArrow(arrow))
            flight.advance(arrow.tickCount);
        else if(!arrow.level().isClientSide())
            end(arrow, EndReason.LANDED);
    }

    public static void setSafeFlight(Entity entity, boolean safe){
        FlightEntity.of(entity).launchpads$setSafeFlight(safe);
    }

    /**
     * Called at the start of {@link Entity#move} for the entity's own movement.
     * @return the movement to make
     */
    public static Vec3 beforeMove(Entity entity, Vec3 delta){
        LaunchFlight flight = get(entity);
        if(flight == null || isClientMovedOnServer(entity))
            return delta;
        return flight.startMove(entity.tickCount, entity.position(), delta);
    }

    /**
     * Called at the end of {@link Entity#move} for the entity's own movement.
     */
    public static void afterMove(Entity entity){
        LaunchFlight flight = get(entity);
        if(flight == null){
            if(hasSafeFlight(entity) && entity.verticalCollisionBelow && isMovedHere(entity))
                landSafely(entity);
            return;
        }
        if(isClientMovedOnServer(entity))
            return;
        flight.finishMove(entity.position());
        if(flight.age(entity) <= 0 || !isMovedHere(entity))
            return;
        // The arc ends right on top of the target, without touching it: the player would hang still for a tick before landing
        if(!entity.verticalCollisionBelow && entity instanceof Player && flight.hasJustArrived() && isTouchingGround(entity))
            entity.setOnGroundWithMovement(true, new Vec3(0, -GROUND_DISTANCE, 0));
        else if(!entity.verticalCollisionBelow)
            return;
        end(entity, EndReason.LANDED);
    }

    private static boolean isTouchingGround(Entity entity){
        return !entity.level().noCollision(entity, entity.getBoundingBox().move(0, -GROUND_DISTANCE, 0));
    }

    /**
     * Called on the server after it checked fall damage for a position sent by a client.
     */
    public static void afterClientMove(Entity entity, boolean onGround){
        if(!isClientMovedOnServer(entity))
            return;
        LaunchFlight flight = get(entity);
        if(flight == null){
            if(onGround && hasSafeFlight(entity))
                landSafely(entity);
            return;
        }
        if(!flight.confirmed)
            return;
        if(!onGround)
            flight.leftGround = true;
        else if(flight.leftGround)
            end(entity, EndReason.LANDED);
    }

    /**
     * Called at the end of every entity's base tick.
     */
    public static void tick(Entity entity){
        LaunchFlight flight = get(entity);
        if(flight == null){
            if(hasSafeFlight(entity) && entity.isInLiquid())
                setSafeFlight(entity, false);
            return;
        }
        if(entity.isPassenger())
            end(entity, EndReason.MOUNT);
        else if(entity.isInLiquid())
            end(entity, EndReason.LIQUID);
        else if(entity instanceof LivingEntity living && living.isFallFlying())
            end(entity, EndReason.ELYTRA);
        else if(entity instanceof Player player && (player.isSpectator() || player.getAbilities().flying))
            end(entity, EndReason.FLYING);
        else if(!entity.level().isClientSide()){
            if(flight.age(entity) > flight.trajectory.duration() + TIMEOUT_MARGIN)
                end(entity, EndReason.TIMEOUT);
            else{
                if(isClientMovedOnServer(entity))
                    flight.advance(entity.tickCount);
                flight.updateDistance(entity.position());
                if(entity instanceof ServerPlayer player)
                    player.currentImpulseContextResetGraceTime = Math.max(player.currentImpulseContextResetGraceTime, 2);
            }
        }
    }

    /**
     * Ends an entity's flight. On the server, also tells the clients.
     */
    public static void end(Entity entity, EndReason reason){
        LaunchFlight flight = get(entity);
        if(flight == null)
            return;
        FlightEntity.of(entity).launchpads$setFlight(null);
        BlockPos landedOn = null;
        switch(reason){
            case LANDED -> {
                landedOn = findPad(entity);
                Vec3 delta = entity.getDeltaMovement();
                if(entity instanceof Player player && !launchesOn(entity, flight.trajectory.start())){
                    Vec3 horizontal = landingMovement(player, flight, landedOn != null);
                    entity.setDeltaMovement(horizontal.x, delta.y, horizontal.z);
                }else
                    entity.setDeltaMovement(0, delta.y, 0);
                landSafely(entity);
            }
            case ELYTRA -> entity.setDeltaMovement(entity.getDeltaMovement().add(flight.velocity()));
            case LIQUID, TELEPORT, MOUNT, FLYING -> {
                setSafeFlight(entity, false);
                for(Entity passenger : entity.getIndirectPassengers())
                    setSafeFlight(passenger, false);
            }
            case TIMEOUT -> {
            }
            case SERVER -> {
                if(!(entity instanceof Player) && !(entity instanceof AbstractArrow)){
                    Vec3 delta = entity.getDeltaMovement();
                    entity.setDeltaMovement(0, delta.y, 0);
                }
            }
        }

        if(entity.level() instanceof ServerLevel level){
            FlightEntity.of(entity).launchpads$setLanding(new FlightEntity.Landing(flight.pad, landedOn, flight.maxDistance(), level.getGameTime()));
            PacketFlightEnd packet = new PacketFlightEnd(entity.getId(), flight.id, reason);
            LaunchPads.CHANNEL.sendToAllTrackingEntity(entity, packet);
            if(entity instanceof ServerPlayer player)
                LaunchPads.CHANNEL.sendToPlayer(player, packet);
            for(Entity passenger : entity.getIndirectPassengers()){
                if(passenger instanceof ServerPlayer player)
                    LaunchPads.CHANNEL.sendToPlayer(player, packet);
            }
            if(reason == EndReason.LANDED){
                FlightEffects.landing(level, entity, flight.color);
                if(flight.trajectory.horizontalDistance() >= LaunchPadsTriggers.PINPOINT_DISTANCE && landedOnTarget(entity, flight)){
                    if(entity instanceof ServerPlayer player)
                        LaunchPadsTriggers.PINPOINT.trigger(player);
                    for(Entity passenger : entity.getIndirectPassengers()){
                        if(passenger instanceof ServerPlayer player)
                            LaunchPadsTriggers.PINPOINT.trigger(player);
                    }
                }
            }
        }
    }

    /**
     * The sideways movement a player lands with. Holding a movement key they walk on right away, without speeding up from a
     * standstill first; otherwise they stop on the target, or slide on when something else was in the way.
     */
    private static Vec3 landingMovement(Player player, LaunchFlight flight, boolean onPad){
        Vec3 delta = player.getDeltaMovement();
        Vec3 direction = flight.walkDirection == null ? Vec3.ZERO : flight.walkDirection.get();
        if(direction != Vec3.ZERO){
            double walking = player.getSpeed() * WALKING_SPEED * (player.isShiftKeyDown() ? player.getAttributeValue(Attributes.SNEAKING_SPEED) : 1);
            double speed = flight.landingVelocity().add(delta.x, 0, delta.z).dot(direction);
            return direction.scale(Math.clamp(speed, walking, Math.max(walking, MAX_LANDING_SPEED)));
        }
        if(onPad)
            return Vec3.ZERO;
        Vec3 velocity = flight.velocity();
        Vec3 horizontal = new Vec3(delta.x + velocity.x, 0, delta.z + velocity.z);
        return horizontal.lengthSqr() > MAX_LANDING_SPEED * MAX_LANDING_SPEED ? horizontal.normalize().scale(MAX_LANDING_SPEED) : horizontal;
    }

    /**
     * Whether an entity stands on a pad that is about to launch it on, and not just back to where it came from.
     */
    public static boolean launchesOn(Entity entity, Vec3 start){
        BlockPos pad = findPad(entity);
        if(pad == null || !(entity.level().getBlockEntity(pad) instanceof LaunchPadBlockEntity padEntity))
            return false;
        BlockPos target = padEntity.nextTarget(entity);
        return target != null && Vec3.atBottomCenterOf(target.above()).distanceToSqr(start) > RETURN_DISTANCE * RETURN_DISTANCE;
    }

    private static boolean landedOnTarget(Entity entity, LaunchFlight flight){
        Vec3 target = flight.trajectory.target();
        BlockPos targetBlock = BlockPos.containing(target.x, target.y - 0.01, target.z);
        return entity.mainSupportingBlockPos.map(targetBlock::equals).orElse(false);
    }

    /**
     * Ends the fall damage protection of an entity and its passengers.
     */
    public static void landSafely(Entity entity){
        entity.resetFallDistance();
        setSafeFlight(entity, false);
        for(Entity passenger : entity.getIndirectPassengers()){
            passenger.resetFallDistance();
            setSafeFlight(passenger, false);
        }
    }

    /**
     * The pad an entity stands on, if any.
     */
    public static @Nullable BlockPos findPad(Entity entity){
        Optional<BlockPos> supporting = entity.mainSupportingBlockPos;
        if(supporting.isPresent() && entity.level().getBlockState(supporting.get()).getBlock() instanceof LaunchPadBlock)
            return supporting.get();
        BlockPos feet = entity.blockPosition();
        if(entity.level().getBlockState(feet).getBlock() instanceof LaunchPadBlock)
            return feet;
        return null;
    }
}
