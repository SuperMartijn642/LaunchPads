package com.supermartijn642.launchpads.client.screen;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.launchpads.LaunchPadsSounds;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.client.screen.components.FilterTexts;
import com.supermartijn642.launchpads.client.screen.components.ScrollBar;
import com.supermartijn642.launchpads.client.screen.components.Tile;
import com.supermartijn642.launchpads.pad.EntityKind;
import com.supermartijn642.launchpads.pad.KindFilters;
import com.supermartijn642.launchpads.pad.PadData;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public abstract class TileFilterScreen<T extends Tile.Entry> extends FilterScreen {

    private static final int COLUMNS = 4, MAX_ROWS = 2;
    private static final int TILES_Y = 64, TILE_WIDTH_WITH_GAP = 68;
    /**
     * The models start turned a little, so they're seen from the front and a side when the page opens.
     */
    private static final float START_ANGLE = 25;
    private static final float SPIN = 1.5f, HOVER_SPIN = 4.5f;

    private final int rowHeight, maxSearchLength, emptyTextY;
    private final List<Tile<T>> tiles = new ArrayList<>();
    private int rows;
    private NeonTextField searchField;
    private ScrollBar scrollBar;
    private String search = "";
    private @Nullable List<T> entries;
    private @Nullable KindFilters entriesFilters;
    private float spin = START_ANGLE, previousSpin = START_ANGLE;
    private final Map<Object,Float> extraSpin = new HashMap<>(), previousExtraSpin = new HashMap<>();
    private @Nullable Object hoveredKey;

    public TileFilterScreen(LaunchPadBlockEntity pad, PadScreenState state, EntityKind kind, int rowHeight, int rows, int maxSearchLength, int emptyTextY){
        super(pad, state, kind, 294, 0, 24, 100, 0);
        this.rowHeight = rowHeight;
        this.rows = rows;
        this.maxSearchLength = maxSearchLength;
        this.emptyTextY = emptyTextY;
    }

    protected abstract Tile<T> createTile(int x, int y);

    protected abstract List<T> findEntries(KindFilters filters, String search);

    protected abstract boolean isSelected(KindFilters filters, T entry);

    protected abstract boolean isAllowed(KindFilters filters, T entry);

    protected abstract KindFilters toggled(KindFilters filters, T entry);

    @Override
    protected int height(LaunchPadBlockEntity pad){
        return TILES_Y + this.rows * this.rowHeight + 17;
    }

    @Override
    protected void addWidgets(LaunchPadBlockEntity pad){
        super.addWidgets(pad);
        this.searchField = this.addWidget(new NeonTextField(7, 44, 280, 16, this.maxSearchLength, this::onSearchChanged, this.color()));
        this.searchField.setHint(TextComponents.translation("launchpads.screen.search." + this.kind.getSerializedName()).format());
        this.scrollBar = this.addWidget(new ScrollBar(this, 281, TILES_Y));
        for(int i = 0; i < COLUMNS * MAX_ROWS; i++)
            this.tiles.add(this.addWidget(this.createTile(7 + TILE_WIDTH_WITH_GAP * (i % COLUMNS), TILES_Y + this.rowHeight * (i / COLUMNS))));
    }

    protected void onSearchChanged(String text){
        this.search = text.trim().toLowerCase(Locale.ROOT);
        this.scrollBar.reset();
        this.refresh();
    }

    protected void refresh(){
        this.entries = null;
    }

    @Override
    protected void update(LaunchPadBlockEntity pad){
        this.previousSpin = this.spin;
        this.spin += SPIN;
        this.previousExtraSpin.clear();
        this.previousExtraSpin.putAll(this.extraSpin);
        if(this.hoveredKey != null)
            this.extraSpin.merge(this.hoveredKey, HOVER_SPIN - SPIN, Float::sum);
        super.update(pad);
    }

    private float angle(Object key, float partialTicks){
        float spin = this.previousSpin + (this.spin - this.previousSpin) * partialTicks;
        float extra = this.extraSpin.getOrDefault(key, 0f);
        float previousExtra = this.previousExtraSpin.getOrDefault(key, extra);
        return spin + previousExtra + (extra - previousExtra) * partialTicks;
    }

    @Override
    protected void renderPage(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY, LaunchPadBlockEntity pad, PadData data){
        super.renderPage(context, helper, mouseX, mouseY, pad, data);
        KindFilters filters = this.target(data).filters();
        if(this.entries == null || filters != this.entriesFilters){
            this.entries = this.findEntries(filters, this.search);
            this.entriesFilters = filters;
        }
        int neededRows = (this.entries.size() + COLUMNS - 1) / COLUMNS;
        this.scrollBar.update(neededRows, this.rows, this.rows * this.rowHeight - 2);
        this.footer.setY(this.height(pad) - 15);
        if(this.entries.isEmpty())
            NeonGui.centered(context.guiGraphics(), context.font(), TextComponents.translation("launchpads.screen.nothing_found").get(), 7, 280, this.emptyTextY, NeonGui.MUTED);

        this.hoveredKey = null;
        boolean deny = FilterTexts.isDeny(filters, this.kind), kindOn = filters.has(this.kind);
        for(int i = 0; i < this.tiles.size(); i++){
            Tile<T> tile = this.tiles.get(i);
            int index = this.scrollBar.row() * COLUMNS + i;
            if(i >= COLUMNS * this.rows || index >= this.entries.size()){
                tile.setVisible(false);
                continue;
            }
            T entry = this.entries.get(index);
            tile.update(entry, new Tile.State(this.isSelected(filters, entry), deny, this.isAllowed(filters, entry), kindOn), this.angle(entry.key(), context.partialTicks()));
            if(tile.contains(mouseX, mouseY))
                this.hoveredKey = entry.key();
        }

        // Room for a second row from the next frame on. It never shrinks while the page is open, so nothing jumps while typing
        if(neededRows > this.rows)
            this.rows = Math.min(neededRows, MAX_ROWS);
    }

    @Override
    protected void renderForeground(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY, LaunchPadBlockEntity pad){
        // The dimming and the marks of the tiles go on top of the models
        helper.nextStratum();
        super.renderForeground(context, helper, mouseX, mouseY, pad);
    }

    protected void toggle(T entry){
        KindFilters filters = this.filters();
        boolean selected = this.isSelected(filters, entry);
        this.setFilters(this.toggled(filters, entry));
        this.play(selected ? LaunchPadsSounds.SCREEN_OFF : LaunchPadsSounds.SCREEN_ON);
    }

    @Override
    protected boolean isDraggingControl(){
        return this.scrollBar.isHeld();
    }

    @Override
    protected boolean isTyping(){
        return this.searchField.isSelected();
    }
}
