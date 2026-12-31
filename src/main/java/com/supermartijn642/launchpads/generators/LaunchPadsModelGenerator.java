package com.supermartijn642.launchpads.generators;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.supermartijn642.core.generator.ResourceCache;
import com.supermartijn642.core.generator.ResourceGenerator;
import com.supermartijn642.core.generator.ResourceType;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.client.LaunchPadRenderer;
import com.supermartijn642.launchpads.client.PadItemModel;
import com.supermartijn642.launchpads.pad.NeonColor;
import com.supermartijn642.launchpads.pad.PadType;
import net.minecraft.world.item.DyeColor;

import java.util.LinkedHashMap;
import java.util.Map;

public class LaunchPadsModelGenerator extends ResourceGenerator {

    /**
     * Core Lib's model generator adds every texture to a generated 'minecraft:blocks' atlas file, which would clash with the hand-written one.
     */
    private final Map<String,JsonObject> models = new LinkedHashMap<>();

    public LaunchPadsModelGenerator(ResourceCache cache){
        super(LaunchPads.MODID, cache);
    }

    @Override
    public void generate(){
        for(PadType type : PadType.values()){
            String side = type.sideTexture();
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

                String sideSprite = sprite(color, side), plate = sprite(color, type.plateTexture()), chevrons = sprite(color, LaunchPadRenderer.CHEVRON_TEXTURE);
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

    private void coloredItemModel(PadType type){
        JsonArray overrides = new JsonArray();
        // In the order of their values: the last override whose value is reached is used
        for(DyeColor color : DyeColor.values()){
            JsonObject predicate = new JsonObject();
            predicate.addProperty(LaunchPads.MODID + ":" + PadItemModel.TYPE, PadItemModel.colorValue(color));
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

    public static String blockModel(PadType type, DyeColor color, boolean lit){
        return "block/" + type.identifier() + "/" + color.getName() + (lit ? "_lit" : "");
    }

    public static String itemModel(PadType type, DyeColor color){
        return "item/" + type.identifier() + "/" + color.getName();
    }

    private static String sprite(DyeColor color, String name){
        return "block/pad/" + color.getName() + "/" + name;
    }
}
