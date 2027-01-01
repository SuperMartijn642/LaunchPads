package com.supermartijn642.launchpads.pad;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.List;
import java.util.UUID;

/**
 * Players are matched by UUID, their name is the one they had when they were added.
 */
public record PlayerFilter(boolean deny, List<Entry> players) implements ListFilter<UUID,PlayerFilter.Entry,PlayerFilter> {

    public static final int MAX_PLAYERS = 64;
    public static final PlayerFilter EMPTY = new PlayerFilter(false, List.of());

    public record Entry(UUID uuid, String name) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("uuid").forGetter(Entry::uuid),
            Codec.string(0, KnownPlayers.MAX_NAME_LENGTH).optionalFieldOf("name", "").forGetter(Entry::name)
        ).apply(instance, Entry::new));
        public static final StreamCodec<ByteBuf,Entry> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, Entry::uuid,
            ByteBufCodecs.stringUtf8(KnownPlayers.MAX_NAME_LENGTH), Entry::name,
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
        players = ListFilter.limit(players, MAX_PLAYERS);
    }

    @Override
    public List<Entry> entries(){
        return this.players;
    }

    @Override
    public int maxEntries(){
        return MAX_PLAYERS;
    }

    @Override
    public boolean contains(UUID uuid){
        for(Entry entry : this.players){
            if(entry.uuid().equals(uuid))
                return true;
        }
        return false;
    }

    @Override
    public PlayerFilter with(boolean deny, List<Entry> players){
        return new PlayerFilter(deny, players);
    }

    @Override
    public boolean isSameEntry(Entry first, Entry second){
        return first.uuid().equals(second.uuid());
    }

    public PlayerFilter toggled(UUID uuid, String name){
        return this.toggled(new Entry(uuid, name));
    }
}
