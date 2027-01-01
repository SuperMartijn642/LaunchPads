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
        this.translation("launchpads.tooltip.info", "Launches whoever steps on it to a target");
        this.translation("launchpads.tooltip.info.advanced", "Launches to up to four targets");
        this.translation("launchpads.tooltip.target", "Target: %s at %s");
        this.translation("launchpads.tooltip.targets", "Targets: %s of %s");
        this.translation("launchpads.tooltip.targets.entry", " %s: %s at %s");
        this.translation("launchpads.tooltip.range", "Range: %s blocks");
        this.translation("launchpads.tooltip.color", "Color: %s");

        // Status
        this.translation("launchpads.status.clear_path", "Clear path");
        this.translation("launchpads.status.hits", "Hits %s on the way");
        this.translation("launchpads.status.out_of_range", "Out of range: %s / %s blocks");
        this.translation("launchpads.status.out_of_height", "Too high or low: at most %s blocks up or down");
        this.translation("launchpads.status.no_room", "No room to land");
        this.translation("launchpads.status.nothing_to_land_on", "Nothing to land on");
        this.translation("launchpads.status.other_dimension", "Target is in another dimension");
        this.translation("launchpads.status.unloaded", "Target isn't loaded: only players fly");
        this.translation("launchpads.status.no_target", "No target");
        this.translation("launchpads.warning.hits", "Hits %s at %s, %s, %s: raise the arc or clear the path");
        this.translation("launchpads.target.none", "No target");
        this.translation("launchpads.coordinates", "%s, %s, %s");

        // Action bar
        this.translation("launchpads.action.target", "Target: %s \u00B7 %s \u00B7 %s");
        this.translation("launchpads.action.switched", "Switched to target %s: %s");
        this.translation("launchpads.action.only_target", "%s is the only target");
        this.translation("launchpads.action.target_set", "Target set: %s");
        this.translation("launchpads.wait.off", "The pad is off");
        this.translation("launchpads.wait.liquid", "The pad doesn't work in water");
        this.translation("launchpads.wait.filtered", "The pad's filters don't launch you");

        // Jade
        this.translation("config.jade.plugin_launchpads.launch_pad", "Launch Pads");
        this.translation("launchpads.waila.target", "Target: %s \u00B7 %s");
        this.translation("launchpads.waila.active_target", "Target %s of %s");
        this.translation("launchpads.waila.target_mode", "Target mode: %s");

        // Aim HUD
        this.translation("launchpads.aim.look", "Look at a block");
        this.translation("launchpads.aim.no_block", "Pick where the pad launches to");
        this.translation("launchpads.aim.controls", "%s: set target \u00B7 %s: arc height \u00B7 %s: cancel");
        this.translation("launchpads.aim.scroll", "Scroll");
        this.translation("launchpads.aim.scroll_up", "Scroll up");
        this.translation("launchpads.aim.line", "%s \u00B7 %s");
        this.translation("launchpads.aim.flight", "%s s");
        this.translation("launchpads.aim.details", "flight %s s \u00B7 arc %s");
        this.translation("launchpads.aim.raise_arc", "%s to raise the arc");
        this.translation("launchpads.aim.stopped.distance", "Stopped picking a target: too far from the pad");
        this.translation("launchpads.aim.stopped.idle", "Stopped picking a target");

        // Pad screen
        this.translation("launchpads.screen.launches", "Launches");
        this.translation("launchpads.screen.behaviour", "Behavior");
        this.translation("launchpads.screen.arc_height", "Arc height");
        this.translation("launchpads.screen.arc_height.tooltip", "How many blocks the arc rises above the pad or the target, whichever is higher. Scroll to change it by one");
        this.translation("launchpads.screen.arc_height.no_target", "Pick a target first");
        this.translation("launchpads.screen.pick", "Pick target");
        this.translation("launchpads.screen.pick.tooltip", "Closes this screen. Look at a block and press %s to launch to it");
        this.translation("launchpads.screen.clear.tooltip", "Remove the target");
        this.translation("launchpads.screen.no_target.hint", "Pick a block to launch to");
        this.translation("launchpads.screen.power", "Redstone");
        this.translation("launchpads.screen.power.redstone.tooltip", "The target mode already uses the redstone signal");
        this.translation("launchpads.screen.show_trajectory", "Show trajectory");
        this.translation("launchpads.screen.show_trajectory.tooltip", "Shows the arc in the world, for everyone near the pad");
        this.translation("launchpads.screen.off", "Off");
        this.translation("launchpads.screen.on", "On");
        this.translation("launchpads.screen.range", "Range: %s blocks");
        this.translation("launchpads.screen.range.tooltip", "Targets up to %s blocks away and %s blocks up or down");
        this.translation("launchpads.screen.preview.tooltip", "Drag to turn, scroll to zoom");
        this.translation("launchpads.screen.target_coordinates", "%s, %s, %s");
        this.translation("launchpads.screen.other.tooltip", "Boats, minecarts, armor stands, TNT, arrows, tridents");
        this.translation("launchpads.screen.launched", "Launched");
        this.translation("launchpads.screen.not_launched", "Not launched");

        // Advanced screen
        this.translation("launchpads.screen.whole_pad", "Whole pad");
        this.translation("launchpads.screen.target_mode", "Target mode");
        this.translation("launchpads.screen.group_launch", "Group launch");
        this.translation("launchpads.screen.group_launch.tooltip", "Up to %s at once, at most %s players");
        this.translation("launchpads.screen.launch_delay", "Launch delay");
        this.translation("launchpads.screen.launch_delay.tooltip", "Time between stepping on and the launch");
        this.translation("launchpads.screen.launch_delay.seconds", "%s s");
        this.translation("launchpads.screen.rename.tooltip", "Rename the target");
        this.translation("launchpads.screen.rename.save", "Save the name");
        this.translation("launchpads.screen.active_target.tooltip", "The pad launches to this target now");
        this.translation("launchpads.screen.empty_target.tooltip", "Open it to add a target");

        // Power modes
        this.translation("launchpads.power.always_on", "Always on");
        this.translation("launchpads.power.always_on.tooltip", "Redstone does nothing");
        this.translation("launchpads.power.off_while_powered", "Off if powered");
        this.translation("launchpads.power.off_while_powered.tooltip", "A redstone signal switches it off");
        this.translation("launchpads.power.off_while_unpowered", "On if powered");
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
        this.translation("launchpads.target_mode.pulse_cycles", "Pulse: next");
        this.translation("launchpads.target_mode.pulse_cycles.tooltip", "Each redstone pulse picks the next target");
        this.translation("launchpads.target_mode.signal_strength_picks", "Signal strength");
        this.translation("launchpads.target_mode.signal_strength_picks.tooltip", "The strength of the signal picks the target");
        this.translation("launchpads.target_mode.pulse_randomizes", "Pulse: random");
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
        this.translation("launchpads.screen.back", "Back to the pad");
        this.translation("launchpads.screen.filter_title", "%s \u2192 %s");
        this.translation("launchpads.screen.all.players", "All players");
        this.translation("launchpads.screen.all.animals", "All animals");
        this.translation("launchpads.screen.all.monsters", "All monsters");
        this.translation("launchpads.screen.all.items", "All items");
        this.translation("launchpads.screen.all.tooltip", "Empties the list, so all of them are launched");
        this.translation("launchpads.screen.allow_list", "Allow list");
        this.translation("launchpads.screen.allow_list.tooltip", "Launches only what's selected");
        this.translation("launchpads.screen.deny_list", "Deny list");
        this.translation("launchpads.screen.deny_list.tooltip", "Launches everything but what's selected");
        this.translation("launchpads.screen.match_components", "Match components");
        this.translation("launchpads.screen.match_components.tooltip", "Enchantments, name, damage and so on must be the same too");
        this.translation("launchpads.screen.match_tags", "Match tags");
        this.translation("launchpads.screen.match_tags.tooltip", "Wheat also matches every other crop");
        this.translation("launchpads.screen.item_list", "Listed items");
        this.translation("launchpads.screen.empty_slot.tooltip", "Click an item in your inventory below to list it");
        this.translation("launchpads.screen.your_inventory", "Your inventory");
        this.translation("launchpads.screen.click_to_add", "click to add");
        this.translation("launchpads.screen.list_full", "The list is full");
        this.translation("launchpads.screen.item.add", "Click to list it");
        this.translation("launchpads.screen.item.remove", "Click to take it off the list");
        this.translation("launchpads.screen.item.missing", "Missing item: %s");
        this.translation("launchpads.screen.search.players", "Search players...");
        this.translation("launchpads.screen.search.animals", "Search animals...");
        this.translation("launchpads.screen.search.monsters", "Search monsters...");
        this.translation("launchpads.screen.nothing_found", "Nothing found");
        this.translation("launchpads.screen.tile.add", "Click to select");
        this.translation("launchpads.screen.tile.remove", "Click to deselect");
        this.translation("launchpads.screen.launches_all.players", "Launches all players");
        this.translation("launchpads.screen.launches_all.animals", "Launches all animals");
        this.translation("launchpads.screen.launches_all.monsters", "Launches all monsters");
        this.translation("launchpads.screen.launches_all.items", "Launches all items");
        this.translation("launchpads.screen.launches_only", "Launches only the %s selected");
        this.translation("launchpads.screen.launches_but", "Launches all but the %s selected");
        this.translation("launchpads.screen.list_empty.players", "Nobody selected yet: launches all");
        this.translation("launchpads.screen.list_empty.animals", "Nothing selected yet: launches all");
        this.translation("launchpads.screen.list_empty.monsters", "Nothing selected yet: launches all");
        this.translation("launchpads.screen.list_empty.items", "Nothing listed yet: launches all");
        this.translation("launchpads.screen.kind_off", "%s are off: click to turn on");
        this.translation("launchpads.screen.online", "online");
        this.translation("launchpads.screen.offline", "offline");
        this.translation("launchpads.screen.filter.players.tooltip", "Choose which players");
        this.translation("launchpads.screen.filter.animals.tooltip", "Choose which animals");
        this.translation("launchpads.screen.filter.monsters.tooltip", "Choose which monsters");
        this.translation("launchpads.screen.filter.items.tooltip", "Choose which items");

        // Config
        this.config("pads", "Ranges", "How far each launch pad reaches");
        this.config("pads.launchPad", "Launch Pad");
        this.config("pads.advancedLaunchPad", "Advanced Launch Pad");
        for(String pad : new String[]{"launchPad", "advancedLaunchPad"}){
            this.config("pads." + pad + ".range", "Range", "How many blocks away from the pad its targets can be");
            this.config("pads." + pad + ".verticalRange", "Vertical range", "How many blocks above or below the pad its targets can be");
            this.config("pads." + pad + ".maxArcHeight", "Highest arc", "How many blocks an arc can rise above the pad or its target, whichever is higher");
        }
        this.config("launching", "Launching", "What launch pads launch, and how often");
        this.config("launching.cooldown", "Cooldown", "How long until the same pad launches the same entity again");
        this.config("launching.chainDelay", "Wait between pads", "How long an entity that was launched onto another pad waits there before that pad launches it");
        this.config("launching.safeFlight", "No fall damage", "Launched entities take no fall damage until they next touch the ground");
        this.config("launching.allowMonsters", "Launch monsters", "When off, the Monsters option is hidden in the screens of the pads");
        this.config("launching.allowOther", "Launch other entities", "Boats, minecarts, armor stands, TNT, arrows and tridents. When off, the Other option is hidden in the screens of the pads");
        this.config("groupLaunch", "Group launch", "Limits for pads with Group launch turned on");
        this.config("groupLaunch.maxEntities", "Most entities", "How many entities a pad launches at once, players included");
        this.config("groupLaunch.maxPlayers", "Most players", "How many players a pad launches at once");
        this.config("trajectories", "Trajectories", "How you see the arcs of pads with Show trajectory turned on in their screen");
        this.config("trajectories.display", "Show arcs", "Only of pads with Show trajectory turned on in their screen. Other players choose this for themselves");
        this.config("trajectories.display.always", "Always");
        this.config("trajectories.display.holding_pad", "When holding a pad");
        this.config("trajectories.display.never", "Never");
        this.config("trajectories.distance", "View distance", "How many blocks away from the nearest part of an arc you still see it");
        this.config("trajectories.distance.hidden", "Trajectories are never shown");
        this.config("effects", "Effects", "How launches look and how the screens of the pads sound");
        this.config("effects.launchAnimations", "Launch animations", "Pads show a moving plate, a flash and rings when they launch something");
        this.config("effects.flightTrails", "Flight trails", "Launched entities leave a trail in the color of the pad");
        this.config("effects.screenBlips", "Electronic sounds", "The screens of the pads make electronic sounds. When off, they make the normal click");
        this.config("effects.screenBlips.play", "Play screen sound");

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
        this.advancement("sorting_office", "Sorting office", "Have an Advanced Launch Pad sort items to two different targets");
    }

    private void config(String path, String name){
        this.translation("config." + LaunchPads.MODID + "." + path, name);
    }

    private void config(String path, String name, String tooltip){
        this.config(path, name);
        this.config(path + ".tooltip", tooltip);
    }

    private void advancement(String name, String title, String description){
        this.translation(LaunchPads.MODID + ".advancement." + name + ".title", title);
        this.translation(LaunchPads.MODID + ".advancement." + name + ".description", description);
    }
}
