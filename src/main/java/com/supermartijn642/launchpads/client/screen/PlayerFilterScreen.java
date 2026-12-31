package com.supermartijn642.launchpads.client.screen;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.core.util.playerprofile.PlayerProfileCache;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.client.PlayerSearchResults;
import com.supermartijn642.launchpads.client.screen.components.Tile;
import com.supermartijn642.launchpads.pad.EntityKind;
import com.supermartijn642.launchpads.pad.KindFilters;
import com.supermartijn642.launchpads.pad.KnownPlayers;
import com.supermartijn642.launchpads.pad.PlayerFilter;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class PlayerFilterScreen extends TileFilterScreen<PlayerFilterScreen.PlayerEntry> {

    private final Map<UUID,KnownPlayers.Entry> results = new LinkedHashMap<>();

    public PlayerFilterScreen(LaunchPadBlockEntity pad, PadScreenState state){
        super(pad, state, EntityKind.PLAYERS, 74, 1, KnownPlayers.MAX_NAME_LENGTH, 96);
    }

    @Override
    protected void addWidgets(LaunchPadBlockEntity pad){
        super.addWidgets(pad);
        PlayerSearchResults.request(this.blockEntityPos, "", this::onResults);
    }

    @Override
    protected void onSearchChanged(String text){
        super.onSearchChanged(text);
        PlayerSearchResults.request(this.blockEntityPos, text.trim(), this::onResults);
    }

    private void onResults(List<KnownPlayers.Entry> players){
        this.results.clear();
        for(KnownPlayers.Entry player : players)
            this.results.put(player.uuid(), player);
        this.refresh();
    }

    @Override
    protected KindFilters cleared(KindFilters filters){
        return filters.withPlayers(filters.players().cleared());
    }

    @Override
    protected KindFilters withDeny(KindFilters filters, boolean deny){
        return filters.withPlayers(filters.players().withDeny(deny));
    }

    @Override
    protected Tile<PlayerEntry> createTile(int x, int y){
        return new PlayerTile(x, y);
    }

    @Override
    protected List<PlayerEntry> findEntries(KindFilters filters, String search){
        List<PlayerEntry> entries = new ArrayList<>();
        Map<UUID,KnownPlayers.Entry> others = new LinkedHashMap<>(this.results);
        for(PlayerFilter.Entry player : filters.players().players()){
            KnownPlayers.Entry result = others.remove(player.uuid());
            if(search.isEmpty() || player.name().toLowerCase(Locale.ROOT).contains(search))
                entries.add(new PlayerEntry(player.uuid(), TextComponents.string(player.name()).get(), result));
        }
        for(KnownPlayers.Entry result : others.values())
            entries.add(new PlayerEntry(result.uuid(), TextComponents.string(result.name()).get(), result));
        return entries;
    }

    @Override
    protected boolean isSelected(KindFilters filters, PlayerEntry entry){
        return filters.players().contains(entry.key());
    }

    @Override
    protected boolean isAllowed(KindFilters filters, PlayerEntry entry){
        return filters.players().allows(entry.key());
    }

    @Override
    protected KindFilters toggled(KindFilters filters, PlayerEntry entry){
        return filters.withPlayers(filters.players().toggled(entry.key(), entry.name().getString()));
    }

    private void submitPlayer(WidgetRenderContext context, UUID uuid, int x, int y, int width, int height, float angle){
        PlayerProfileCache.Skin skin = PlayerProfileCache.get(true).getSkinOrDefault(uuid);
        PlayerModel<LivingEntity> model = this.state.playerModels.computeIfAbsent(skin.modelType(), PlayerFilterScreen::bakePlayerModel);
        float scale = (height - 4) / 2f;
        GuiFeatures.submit(context, x, y, width, height, (pose, bufferSource) -> {
            Lighting.setupForEntityInInventory();
            pose.translate(width / 2f, height / 2f, 0);
            pose.scale(scale, scale, scale);
            pose.mulPose(Axis.XP.rotation(0.25f));
            pose.mulPose(Axis.YP.rotationDegrees(angle));
            pose.translate(0, -0.5f, 0);
            model.renderToBuffer(pose, bufferSource.getBuffer(model.renderType(skin.body())), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        });
    }

    /**
     * A grown up's model in its default pose. Drawn as a whole it leaves out the ears and the cape.
     */
    private static PlayerModel<LivingEntity> bakePlayerModel(PlayerProfileCache.Skin.ModelType type){
        boolean slim = type == PlayerProfileCache.Skin.ModelType.SLIM;
        PlayerModel<LivingEntity> model = new PlayerModel<>(ClientUtils.getMinecraft().getEntityModels().bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim);
        model.young = false;
        return model;
    }

    /**
     * Without a result from the server, the player list knows whether the player is online.
     */
    record PlayerEntry(UUID key, Component name, KnownPlayers.@Nullable Entry result) implements Tile.Entry {

        boolean isOnline(){
            if(this.result != null)
                return this.result.online();
            return ClientUtils.getMinecraft().getConnection() != null && ClientUtils.getMinecraft().getConnection().getPlayerInfo(this.key) != null;
        }
    }

    private class PlayerTile extends Tile<PlayerEntry> {

        PlayerTile(int x, int y){
            super(PlayerFilterScreen.this, x, y, 72, 46, PlayerFilterScreen.this::toggle);
        }

        @Override
        protected void drawModel(WidgetRenderContext context, PlayerEntry entry, int x, int y, int width, int height, float angle){
            PlayerFilterScreen.this.submitPlayer(context, entry.key(), x, y, width, height, angle);
        }

        @Override
        protected void drawText(GuiGraphics graphics, PlayerEntry entry, int color){
            Font font = ClientUtils.getFontRenderer();
            boolean online = entry.isOnline();
            NeonGui.centered(graphics, font, NeonGui.ellipsize(font, entry.name(), this.width - 4), this.x, this.width, this.y + 51, color);
            NeonGui.centered(graphics, font, TextComponents.translation(online ? "launchpads.screen.online" : "launchpads.screen.offline").get(), this.x, this.width, this.y + 61, online ? NeonGui.OK : NeonGui.MUTED);
        }
    }
}
