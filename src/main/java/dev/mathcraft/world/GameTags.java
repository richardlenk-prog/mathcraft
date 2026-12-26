package dev.mathcraft.world;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Die Block- und Biom-Tags, die der Mod braucht, über ihren Namen. So ist es gleich, in welcher Java-Klasse eine
 * Minecraft-Version sie führt.
 */
public final class GameTags {
    private GameTags() {
    }

    public static final TagKey<Block> BEDS = block("beds");
    public static final TagKey<Block> SAND = block("sand");
    public static final TagKey<Block> LEAVES = block("leaves");
    public static final TagKey<Block> LOGS = block("logs");
    public static final TagKey<Block> SAPLINGS = block("saplings");
    public static final TagKey<Block> CROPS = block("crops");
    public static final TagKey<Block> FLOWERS = block("flowers");
    public static final TagKey<Block> BASE_STONE = block("base_stone_overworld");
    private static final TagKey<Block> DIRT = block("dirt");

    public static final TagKey<Biome> VILLAGE_PLAINS = biome("has_structure/village_plains");
    public static final TagKey<Biome> VILLAGE_DESERT = biome("has_structure/village_desert");
    public static final TagKey<Biome> VILLAGE_SAVANNA = biome("has_structure/village_savanna");
    public static final TagKey<Biome> VILLAGE_SNOWY = biome("has_structure/village_snowy");
    public static final TagKey<Biome> VILLAGE_TAIGA = biome("has_structure/village_taiga");

    /**
     * Erdboden samt Grasblock. Seit Minecraft 26.1 gehört der Grasblock nicht mehr zum Tag "dirt", deshalb
     * werden Grasblock, Podsol und Myzel ausdrücklich mitgezählt.
     */
    public static boolean isSoil(BlockState state) {
        return state.is(DIRT) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.PODZOL) || state.is(Blocks.MYCELIUM);
    }

    private static TagKey<Block> block(String path) {
        return TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("minecraft", path));
    }

    private static TagKey<Biome> biome(String path) {
        return TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath("minecraft", path));
    }
}
