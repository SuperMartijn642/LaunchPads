package com.supermartijn642.launchpads.generators;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.supermartijn642.core.generator.ResourceCache;
import com.supermartijn642.core.generator.ResourceGenerator;
import com.supermartijn642.core.generator.ResourceType;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.client.PadItemModel;
import com.supermartijn642.launchpads.pad.NeonColor;
import com.supermartijn642.launchpads.pad.PadType;
import net.minecraft.world.item.DyeColor;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The pad models only fill in the hand-written templates in 'models/block/&lt;pad&gt;' and 'models/item/&lt;pad&gt;' with the dyed
 * sprites made by {@link com.supermartijn642.launchpads.client.NeonSprites} from the cyan
 * textures in 'textures/pad'. The plate, chevrons and sleeves of a placed pad are drawn by the block entity renderer.
 * <p>
 * Not a Core Lib model generator: that one adds every texture to a generated 'minecraft:blocks' atlas file, which would clash with
 * the hand-written one that adds the dyed sprites.
 */
public class LaunchPadsModelGenerator extends ResourceGenerator {

    /**
     * The texture of the chevron insert on the plate, with '_ready' and '_off' variants.
     */
    public static final String CHEVRON_TEXTURE = "lp_chevrons";

    private final Map<String,JsonObject> models = new LinkedHashMap<>();

    public LaunchPadsModelGenerator(ResourceCache cache){
        super(LaunchPads.MODID, cache);
    }

    @Override
    public void generate(){
        for(PadType type : PadType.values()){
            String side = sideTexture(type);
            for(DyeColor color : DyeColor.values()){
                for(boolean lit : new boolean[]{false, true}){
                    String sideSprite = sprite(color, lit ? side : side + "_off");
                    this.model(blockModel(type, color, lit), "block/" + type.identifier() + "/base", Map.of(
                        "top", "block/lp_top",
                        "shaft", "block/lp_shaft",
                        "bottom", "block/lp_bottom",
                        "side", sideSprite,
                        "side_neon", sideSprite + "_neon"
                    ));
                }

                String sideSprite = sprite(color, side), plate = sprite(color, plateTexture(type)), chevrons = sprite(color, CHEVRON_TEXTURE);
                this.model(itemModel(type, color), "item/" + type.identifier() + "/base", Map.of(
                    "top", "block/lp_top",
                    "shaft", "block/lp_shaft",
                    "bottom", "block/lp_bottom",
                    "side", sideSprite,
                    "side_neon", sideSprite + "_neon",
                    "plate", plate,
                    "plate_neon", plate + "_neon",
                    "chevrons", chevrons,
                    "chevrons_neon", chevrons + "_neon"
                ));
            }
            this.coloredItemModel(type);
        }
    }

    /**
     * Pad items show the pad at rest in the colour saved on the item.
     */
    private void coloredItemModel(PadType type){
        JsonArray overrides = new JsonArray();
        // In the order of their values: the last override whose value is reached is used
        for(DyeColor color : DyeColor.values()){
            JsonObject predicate = new JsonObject();
            predicate.addProperty(LaunchPads.MODID + ":" + PadItemModel.TYPE, colorValue(color));
            JsonObject override = new JsonObject();
            override.add("predicate", predicate);
            override.addProperty("model", LaunchPads.MODID + ":" + itemModel(type, color));
            overrides.add(override);
        }
        JsonObject json = new JsonObject();
        json.addProperty("parent", LaunchPads.MODID + ":" + itemModel(type, NeonColor.DEFAULT));
        json.add("overrides", overrides);
        this.add("item/" + type.identifier(), json);
    }

    private void model(String path, String parent, Map<String,String> textures){
        JsonObject json = new JsonObject();
        json.addProperty("parent", LaunchPads.MODID + ":" + parent);
        JsonObject texturesJson = new JsonObject();
        textures.keySet().stream().sorted().forEach(key -> texturesJson.addProperty(key, LaunchPads.MODID + ":" + textures.get(key)));
        json.add("textures", texturesJson);
        this.add(path, json);
    }

    private void add(String path, JsonObject json){
        this.models.put(path, json);
        this.cache.trackToBeGeneratedResource(ResourceType.ASSET, LaunchPads.MODID, "models", path, ".json");
    }

    @Override
    public void save(){
        this.models.forEach((path, json) -> this.cache.saveJsonResource(ResourceType.ASSET, json, LaunchPads.MODID, "models", path));
    }

    @Override
    public String getName(){
        return this.modName + " Model Generator";
    }

    /**
     * The value of the item model property {@link PadItemModel} for a colour. Property values are clamped to 1.
     */
    public static float colorValue(DyeColor color){
        return color.getId() / 16f;
    }

    public static String blockModel(PadType type, DyeColor color, boolean lit){
        return "block/" + type.identifier() + "/" + color.getName() + (lit ? "_lit" : "");
    }

    public static String itemModel(PadType type, DyeColor color){
        return "item/" + type.identifier() + "/" + color.getName();
    }

    /**
     * The texture of the pad's sides, the '_off' variant shows the neon unlit.
     */
    public static String sideTexture(PadType type){
        return type.isAdvanced() ? "adv_side" : "lp_side";
    }

    /**
     * The texture of the launch plate, with '_ready', '_none', '_range', '_off', '_flash' (and '_countdown' for the Advanced pad)
     * variants for the pad's states.
     */
    public static String plateTexture(PadType type){
        return type.isAdvanced() ? "lp_twin_plate" : "lp_ring_plate";
    }

    /**
     * A dyed pad sprite, see {@link com.supermartijn642.launchpads.client.NeonSprites#sprite}.
     */
    private static String sprite(DyeColor color, String name){
        return "block/pad/" + color.getName() + "/" + name;
    }
}
