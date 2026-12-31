package com.supermartijn642.launchpads.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.launchpads.LaunchPadsSounds;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.client.screen.components.FilterTexts;
import com.supermartijn642.launchpads.client.screen.components.Footer;
import com.supermartijn642.launchpads.client.screen.components.IconButton;
import com.supermartijn642.launchpads.client.screen.components.LabelButton;
import com.supermartijn642.launchpads.pad.EntityKind;
import com.supermartijn642.launchpads.pad.KindFilters;
import com.supermartijn642.launchpads.pad.PadData;
import net.minecraft.network.chat.Component;

public abstract class FilterScreen extends PadScreen {

    protected final EntityKind kind;
    private final int listY, allWidth, footerY;
    /**
     * The pad stores no difference between an empty list and launching all, so the choice only lasts while this page is open.
     */
    private boolean listChosen;
    private LabelButton allButton, allowButton, denyButton;
    protected Footer footer;

    public FilterScreen(LaunchPadBlockEntity pad, PadScreenState state, EntityKind kind, int width, int height, int listY, int allWidth, int footerY){
        super(pad, state, width, height);
        this.kind = kind;
        this.listY = listY;
        this.allWidth = allWidth;
        this.footerY = footerY;
    }

    protected abstract KindFilters cleared(KindFilters filters);

    protected abstract KindFilters withDeny(KindFilters filters, boolean deny);

    @Override
    protected void addWidgets(LaunchPadBlockEntity pad){
        super.addWidgets(pad);
        this.addWidget(new IconButton(this, 6, 5, 13, NeonGui.Icon.BACK, "launchpads.screen.back", this::back));

        int right = this.width - 7, allowX = 7 + this.allWidth + 3;
        int allowWidth = (this.width - 14 - this.allWidth - 6) / 2, denyX = allowX + allowWidth + 3;
        this.allButton = this.addWidget(new LabelButton(this, 7, this.listY, this.allWidth, "launchpads.screen.all." + this.kind.getSerializedName(), "launchpads.screen.all.tooltip", this::chooseAll));
        this.allowButton = this.addWidget(new LabelButton(this, allowX, this.listY, allowWidth, "launchpads.screen.allow_list", "launchpads.screen.allow_list.tooltip", () -> this.chooseList(false)));
        this.denyButton = this.addWidget(new LabelButton(this, denyX, this.listY, right - denyX, "launchpads.screen.deny_list", "launchpads.screen.deny_list.tooltip", () -> this.chooseList(true)));
        this.footer = this.addWidget(new Footer(this, this.kind, 7, this.footerY, this.width - 14, this::switchKindOn));
    }

    @Override
    protected Component title(LaunchPadBlockEntity pad, PadData data){
        return TextComponents.translation("launchpads.screen.filter_title", TextComponents.translation(this.kind.translationKey()).get(), this.target(data).displayName()).get();
    }

    @Override
    protected int titleX(){
        return 23;
    }

    @Override
    protected void renderPage(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY, LaunchPadBlockEntity pad, PadData data){
        KindFilters filters = this.target(data).filters();
        boolean all = this.isAll(filters), deny = FilterTexts.isDeny(filters, this.kind);
        this.allButton.update(all);
        this.allowButton.update(!all && !deny);
        this.denyButton.update(!all && deny);
        this.footer.update(filters, this.listChosen);
    }

    @Override
    protected boolean keyPressed(int keyCode, boolean hasBeenHandled, LaunchPadBlockEntity pad){
        if(!hasBeenHandled && keyCode == InputConstants.KEY_ESCAPE){
            this.back();
            return true;
        }
        return super.keyPressed(keyCode, hasBeenHandled, pad);
    }

    private boolean isAll(KindFilters filters){
        return !this.listChosen && FilterTexts.size(filters, this.kind) == 0;
    }

    private void back(){
        this.openPage(MainPadScreen.of(this.object, this.state));
        this.play(LaunchPadsSounds.SCREEN_OFF);
    }

    private void chooseAll(){
        KindFilters filters = this.filters();
        if(this.isAll(filters))
            return;
        this.listChosen = false;
        if(FilterTexts.size(filters, this.kind) > 0)
            this.setFilters(this.cleared(filters));
        this.play(LaunchPadsSounds.SCREEN_ON);
    }

    private void chooseList(boolean deny){
        KindFilters filters = this.filters();
        boolean isCurrent = FilterTexts.isDeny(filters, this.kind) == deny;
        if(isCurrent && !this.isAll(filters))
            return;
        this.listChosen = true;
        if(!isCurrent)
            this.setFilters(this.withDeny(filters, deny));
        this.play(LaunchPadsSounds.SCREEN_ON);
    }

    private void switchKindOn(){
        this.setFilters(this.filters().withKind(this.kind, true));
        this.play(LaunchPadsSounds.SCREEN_ON);
    }
}
