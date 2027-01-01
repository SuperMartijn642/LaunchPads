package com.supermartijn642.launchpads;

import com.supermartijn642.core.CommonUtils;
import com.supermartijn642.core.block.BaseBlockEntityType;
import com.supermartijn642.core.item.BaseBlockItem;
import com.supermartijn642.core.item.CreativeItemGroup;
import com.supermartijn642.core.item.ItemProperties;
import com.supermartijn642.core.network.PacketChannel;
import com.supermartijn642.core.network.PacketDirection;
import com.supermartijn642.core.registry.GeneratorRegistrationHandler;
import com.supermartijn642.core.registry.RegistrationHandler;
import com.supermartijn642.core.registry.RegistryEntryAcceptor;
import com.supermartijn642.launchpads.block.LaunchPadBlock;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.compat.theoneprobe.LaunchPadsTheOneProbePlugin;
import com.supermartijn642.launchpads.generators.*;
import com.supermartijn642.launchpads.packets.*;
import com.supermartijn642.launchpads.pad.KnownPlayers;
import com.supermartijn642.launchpads.pad.PadType;
import com.supermartijn642.launchpads.recipe.PadUpgradeRecipe;
import com.supermartijn642.papyrus.api.Papyrus;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

import java.util.function.Consumer;

@Mod(LaunchPads.MODID)
public class LaunchPads {

    public static final String MODID = "launchpads";

    public static final Logger LOGGER = CommonUtils.getLogger(MODID);

    public static final PacketChannel CHANNEL = PacketChannel.create(MODID);

    public static final CreativeItemGroup GROUP = CreativeItemGroup.create(MODID, () -> new ItemStack(LaunchPads.launch_pad_item));

    @RegistryEntryAcceptor(namespace = MODID, identifier = "launch_pad", registry = RegistryEntryAcceptor.Registry.BLOCKS)
    public static LaunchPadBlock launch_pad;
    @RegistryEntryAcceptor(namespace = MODID, identifier = "advanced_launch_pad", registry = RegistryEntryAcceptor.Registry.BLOCKS)
    public static LaunchPadBlock advanced_launch_pad;

    @RegistryEntryAcceptor(namespace = MODID, identifier = "launch_pad_tile", registry = RegistryEntryAcceptor.Registry.BLOCK_ENTITY_TYPES)
    public static BaseBlockEntityType<LaunchPadBlockEntity> launch_pad_tile;

    @RegistryEntryAcceptor(namespace = MODID, identifier = "launch_pad", registry = RegistryEntryAcceptor.Registry.ITEMS)
    public static Item launch_pad_item;
    @RegistryEntryAcceptor(namespace = MODID, identifier = "advanced_launch_pad", registry = RegistryEntryAcceptor.Registry.ITEMS)
    public static Item advanced_launch_pad_item;

    public static ResourceLocation identifier(String path){
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    public static LaunchPadBlock getBlock(PadType type){
        return switch(type){
            case LAUNCH_PAD -> launch_pad;
            case ADVANCED_LAUNCH_PAD -> advanced_launch_pad;
        };
    }

    public static Item getItem(PadType type){
        return switch(type){
            case LAUNCH_PAD -> launch_pad_item;
            case ADVANCED_LAUNCH_PAD -> advanced_launch_pad_item;
        };
    }

    public LaunchPads(FMLJavaModLoadingContext context){
        CHANNEL.registerMessage(PacketLaunch.class, PacketLaunch::new, PacketDirection.SERVER_TO_CLIENT, true);
        CHANNEL.registerMessage(PacketFlightEnd.class, PacketFlightEnd::new, PacketDirection.SERVER_TO_CLIENT, true);
        CHANNEL.registerMessage(PacketOpenPadScreen.class, PacketOpenPadScreen::new, PacketDirection.SERVER_TO_CLIENT, true);
        CHANNEL.registerMessage(PacketPlayerList.class, PacketPlayerList::new, PacketDirection.SERVER_TO_CLIENT, true);
        CHANNEL.registerMessage(PacketSetPowerMode.class, PacketSetPowerMode::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PacketSetTrajectoryMode.class, PacketSetTrajectoryMode::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PacketSetTargetMode.class, PacketSetTargetMode::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PacketSetGroupLaunch.class, PacketSetGroupLaunch::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PacketSetLaunchDelay.class, PacketSetLaunchDelay::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PacketSetActiveTarget.class, PacketSetActiveTarget::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PacketPadScreenClosed.class, PacketPadScreenClosed::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PacketRenameTarget.class, PacketRenameTarget::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PacketSetArcHeight.class, PacketSetArcHeight::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PacketSetTargetFilters.class, PacketSetTargetFilters::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PacketClearTarget.class, PacketClearTarget::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PacketStartAiming.class, PacketStartAiming::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PacketStopAiming.class, PacketStopAiming::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PacketSetTarget.class, PacketSetTarget::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PacketReopenPadScreen.class, PacketReopenPadScreen::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PacketPlayerListRequest.class, PacketPlayerListRequest::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PacketLaunchReceived.class, PacketLaunchReceived::new, PacketDirection.CLIENT_TO_SERVER, true);

        Papyrus.register(LaunchPadsConfig.class);

        register();
        registerGenerators();

        MinecraftForge.EVENT_BUS.addListener((Consumer<ServerStoppedEvent>)e -> KnownPlayers.clear());
        context.getModEventBus().addListener(LaunchPadsTheOneProbePlugin::interModEnqueue);

        if(CommonUtils.getEnvironmentSide().isClient())
            LaunchPadsClient.register(context.getModEventBus());
    }

    private static void register(){
        RegistrationHandler handler = RegistrationHandler.get(MODID);

        // Blocks
        for(PadType type : PadType.values())
            handler.registerBlock(type.identifier(), () -> new LaunchPadBlock(type));

        // Block entities
        handler.registerBlockEntityType("launch_pad_tile", () -> BaseBlockEntityType.create(LaunchPadBlockEntity::new, launch_pad, advanced_launch_pad));

        // Items
        for(PadType type : PadType.values())
            handler.registerItem(type.identifier(), () -> new BaseBlockItem(getBlock(type), ItemProperties.create().group(GROUP).maxStackSize(16)));

        // Data components
        LaunchPadsComponents.register(handler);

        // Sounds
        LaunchPadsSounds.register(handler);

        // Advancement triggers
        LaunchPadsTriggers.register(handler);

        // Recipe serializers
        handler.registerRecipeSerializer("pad_upgrade", PadUpgradeRecipe.SERIALIZER);
    }

    private static void registerGenerators(){
        GeneratorRegistrationHandler handler = GeneratorRegistrationHandler.get(MODID);
        handler.addGenerator(cache -> new LaunchPadsLanguageGenerator(MODID, cache));
        handler.addGenerator(LaunchPadsModelGenerator::new);
        handler.addGenerator(LaunchPadsBlockStateGenerator::new);
        // A lambda, not a method reference: the generator uses client classes, which a method reference would load on servers
        handler.addGenerator(cache -> new LaunchPadsItemInfoGenerator(cache));
        handler.addGenerator(LaunchPadsLootTableGenerator::new);
        handler.addGenerator(LaunchPadsRecipeGenerator::new);
        handler.addGenerator(LaunchPadsTagGenerator::new);
        handler.addGenerator(LaunchPadsAdvancementGenerator::new);
    }
}
