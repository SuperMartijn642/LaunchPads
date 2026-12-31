package com.supermartijn642.launchpads.client.screen;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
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
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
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

    private void submitPlayer(GuiGraphicsHelper helper, UUID uuid, int x, int y, int width, int height, float angle){
        PlayerSkin skin = PlayerProfileCache.get(true).getSkinOrDefault(uuid);
        Model.Simple model = this.state.playerModels.computeIfAbsent(skin.model(),
            type -> new Model.Simple(ClientUtils.getMinecraft().getEntityModels().bakeLayer(type == PlayerModelType.SLIM ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), RenderTypes::entityTranslucent));
        float scale = (height - 4) / 2f;
        GuiFeatures.submit(helper, x, y, width, height, (pose, collector) -> {
            ClientUtils.getMinecraft().gameRenderer.getLighting().setupFor(Lighting.Entry.PLAYER_SKIN);
            pose.translate(width / 2f, height / 2f, 0);
            pose.scale(scale, scale, scale);
            pose.mulPose(Axis.XP.rotation(0.25f));
            pose.mulPose(Axis.YP.rotationDegrees(angle));
            pose.translate(0, -0.5f, 0);
            collector.submitModel(model, Unit.INSTANCE, pose, model.renderType(skin.body().texturePath()), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0, null);
        });
    }

    /**
     * Without a result from the server, the player list knows whether the player is online.
     */
    record PlayerEntry(UUID key, Component name, KnownPlayers.@Nullable Entry result) implements Tile.Entry {

        boolean isOnline(){
            return this.result == null ? ClientUtils.getMinecraft().getConnection().getPlayerInfo(this.key) != null : this.result.online();
        }
    }

    private class PlayerTile extends Tile<PlayerEntry> {

        PlayerTile(int x, int y){
            super(PlayerFilterScreen.this, x, y, 72, 46, PlayerFilterScreen.this::toggle);
        }

        @Override
        protected void drawModel(GuiGraphicsHelper helper, PlayerEntry entry, int x, int y, int width, int height, float angle){
            PlayerFilterScreen.this.submitPlayer(helper, entry.key(), x, y, width, height, angle);
        }

        @Override
        protected void drawText(WidgetRenderContext context, PlayerEntry entry, int color){
            GuiGraphics graphics = context.guiGraphics();
            Font font = context.font();
            boolean online = entry.isOnline();
            NeonGui.centered(graphics, font, NeonGui.ellipsize(font, entry.name(), this.width - 4), this.x, this.width, this.y + 51, color);
            NeonGui.centered(graphics, font, TextComponents.translation(online ? "launchpads.screen.online" : "launchpads.screen.offline").get(), this.x, this.width, this.y + 61, online ? NeonGui.OK : NeonGui.MUTED);
        }
    }
}
