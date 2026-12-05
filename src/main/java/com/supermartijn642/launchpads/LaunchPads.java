package com.supermartijn642.launchpads;

import com.supermartijn642.core.CommonUtils;
import com.supermartijn642.core.registry.GeneratorRegistrationHandler;
import com.supermartijn642.core.registry.RegistrationHandler;
import com.supermartijn642.launchpads.generators.LaunchPadsLanguageGenerator;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;

public class LaunchPads implements ModInitializer {

    public static final String MODID = "launchpads";

    public static Identifier identifier(String path){
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    public static final Logger LOGGER = CommonUtils.getLogger(MODID);

    @Override
    public void onInitialize(){
        register();
        registerGenerators();
    }

    private static void register(){
        RegistrationHandler handler = RegistrationHandler.get(MODID);
    }

    public static void registerGenerators(){
        GeneratorRegistrationHandler handler = GeneratorRegistrationHandler.get(MODID);
        handler.addGenerator(cache -> new LaunchPadsLanguageGenerator(MODID, cache));
    }
}
