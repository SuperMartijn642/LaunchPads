package com.supermartijn642.launchpads.pad;

import com.supermartijn642.launchpads.LaunchPads;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

/**
 * The players a players filter can pick from: online players first, then players who have been on the server before.
 */
public final class KnownPlayers {

    public static final int MAX_RESULTS = 100;
    public static final int MAX_NAME_LENGTH = 16;
    private static final long SCAN_INTERVAL = 30_000;

    private static MinecraftServer scannedServer;
    private static long lastScan;
    private static List<UUID> seenBefore = List.of();

    public record Entry(UUID uuid, String name, boolean online) {
    }

    public static List<Entry> search(MinecraftServer server, String search){
        String query = search.toLowerCase(Locale.ROOT);
        List<Entry> online = new ArrayList<>();
        Set<UUID> found = new HashSet<>();
        for(ServerPlayer player : server.getPlayerList().getPlayers()){
            String name = player.getName().getString();
            found.add(player.getUUID());
            if(name.toLowerCase(Locale.ROOT).contains(query))
                online.add(new Entry(player.getUUID(), name, true));
        }
        online.sort(Comparator.comparing(entry -> entry.name().toLowerCase(Locale.ROOT)));
        List<Entry> offline = new ArrayList<>();
        for(UUID uuid : seenBefore(server)){
            if(found.contains(uuid))
                continue;
            Optional<NameAndId> profile = server.services().nameToIdCache().get(uuid);
            if(profile.isPresent() && profile.get().name().toLowerCase(Locale.ROOT).contains(query))
                offline.add(new Entry(uuid, profile.get().name(), false));
        }
        offline.sort(Comparator.comparing(entry -> entry.name().toLowerCase(Locale.ROOT)));
        List<Entry> result = new ArrayList<>(online);
        result.addAll(offline);
        return result.size() > MAX_RESULTS ? List.copyOf(result.subList(0, MAX_RESULTS)) : result;
    }

    public static void clear(){
        scannedServer = null;
        seenBefore = List.of();
    }

    private static List<UUID> seenBefore(MinecraftServer server){
        long now = System.currentTimeMillis();
        if(server == scannedServer && now - lastScan < SCAN_INTERVAL)
            return seenBefore;
        List<UUID> players = new ArrayList<>();
        Path folder = server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
        if(Files.isDirectory(folder)){
            try(Stream<Path> files = Files.list(folder)){
                files.forEach(file -> {
                    String name = file.getFileName().toString();
                    if(!name.endsWith(".dat"))
                        return;
                    try{
                        players.add(UUID.fromString(name.substring(0, name.length() - 4)));
                    }catch(IllegalArgumentException ignored){
                    }
                });
            }catch(IOException e){
                LaunchPads.LOGGER.warn("Could not list the player data folder", e);
            }
        }
        scannedServer = server;
        lastScan = now;
        seenBefore = players;
        return players;
    }
}
