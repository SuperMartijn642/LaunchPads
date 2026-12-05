package com.supermartijn642.launchpads.pad;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A list of players by UUID, with the name they had when they were added. An empty list launches every player.
 */
public record PlayerFilter(boolean deny, List<Entry> players) {

    public static final int MAX_PLAYERS = 64;
    public static final PlayerFilter EMPTY = new PlayerFilter(false, List.of());

    public record Entry(UUID uuid, String name) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("uuid").forGetter(Entry::uuid),
            Codec.string(0, 16).optionalFieldOf("name", "").forGetter(Entry::name)
        ).apply(instance, Entry::new));
        public static final StreamCodec<ByteBuf,Entry> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, Entry::uuid,
            ByteBufCodecs.stringUtf8(16), Entry::name,
            Entry::new
        );
    }

    public static final Codec<PlayerFilter> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.BOOL.optionalFieldOf("deny", false).forGetter(PlayerFilter::deny),
        Entry.CODEC.listOf().optionalFieldOf("players", List.of()).forGetter(PlayerFilter::players)
    ).apply(instance, PlayerFilter::new));
    public static final StreamCodec<ByteBuf,PlayerFilter> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, PlayerFilter::deny,
        Entry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_PLAYERS)), PlayerFilter::players,
        PlayerFilter::new
    );

    public PlayerFilter {
        players = List.copyOf(players.size() > MAX_PLAYERS ? players.subList(0, MAX_PLAYERS) : players);
    }

    public boolean contains(UUID uuid){
        return this.players.stream().anyMatch(entry -> entry.uuid().equals(uuid));
    }

    public boolean allows(UUID uuid){
        if(this.players.isEmpty())
            return true;
        return this.contains(uuid) != this.deny;
    }

    public PlayerFilter toggled(UUID uuid, String name){
        List<Entry> players = new ArrayList<>(this.players);
        if(!players.removeIf(entry -> entry.uuid().equals(uuid))){
            if(players.size() >= MAX_PLAYERS)
                return this;
            players.add(new Entry(uuid, name));
        }
        return new PlayerFilter(this.deny, players);
    }

    public PlayerFilter withDeny(boolean deny){
        return new PlayerFilter(deny, this.players);
    }

    public PlayerFilter cleared(){
        return new PlayerFilter(this.deny, List.of());
    }
}
