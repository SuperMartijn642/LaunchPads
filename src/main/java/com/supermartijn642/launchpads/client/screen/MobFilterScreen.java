package com.supermartijn642.launchpads.client.screen;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.LaunchPadsTags;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.client.screen.components.Tile;
import com.supermartijn642.launchpads.pad.EntityKind;
import com.supermartijn642.launchpads.pad.KindFilters;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class MobFilterScreen extends TileFilterScreen<MobFilterScreen.MobEntry> {

    /**
     * How far the view looks down, in radians.
     */
    private static final float TILT = 0.25f;

    public MobFilterScreen(LaunchPadBlockEntity pad, PadScreenState state, EntityKind kind){
        super(pad, state, kind, 66, 2, 64, 120);
    }

    @Override
    protected KindFilters cleared(KindFilters filters){
        return filters.withMobFilter(this.kind, filters.mobFilter(this.kind).cleared());
    }

    @Override
    protected KindFilters withDeny(KindFilters filters, boolean deny){
        return filters.withMobFilter(this.kind, filters.mobFilter(this.kind).withDeny(deny));
    }

    @Override
    protected Tile<MobEntry> createTile(int x, int y){
        return new MobTile(x, y);
    }

    @Override
    protected List<MobEntry> findEntries(KindFilters filters, String search){
        return this.state.catalogs.computeIfAbsent(this.kind, kind -> this.createCatalog()).stream()
            .filter(entry -> search.isEmpty() || entry.name().getString().toLowerCase(Locale.ROOT).contains(search) || entry.key().toString().contains(search))
            .toList();
    }

    @Override
    protected boolean isSelected(KindFilters filters, MobEntry entry){
        return filters.mobFilter(this.kind).types().contains(entry.key());
    }

    @Override
    protected boolean isAllowed(KindFilters filters, MobEntry entry){
        return filters.mobFilter(this.kind).allows(entry.mob().getType());
    }

    @Override
    protected KindFilters toggled(KindFilters filters, MobEntry entry){
        return filters.withMobFilter(this.kind, filters.mobFilter(this.kind).toggled(entry.key()));
    }

    private List<MobEntry> createCatalog(){
        List<MobEntry> catalog = new ArrayList<>();
        for(EntityType<?> type : BuiltInRegistries.ENTITY_TYPE){
            if(type.builtInRegistryHolder().is(LaunchPadsTags.NEVER_LAUNCHED) || type.builtInRegistryHolder().is(LaunchPadsTags.BOSSES))
                continue;
            ResourceLocation identifier = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            Entity entity;
            try{
                entity = type.create(this.blockEntityLevel);
            }catch(Exception e){
                LaunchPads.LOGGER.warn("Encountered an exception whilst creating entity '{}' for the filter screen!", identifier, e);
                continue;
            }
            if(entity == null)
                continue;
            if(entity instanceof Mob mob && EntityKind.of(mob) == this.kind)
                catalog.add(new MobEntry(identifier, type.getDescription(), mob));
        }
        catalog.sort(Comparator.comparing(entry -> entry.name().getString()));
        return catalog;
    }

    private void submitMob(WidgetRenderContext context, Mob mob, int x, int y, int width, int height, float angle){
        EntityRenderDispatcher dispatcher = ClientUtils.getMinecraft().getEntityRenderDispatcher();
        EntityRenderer<? super Mob> renderer;
        try{
            renderer = dispatcher.getRenderer(mob);
        }catch(Exception e){
            LaunchPads.LOGGER.debug("Encountered an exception whilst preparing '{}' for the filter screen!", mob.getType(), e);
            return;
        }
        // Turned to the angle with the head straight. The mob is only there to be drawn here
        float rotation = 180 + angle;
        mob.yBodyRot = mob.yBodyRotO = rotation;
        mob.yHeadRot = mob.yHeadRotO = rotation;
        mob.setYRot(rotation);
        mob.yRotO = rotation;
        mob.setXRot(0);
        mob.xRotO = 0;
        ModelBounds bounds = this.state.mobBounds.computeIfAbsent(mob.getType(), type -> measure(dispatcher, renderer, mob));
        float middle = bounds.isEmpty() ? mob.getBbHeight() / 2 : bounds.middle();
        float radius = Math.max(bounds.isEmpty() ? mob.getBbWidth() / 2 : bounds.radius(), 0.1f);
        // The view looks down a little, which adds some of the depth to the height
        float seenHeight = Math.max(bounds.isEmpty() ? mob.getBbHeight() : bounds.height(), 0.1f) + 2 * radius * (float)Math.sin(TILT);
        float scale = Math.min(Math.min((height - 4) / seenHeight, (width - 4) / (2 * radius)), 32);
        GuiFeatures.submit(context, x, y, width, height, (pose, bufferSource) -> {
            Lighting.setupForEntityInInventory();
            pose.translate(width / 2f, height / 2f, 0);
            pose.scale(scale, scale, scale);
            Quaternionf tilt = new Quaternionf().rotateX(-TILT);
            pose.mulPose(new Quaternionf().rotateZ((float)Math.PI).mul(tilt));
            pose.translate(0, -middle, 0);
            dispatcher.overrideCameraOrientation(tilt.conjugate(new Quaternionf()).rotateY((float)Math.PI));
            try{
                drawMob(renderer, mob, pose, bufferSource);
            }catch(Exception e){
                LaunchPads.LOGGER.debug("Encountered an exception whilst rendering '{}' in the filter screen!", mob.getType(), e);
            }
        });
    }

    private static ModelBounds measure(EntityRenderDispatcher dispatcher, EntityRenderer<? super Mob> renderer, Mob mob){
        ModelBounds bounds = new ModelBounds();
        dispatcher.overrideCameraOrientation(new Quaternionf());
        try{
            drawMob(renderer, mob, new PoseStack(), bounds);
        }catch(Exception e){
            LaunchPads.LOGGER.debug("Encountered an exception whilst measuring '{}' for the filter screen!", mob.getType(), e);
        }
        return bounds;
    }

    /**
     * The dispatcher would also draw a shadow and hitboxes, so the renderer gets the mob directly.
     */
    private static void drawMob(EntityRenderer<? super Mob> renderer, Mob mob, PoseStack pose, MultiBufferSource bufferSource){
        Vec3 offset = renderer.getRenderOffset(mob, 1);
        pose.pushPose();
        pose.translate(offset.x, offset.y, offset.z);
        renderer.render(mob, mob.getYRot(), 1, pose, bufferSource, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    record MobEntry(ResourceLocation key, Component name, Mob mob) implements Tile.Entry {
    }

    private class MobTile extends Tile<MobEntry> {

        private @Nullable MobEntry linesEntry;
        private List<FormattedCharSequence> lines;

        MobTile(int x, int y){
            super(MobFilterScreen.this, x, y, 64, 40, MobFilterScreen.this::toggle);
        }

        @Override
        protected void drawModel(WidgetRenderContext context, MobEntry entry, int x, int y, int width, int height, float angle){
            MobFilterScreen.this.submitMob(context, entry.mob(), x, y, width, height, angle);
        }

        @Override
        protected void drawText(GuiGraphics graphics, MobEntry entry, int color){
            int width = this.width - 4;
            if(entry != this.linesEntry){
                this.linesEntry = entry;
                this.lines = ClientUtils.getFontRenderer().split(entry.name(), width);
            }
            for(int i = 0; i < Math.min(this.lines.size(), 2); i++)
                NeonGui.centered(graphics, ClientUtils.getFontRenderer(), this.lines.get(i), this.x + 2, width, this.y + (this.lines.size() == 1 ? 49 : 45 + 9 * i), color);
        }
    }
}
