package com.supermartijn642.launchpads.generators;

import com.supermartijn642.core.generator.LanguageGenerator;
import com.supermartijn642.core.generator.ResourceCache;
import com.supermartijn642.launchpads.LaunchPads;

public class LaunchPadsLanguageGenerator extends LanguageGenerator {

    public LaunchPadsLanguageGenerator(String modid, ResourceCache cache){
        super(modid, cache, "en_us");
    }

    @Override
    public void generate(){
        this.itemGroup(LaunchPads.GROUP, "Launch Pads");
        this.block(LaunchPads.launch_pad, "Launch Pad");
        this.block(LaunchPads.advanced_launch_pad, "Advanced Launch Pad");

        // Item tooltip
        this.translation("launchpads.tooltip.target", "Target: %s");
        this.translation("launchpads.tooltip.targets", "Targets: %s/4");
        this.translation("launchpads.tooltip.range", "Range: %s blocks");
        this.translation("launchpads.tooltip.color", "Colour: %s");

        // Status
        this.translation("launchpads.status.clear_path", "Clear path");
        this.translation("launchpads.status.hits", "Hits %s on the way");
        this.translation("launchpads.status.out_of_range", "Out of range: %s / %s blocks");
        this.translation("launchpads.status.no_room", "No room to land");
        this.translation("launchpads.status.nothing_to_land_on", "Nothing to land on");
        this.translation("launchpads.status.other_dimension", "Target is in another dimension");
        this.translation("launchpads.status.unloaded", "Target isn't loaded: only players fly");
        this.translation("launchpads.status.no_target", "No target");
        this.translation("launchpads.warning.hits", "Hits %s on the way (%s, %s, %s). Raise the arc or clear the path.");
        this.translation("launchpads.target.none", "No target");
        this.translation("launchpads.coordinates", "%s, %s, %s");

        // Action bar
        this.translation("launchpads.action.target", "Target: %s · %s · %s");
        this.translation("launchpads.action.switched", "Switched to target %s: %s");
        this.translation("launchpads.action.target_set", "Target set");

        // Jade
        this.translation("config.jade.plugin_launchpads.launch_pad", "Launch Pads");
        this.translation("launchpads.waila.target", "Target: %s · %s");
        this.translation("launchpads.waila.active_target", "Target %s of %s");
        this.translation("launchpads.waila.target_mode", "Target mode: %s");

        // Aim HUD
        this.translation("launchpads.aim.look", "Look at a block");
        this.translation("launchpads.aim.controls", "%s: set target · Scroll: arc height · %s: cancel");
        this.translation("launchpads.aim.line", "%s · %s");
        this.translation("launchpads.aim.flight", "flight %s s");
        this.translation("launchpads.aim.raise_arc", "Scroll up to raise the arc");

        // Pad screen
        this.translation("launchpads.screen.launches", "Launches");
        this.translation("launchpads.screen.behaviour", "Behaviour");
        this.translation("launchpads.screen.arc_height", "Arc height %s");
        this.translation("launchpads.screen.pick", "Pick");
        this.translation("launchpads.screen.pick.tooltip", "Closes the screen; look at a block and left-click");
        this.translation("launchpads.screen.clear", "Clear");
        this.translation("launchpads.screen.clear.tooltip", "Remove the target");
        this.translation("launchpads.screen.power", "Power");
        this.translation("launchpads.screen.power.redstone.tooltip", "The target mode uses the redstone signal");
        this.translation("launchpads.screen.show_trajectory", "Show trajectory");
        this.translation("launchpads.screen.off", "Off");
        this.translation("launchpads.screen.on", "On");
        this.translation("launchpads.screen.range", "Range %s · ±%s");
        this.translation("launchpads.screen.preview.tooltip", "Drag to turn, scroll to zoom");
        this.translation("launchpads.screen.target_coordinates", "%s, %s, %s");
        this.translation("launchpads.screen.target_position", "%s, %s, %s · %s s");
        this.translation("launchpads.screen.other.tooltip", "Boats, minecarts, armor stands, TNT, projectiles");

        // Advanced screen
        this.translation("launchpads.screen.whole_pad", "Whole pad");
        this.translation("launchpads.screen.target_mode", "Target mode");
        this.translation("launchpads.screen.group_launch", "Group launch");
        this.translation("launchpads.screen.group_launch.tooltip", "Up to %s at once, at most %s players");
        this.translation("launchpads.screen.launch_delay", "Launch delay");
        this.translation("launchpads.screen.launch_delay.tooltip", "Time between stepping on and the launch");
        this.translation("launchpads.screen.launch_delay.seconds", "%s s");
        this.translation("launchpads.screen.rename", "Rename");
        this.translation("launchpads.screen.add", "+ add");
        this.translation("launchpads.screen.active_target", "Active target");

        // Power modes
        this.translation("launchpads.power.always_on", "Always on");
        this.translation("launchpads.power.always_on.tooltip", "Redstone does nothing");
        this.translation("launchpads.power.off_while_powered", "Off while powered");
        this.translation("launchpads.power.off_while_powered.tooltip", "A redstone signal switches it off");
        this.translation("launchpads.power.off_while_unpowered", "Off while unpowered");
        this.translation("launchpads.power.off_while_unpowered.tooltip", "Needs a redstone signal");
        this.translation("launchpads.power.toggle_on_pulse", "Toggle on pulse");
        this.translation("launchpads.power.toggle_on_pulse.tooltip", "Each pulse switches it on or off");
        this.translation("launchpads.power.launch_on_pulse", "Launch on pulse");
        this.translation("launchpads.power.launch_on_pulse.tooltip", "Launches whoever stands on it when a pulse comes");

        // Target modes
        this.translation("launchpads.target_mode.manual", "Manual");
        this.translation("launchpads.target_mode.manual.tooltip", "The target you open here");
        this.translation("launchpads.target_mode.cycle", "Cycle");
        this.translation("launchpads.target_mode.cycle.tooltip", "The next target after every launch");
        this.translation("launchpads.target_mode.random", "Random");
        this.translation("launchpads.target_mode.random.tooltip", "A random target for every launch");
        this.translation("launchpads.target_mode.sort_by_filter", "Sort by filter");
        this.translation("launchpads.target_mode.sort_by_filter.tooltip", "Everything goes to the first target whose filters take it");
        this.translation("launchpads.target_mode.round_trip", "Round trip");
        this.translation("launchpads.target_mode.round_trip.tooltip", "Each player gets the target after their last one");
        this.translation("launchpads.target_mode.pulse_cycles", "Pulse cycles");
        this.translation("launchpads.target_mode.pulse_cycles.tooltip", "Each redstone pulse picks the next target");
        this.translation("launchpads.target_mode.signal_strength_picks", "Signal strength picks");
        this.translation("launchpads.target_mode.signal_strength_picks.tooltip", "The strength of the signal picks the target");
        this.translation("launchpads.target_mode.pulse_randomizes", "Pulse randomizes");
        this.translation("launchpads.target_mode.pulse_randomizes.tooltip", "Each redstone pulse picks a random other target");

        // Trajectory
        this.translation("launchpads.trajectory.off", "Off");
        this.translation("launchpads.trajectory.active", "Active target");
        this.translation("launchpads.trajectory.all", "All targets");

        // Kinds
        this.translation("launchpads.kind.players", "Players");
        this.translation("launchpads.kind.animals", "Animals");
        this.translation("launchpads.kind.monsters", "Monsters");
        this.translation("launchpads.kind.items", "Items");
        this.translation("launchpads.kind.other", "Other");

        // Filter screens
        this.translation("launchpads.screen.back", "← back");
        this.translation("launchpads.screen.filter_title", "%s → %s");
        this.translation("launchpads.screen.all.players", "All players");
        this.translation("launchpads.screen.all.animals", "All animals");
        this.translation("launchpads.screen.all.monsters", "All monsters");
        this.translation("launchpads.screen.all.items", "All items");
        this.translation("launchpads.screen.all.tooltip", "Empties the list: every one is launched");
        this.translation("launchpads.screen.allow_list", "Allow list");
        this.translation("launchpads.screen.allow_list.tooltip", "Only these");
        this.translation("launchpads.screen.deny_list", "Deny list");
        this.translation("launchpads.screen.deny_list.tooltip", "All but these");
        this.translation("launchpads.screen.match_components", "Match components");
        this.translation("launchpads.screen.match_components.tooltip", "Same enchantments, name, damage...");
        this.translation("launchpads.screen.match_tags", "Match tags");
        this.translation("launchpads.screen.match_tags.tooltip", "Wheat also matches every other crop");
        this.translation("launchpads.screen.your_inventory", "Your inventory");
        this.translation("launchpads.screen.search.players", "Search players...");
        this.translation("launchpads.screen.search.animals", "Search animals...");
        this.translation("launchpads.screen.search.monsters", "Search monsters...");
        this.translation("launchpads.screen.selected", "%s selected");
        this.translation("launchpads.screen.scroll_for_more", "scroll for more");
        this.translation("launchpads.screen.online", "online");
        this.translation("launchpads.screen.offline", "offline");
        this.translation("launchpads.screen.filter.players.tooltip", "Choose which players");
        this.translation("launchpads.screen.filter.animals.tooltip", "Choose which animals");
        this.translation("launchpads.screen.filter.monsters.tooltip", "Choose which monsters");
        this.translation("launchpads.screen.filter.items.tooltip", "Choose which items");

        // Subtitles
        this.translation("subtitles.launchpads.launch_pad.launch", "Launch pad fires");
        this.translation("subtitles.launchpads.launch_pad.settle", "Launch pad settles");
        this.translation("subtitles.launchpads.launch_pad.hum", "Launch pad hums");
        this.translation("subtitles.launchpads.launch_pad.turn_on", "Launch pad powers up");
        this.translation("subtitles.launchpads.launch_pad.turn_off", "Launch pad powers down");
        this.translation("subtitles.launchpads.launch_pad.turn", "Launch pad turns");
        this.translation("subtitles.launchpads.launch_pad.dye", "Launch pad is dyed");
        this.translation("subtitles.launchpads.launch_pad.countdown", "Launch pad counts down");
        this.translation("subtitles.launchpads.launch.wind", "Wind rushes");
        this.translation("subtitles.launchpads.launch.landing", "Something lands softly");

        // Advancements
        this.advancement("root", "Launch Pads", "Get thrown around");
        this.advancement("liftoff", "Liftoff", "Be launched by a Launch Pad");
        this.advancement("pinpoint", "Pinpoint", "Land on target after a flight of at least 64 blocks");
        this.advancement("sorting_office", "Sorting Office", "Have an Advanced Launch Pad sort items to two different targets");
    }

    private void advancement(String name, String title, String description){
        this.translation(LaunchPads.MODID + ".advancement." + name + ".title", title);
        this.translation(LaunchPads.MODID + ".advancement." + name + ".description", description);
    }
}
