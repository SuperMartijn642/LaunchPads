package com.supermartijn642.launchpads.pad;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.supermartijn642.launchpads.LaunchPadsConfig;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * The five kind toggles of a target and the filters of four of them.
 */
public record KindFilters(Set<EntityKind> kinds, PlayerFilter players, MobFilter animals, MobFilter monsters, ItemFilter items) {

    public static final KindFilters DEFAULT = new KindFilters(EnumSet.of(EntityKind.PLAYERS), PlayerFilter.EMPTY, MobFilter.EMPTY, MobFilter.EMPTY, ItemFilter.EMPTY);
    private static final Codec<Set<EntityKind>> KINDS_CODEC = EntityKind.CODEC.listOf().xmap(KindFilters::toSet, List::copyOf);
    public static final Codec<KindFilters> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        KINDS_CODEC.optionalFieldOf("kinds", DEFAULT.kinds).forGetter(KindFilters::kinds),
        PlayerFilter.CODEC.optionalFieldOf("players", PlayerFilter.EMPTY).forGetter(KindFilters::players),
        MobFilter.CODEC.optionalFieldOf("animals", MobFilter.EMPTY).forGetter(KindFilters::animals),
        MobFilter.CODEC.optionalFieldOf("monsters", MobFilter.EMPTY).forGetter(KindFilters::monsters),
        ItemFilter.CODEC.optionalFieldOf("items", ItemFilter.EMPTY).forGetter(KindFilters::items)
    ).apply(instance, KindFilters::new));
    public static final StreamCodec<RegistryFriendlyByteBuf,KindFilters> STREAM_CODEC = StreamCodec.composite(
        EntityKind.STREAM_CODEC.apply(ByteBufCodecs.list(EntityKind.values().length)).map(KindFilters::toSet, List::copyOf), KindFilters::kinds,
        PlayerFilter.STREAM_CODEC, KindFilters::players,
        MobFilter.STREAM_CODEC, KindFilters::animals,
        MobFilter.STREAM_CODEC, KindFilters::monsters,
        ItemFilter.STREAM_CODEC, KindFilters::items,
        KindFilters::new
    );

    public KindFilters {
        kinds = toSet(kinds);
    }

    private static Set<EntityKind> toSet(java.util.Collection<EntityKind> kinds){
        return kinds.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(kinds));
    }

    /**
     * Whether the filters can be saved. Items sent by a client may hold data that can't.
     */
    public boolean canBeSaved(HolderLookup.Provider registries){
        return CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), this).isSuccess();
    }

    public static boolean isKindAllowedByConfig(EntityKind kind){
        if(kind == EntityKind.MONSTERS)
            return LaunchPadsConfig.allowMonsters.get();
        if(kind == EntityKind.OTHER)
            return LaunchPadsConfig.allowOther.get();
        return true;
    }

    public boolean has(EntityKind kind){
        return this.kinds.contains(kind) && isKindAllowedByConfig(kind);
    }

    /**
     * Whether only items can pass, so a target needs just 1 block of room.
     */
    public boolean onlyItems(){
        return this.kinds.stream().filter(KindFilters::isKindAllowedByConfig).allMatch(kind -> kind == EntityKind.ITEMS)
            && this.has(EntityKind.ITEMS);
    }

    /**
     * Whether this single entity (not its passengers) may be launched.
     */
    public boolean allowsSingle(Entity entity){
        EntityKind kind = EntityKind.of(entity);
        if(!this.has(kind))
            return false;
        return switch(kind){
            case PLAYERS -> this.players.allows(entity.getUUID());
            case ANIMALS -> this.animals.allows(entity.getType());
            case MONSTERS -> this.monsters.allows(entity.getType());
            case ITEMS -> entity instanceof ItemEntity item ? this.items.allows(item.getItem()) : entity instanceof ExperienceOrb && this.items.allowsExperience();
            case OTHER -> true;
        };
    }

    /**
     * Whether the entity may be launched. A vehicle with passengers counts as its passengers' kinds, all must be allowed.
     */
    public boolean allows(Entity entity){
        if(entity.isVehicle()){
            for(Entity passenger : entity.getIndirectPassengers()){
                if(!this.allowsSingle(passenger))
                    return false;
            }
            return true;
        }
        return this.allowsSingle(entity);
    }

    public KindFilters withKind(EntityKind kind, boolean enabled){
        EnumSet<EntityKind> kinds = this.kinds.isEmpty() ? EnumSet.noneOf(EntityKind.class) : EnumSet.copyOf(this.kinds);
        if(enabled)
            kinds.add(kind);
        else
            kinds.remove(kind);
        return new KindFilters(kinds, this.players, this.animals, this.monsters, this.items);
    }

    public KindFilters withPlayers(PlayerFilter players){
        return new KindFilters(this.kinds, players, this.animals, this.monsters, this.items);
    }

    public KindFilters withAnimals(MobFilter animals){
        return new KindFilters(this.kinds, this.players, animals, this.monsters, this.items);
    }

    public KindFilters withMonsters(MobFilter monsters){
        return new KindFilters(this.kinds, this.players, this.animals, monsters, this.items);
    }

    public KindFilters withItems(ItemFilter items){
        return new KindFilters(this.kinds, this.players, this.animals, this.monsters, items);
    }

    public MobFilter mobFilter(EntityKind kind){
        return kind == EntityKind.MONSTERS ? this.monsters : this.animals;
    }

    public KindFilters withMobFilter(EntityKind kind, MobFilter filter){
        return kind == EntityKind.MONSTERS ? this.withMonsters(filter) : this.withAnimals(filter);
    }
}
