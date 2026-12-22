package com.supermartijn642.launchpads.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.pad.NeonColor;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.client.resources.metadata.animation.AnimationFrame;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * A sprite source that turns the pad's cyan textures into one set per dye, so the art only has to be drawn once.
 * <p>
 * For every texture and dye it adds two sprites: {@code <output>/<dye>/<name>}, the whole texture with its neon recoloured, and
 * {@code <output>/<dye>/<name>_neon}, only the neon pixels, drawn full bright over the first. Which pixels are neon is listed in the
 * atlas file: {@code neon} colours are recoloured, {@code keep} colours (the red notch) glow but keep their colour. A neon colour
 * is placed on the cyan ramp black, dim, glow, core, hot, white and gets the colour at the same place on the dye's ramp, so the
 * off and flash shades follow the dye too. Frames smaller than {@code size} are centred in a frame of that size (the 14x14
 * plates and 8x8 chevrons, so their mipmaps stay clean). Animations are kept.
 */
public record NeonSprites(List<ResourceLocation> textures, String output, int size, List<Integer> neon, List<Integer> keep) implements SpriteSource {

    public static final ResourceLocation TYPE = LaunchPads.identifier("neon_dyes");

    private static final Codec<Integer> HEX_COLOR = Codec.STRING.comapFlatMap(
        string -> {
            String hex = string.startsWith("#") ? string.substring(1) : string;
            try{
                if(hex.length() == 6)
                    return DataResult.success(Integer.parseInt(hex, 16));
            }catch(NumberFormatException ignored){
            }
            return DataResult.error(() -> "Not a colour: " + string);
        },
        color -> String.format(Locale.ROOT, "%06x", color)
    );
    public static final MapCodec<NeonSprites> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        ResourceLocation.CODEC.listOf().fieldOf("textures").forGetter(NeonSprites::textures),
        Codec.STRING.fieldOf("output").forGetter(NeonSprites::output),
        Codec.intRange(1, 256).optionalFieldOf("size", 1).forGetter(NeonSprites::size),
        HEX_COLOR.listOf().fieldOf("neon").forGetter(NeonSprites::neon),
        HEX_COLOR.listOf().optionalFieldOf("keep", List.of()).forGetter(NeonSprites::keep)
    ).apply(instance, NeonSprites::new));
    public static final SpriteSourceType SOURCE_TYPE = new SpriteSourceType(CODEC);

    /**
     * The sprite of a pad texture in a dye's colours, in the block atlas.
     * @param name the texture's file name, e.g. {@code lp_side}
     * @param neon whether to get only the neon pixels
     */
    public static ResourceLocation sprite(String name, DyeColor color, boolean neon){
        return LaunchPads.identifier("block/pad/" + color.getName() + "/" + name + (neon ? "_neon" : ""));
    }

    @Override
    public void run(ResourceManager resourceManager, Output output){
        Recolor[] recolors = new Recolor[DyeColor.values().length];
        for(DyeColor color : DyeColor.values())
            recolors[color.ordinal()] = new Recolor(this.neon, this.keep, NeonColor.of(color));
        for(ResourceLocation texture : this.textures){
            ResourceLocation file = TEXTURE_ID_CONVERTER.idToFile(texture);
            Optional<Resource> resource = resourceManager.getResource(file);
            if(resource.isEmpty()){
                LaunchPads.LOGGER.warn("Missing pad texture: {}", file);
                continue;
            }
            String name = texture.getPath().substring(texture.getPath().lastIndexOf('/') + 1);
            for(DyeColor color : DyeColor.values()){
                Recolor recolor = recolors[color.ordinal()];
                for(boolean neonOnly : new boolean[]{false, true}){
                    ResourceLocation id = ResourceLocation.fromNamespaceAndPath(texture.getNamespace(), this.output + "/" + color.getName() + "/" + name + (neonOnly ? "_neon" : ""));
                    output.add(id, (SpriteSupplier)loader -> this.load(id, resource.get(), recolor, neonOnly));
                }
            }
        }
    }

    private @Nullable SpriteContents load(ResourceLocation id, Resource resource, Recolor recolor, boolean neonOnly){
        Optional<AnimationMetadataSection> animation;
        try{
            ResourceMetadata metadata = resource.metadata();
            animation = metadata.getSection(AnimationMetadataSection.SERIALIZER);
        }catch(Exception e){
            LaunchPads.LOGGER.error("Unable to read the metadata of pad texture {}", id, e);
            return null;
        }

        NativeImage source;
        try(InputStream stream = resource.open()){
            source = NativeImage.read(stream);
        }catch(Exception e){
            LaunchPads.LOGGER.error("Unable to read pad texture {}", id, e);
            return null;
        }

        try(source){
            FrameSize frame = animation.map(a -> a.calculateFrameSize(source.getWidth(), source.getHeight())).orElse(new FrameSize(source.getWidth(), source.getHeight()));
            if(!Mth.isMultipleOf(source.getWidth(), frame.width()) || !Mth.isMultipleOf(source.getHeight(), frame.height())){
                LaunchPads.LOGGER.error("Pad texture {} size {}x{} isn't a multiple of its frame size {}x{}", id, source.getWidth(), source.getHeight(), frame.width(), frame.height());
                return null;
            }
            int columns = source.getWidth() / frame.width(), rows = source.getHeight() / frame.height();
            int width = Math.max(frame.width(), this.size), height = Math.max(frame.height(), this.size);
            int offsetX = (width - frame.width()) / 2, offsetY = (height - frame.height()) / 2;

            NativeImage image = new NativeImage(width * columns, height * rows, true);
            for(int column = 0; column < columns; column++){
                for(int row = 0; row < rows; row++){
                    for(int x = 0; x < frame.width(); x++){
                        for(int y = 0; y < frame.height(); y++){
                            // The image holds its pixels as ABGR, the colours here are ARGB. Swapping red and blue converts both ways
                            int pixel = FastColor.ABGR32.fromArgb32(source.getPixelRGBA(column * frame.width() + x, row * frame.height() + y));
                            image.setPixelRGBA(column * width + offsetX + x, row * height + offsetY + y, FastColor.ABGR32.fromArgb32(recolor.apply(pixel, neonOnly)));
                        }
                    }
                }
            }

            FrameSize padded = new FrameSize(width, height);
            ResourceMetadata paddedAnimation = animation.map(a -> new AnimationMetadataSection(frames(a), width, height, a.getDefaultFrameTime(), a.isInterpolatedFrames()))
                .map(a -> new ResourceMetadata.Builder().put(AnimationMetadataSection.SERIALIZER, a).build())
                .orElse(ResourceMetadata.EMPTY);
            return new SpriteContents(id, padded, image, paddedAnimation);
        }
    }

    /**
     * The frames listed in an animation, which the section only hands out one at a time.
     */
    private static List<AnimationFrame> frames(AnimationMetadataSection animation){
        List<AnimationFrame> frames = new ArrayList<>();
        animation.forEachFrame((index, time) -> frames.add(new AnimationFrame(index, time)));
        return frames;
    }

    @Override
    public SpriteSourceType type(){
        return SOURCE_TYPE;
    }

    /**
     * Maps the neon colours of the cyan art to one dye.
     */
    private static final class Recolor {

        private final Int2IntMap colors = new Int2IntOpenHashMap();
        private final IntSet glowing = new IntOpenHashSet();

        Recolor(List<Integer> neon, List<Integer> keep, NeonColor to){
            NeonColor from = NeonColor.of(NeonColor.DEFAULT);
            int[] fromRamp = ramp(from), toRamp = ramp(to);
            for(int color : neon){
                int rgb = color & 0xffffff;
                this.colors.put(rgb, map(rgb, fromRamp, toRamp));
                this.glowing.add(rgb);
            }
            for(int color : keep){
                int rgb = color & 0xffffff;
                this.colors.putIfAbsent(rgb, rgb);
                this.glowing.add(rgb);
            }
        }

        /**
         * @param argb      a pixel of the cyan art
         * @param neonOnly  whether pixels that don't glow become transparent
         */
        int apply(int argb, boolean neonOnly){
            int alpha = argb >>> 24;
            if(alpha == 0)
                return 0;
            int rgb = argb & 0xffffff;
            if(!this.glowing.contains(rgb))
                return neonOnly ? 0 : argb;
            return (alpha << 24) | this.colors.get(rgb);
        }

        private static int[] ramp(NeonColor color){
            return new int[]{0x000000, color.dim(), color.glow(), color.core(), color.hot(), 0xffffff};
        }

        /**
         * Finds the closest point to a colour on the first ramp and returns the same point on the second.
         */
        private static int map(int rgb, int[] fromRamp, int[] toRamp){
            int bestSegment = 0;
            float bestT = 0;
            double bestDistance = Double.MAX_VALUE;
            for(int segment = 0; segment < fromRamp.length - 1; segment++){
                float t = project(rgb, fromRamp[segment], fromRamp[segment + 1]);
                double distance = distanceSqr(rgb, NeonColor.blend(fromRamp[segment], fromRamp[segment + 1], t));
                if(distance < bestDistance){
                    bestDistance = distance;
                    bestSegment = segment;
                    bestT = t;
                }
            }
            return NeonColor.blend(toRamp[bestSegment], toRamp[bestSegment + 1], bestT);
        }

        private static float project(int rgb, int a, int b){
            double dr = red(b) - red(a), dg = green(b) - green(a), db = blue(b) - blue(a);
            double length = dr * dr + dg * dg + db * db;
            if(length == 0)
                return 0;
            double t = ((red(rgb) - red(a)) * dr + (green(rgb) - green(a)) * dg + (blue(rgb) - blue(a)) * db) / length;
            return (float)Mth.clamp(t, 0, 1);
        }

        private static double distanceSqr(int a, int b){
            double dr = red(a) - red(b), dg = green(a) - green(b), db = blue(a) - blue(b);
            return dr * dr + dg * dg + db * db;
        }

        private static int red(int rgb){
            return (rgb >> 16) & 255;
        }

        private static int green(int rgb){
            return (rgb >> 8) & 255;
        }

        private static int blue(int rgb){
            return rgb & 255;
        }
    }
}
