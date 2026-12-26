package dev.mathcraft.village;

import dev.mathcraft.model.HamletPlan;
import dev.mathcraft.model.HouseBlueprint;
import dev.mathcraft.model.VillageRegistry;
import dev.mathcraft.model.WallPlan;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * Übersetzt die Bauteile der Pläne in Minecraft-Blöcke. Der Stil richtet sich nach der Umgebung des Dorfes:
 * Ebene, Taiga, Wüste, Savanne oder Schnee, passend zu den fünf Dorfarten von Minecraft.
 */
final class Palette {
    private static final Direction[] DIRS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    /** Arbeitsblöcke, reihum verteilt. Jeder Beruf bekommt so mit der Zeit einen Platz im Dorf. */
    private static final Block[] WORK_BLOCKS = {
            Blocks.COMPOSTER, Blocks.BLAST_FURNACE, Blocks.LECTERN, Blocks.SMITHING_TABLE, Blocks.BARREL,
            Blocks.FLETCHING_TABLE, Blocks.CARTOGRAPHY_TABLE, Blocks.BREWING_STAND, Blocks.GRINDSTONE,
            Blocks.LOOM, Blocks.SMOKER, Blocks.STONECUTTER, Blocks.CAULDRON
    };

    private final int style;

    Palette(int style) {
        this.style = style;
    }

    static Direction direction(int facing) {
        return DIRS[((facing % 4) + 4) % 4];
    }

    private boolean desert() {
        return style == VillageRegistry.STYLE_DESERT;
    }

    private Block planks() {
        return switch (style) {
            case VillageRegistry.STYLE_SPRUCE, VillageRegistry.STYLE_SNOWY -> Blocks.SPRUCE_PLANKS;
            case VillageRegistry.STYLE_SAVANNA -> Blocks.ACACIA_PLANKS;
            default -> Blocks.OAK_PLANKS;
        };
    }

    private Block log() {
        return switch (style) {
            case VillageRegistry.STYLE_SPRUCE -> Blocks.SPRUCE_LOG;
            case VillageRegistry.STYLE_SNOWY -> Blocks.STRIPPED_SPRUCE_LOG;
            case VillageRegistry.STYLE_SAVANNA -> Blocks.ACACIA_LOG;
            default -> Blocks.OAK_LOG;
        };
    }

    private Block woodStairs() {
        return switch (style) {
            case VillageRegistry.STYLE_SPRUCE, VillageRegistry.STYLE_SNOWY -> Blocks.SPRUCE_STAIRS;
            case VillageRegistry.STYLE_SAVANNA -> Blocks.ACACIA_STAIRS;
            default -> Blocks.OAK_STAIRS;
        };
    }

    /** Block für eine Zelle des Hausplans. {@code houseNumber} wählt den Arbeitsblock. */
    BlockState house(HouseBlueprint.Cell cell, int houseNumber) {
        Direction dir = direction(cell.facing());
        return switch (cell.kind()) {
            case FLOOR -> (desert() ? Blocks.SMOOTH_SANDSTONE : planks()).defaultBlockState();
            case FOUNDATION -> (desert() ? Blocks.SANDSTONE : Blocks.COBBLESTONE).defaultBlockState();
            case WALL, GABLE -> (desert() ? Blocks.CUT_SANDSTONE : planks()).defaultBlockState();
            case CORNER -> (desert() ? Blocks.SANDSTONE : log()).defaultBlockState();
            case GLASS -> Blocks.GLASS_PANE.defaultBlockState();
            case DOOR_LOWER -> door(dir, DoubleBlockHalf.LOWER);
            case DOOR_UPPER -> door(dir, DoubleBlockHalf.UPPER);
            case BED_FOOT -> Blocks.BED.red().defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, dir)
                    .setValue(BlockStateProperties.BED_PART, BedPart.FOOT);
            case BED_HEAD -> Blocks.BED.red().defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, dir)
                    .setValue(BlockStateProperties.BED_PART, BedPart.HEAD);
            case WORK -> WORK_BLOCKS[Math.floorMod(houseNumber, WORK_BLOCKS.length)].defaultBlockState();
            case TORCH -> Blocks.TORCH.defaultBlockState();
            case ROOF_STAIR -> (desert() ? Blocks.SANDSTONE_STAIRS : woodStairs())
                    .defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, dir);
            case ROOF_BLOCK -> (desert() ? Blocks.SANDSTONE : planks()).defaultBlockState();
            case PATH -> Blocks.DIRT_PATH.defaultBlockState();
        };
    }

    private BlockState door(Direction dir, DoubleBlockHalf half) {
        Block block = switch (style) {
            case VillageRegistry.STYLE_SPRUCE, VillageRegistry.STYLE_SNOWY -> Blocks.SPRUCE_DOOR;
            case VillageRegistry.STYLE_DESERT, VillageRegistry.STYLE_SAVANNA -> Blocks.ACACIA_DOOR;
            default -> Blocks.OAK_DOOR;
        };
        return block.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, dir)
                .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, half);
    }

    /** Füllmaterial unter einem Haus, wenn das Gelände dort tiefer liegt als der Fußboden. */
    BlockState foundationFill() {
        return (desert() ? Blocks.SANDSTONE : Blocks.COBBLESTONE).defaultBlockState();
    }

    /** Block für einen Mauerteil. {@code index}: Höhe über dem Boden, {@code top}: höchster Index dieser Säule. */
    BlockState wall(WallPlan.Part part, int index, int top, int x, int y, int z) {
        boolean surface = index == top;
        boolean inner = part == WallPlan.Part.MIDDLE || part == WallPlan.Part.INNER;
        // Für jede Lage fest, ob hier ein abweichender (z. B. bemooster) Stein sitzt.
        boolean variant = Math.floorMod(x * 31 + y * 17 + z * 7, 8) == 0;
        Block block = switch (style) {
            case VillageRegistry.STYLE_DESERT -> inner && !surface ? Blocks.SANDSTONE
                    : (part == WallPlan.Part.PILLAR ? Blocks.CHISELED_SANDSTONE : Blocks.CUT_SANDSTONE);
            case VillageRegistry.STYLE_SPRUCE -> part == WallPlan.Part.PILLAR ? Blocks.SPRUCE_LOG
                    : (variant || Math.floorMod(x + y + z, 5) == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE);
            case VillageRegistry.STYLE_SAVANNA -> part == WallPlan.Part.PILLAR ? Blocks.ACACIA_LOG
                    : (inner && !surface || variant ? Blocks.PACKED_MUD : Blocks.MUD_BRICKS);
            case VillageRegistry.STYLE_SNOWY -> surface && !inner && part != WallPlan.Part.PILLAR ? Blocks.SNOW_BLOCK
                    : (part == WallPlan.Part.PILLAR ? Blocks.STRIPPED_SPRUCE_LOG
                    : (inner && !surface ? Blocks.COBBLESTONE : Blocks.STONE_BRICKS));
            default -> inner ? (surface ? Blocks.STONE_BRICKS : Blocks.COBBLESTONE)
                    : (variant ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS);
        };
        return block.defaultBlockState();
    }

    /** Stufe der Treppe zum Wehrgang. */
    BlockState rampStair(int facing) {
        Block block = switch (style) {
            case VillageRegistry.STYLE_DESERT -> Blocks.SANDSTONE_STAIRS;
            case VillageRegistry.STYLE_SAVANNA -> Blocks.MUD_BRICK_STAIRS;
            default -> Blocks.COBBLESTONE_STAIRS;
        };
        return block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, direction(facing));
    }

    /** Vollblock unter den Treppenstufen. */
    BlockState rampFill() {
        Block block = switch (style) {
            case VillageRegistry.STYLE_DESERT -> Blocks.SANDSTONE;
            case VillageRegistry.STYLE_SAVANNA -> Blocks.MUD_BRICKS;
            default -> Blocks.COBBLESTONE;
        };
        return block.defaultBlockState();
    }

    BlockState torch() {
        return Blocks.TORCH.defaultBlockState();
    }

    BlockState path() {
        return Blocks.DIRT_PATH.defaultBlockState();
    }

    BlockState deco(WallPlan.DecoKind kind, int facing) {
        Direction dir = direction(facing);
        return switch (kind) {
            case BANNER -> (switch (style) {
                case VillageRegistry.STYLE_SPRUCE -> Blocks.WALL_BANNER.green();
                case VillageRegistry.STYLE_DESERT -> Blocks.WALL_BANNER.orange();
                case VillageRegistry.STYLE_SAVANNA -> Blocks.WALL_BANNER.yellow();
                case VillageRegistry.STYLE_SNOWY -> Blocks.WALL_BANNER.blue();
                default -> Blocks.WALL_BANNER.red();
            }).defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, dir);
            case TORCH -> Blocks.WALL_TORCH.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, dir);
            case LANTERN -> Blocks.LANTERN.defaultBlockState();
            // Die Stufen steigen zur Mauer hin an, also entgegen der Außenrichtung.
            case CORBEL -> rampStair(facing + 2).setValue(BlockStateProperties.HALF, Half.TOP);
            case BUTTRESS -> rampFill();
            case BUTTRESS_CAP -> rampStair(facing + 2);
            case BED_FOOT, BED_HEAD -> Blocks.BED.red().defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, dir)
                    .setValue(BlockStateProperties.BED_PART, kind == WallPlan.DecoKind.BED_FOOT ? BedPart.FOOT : BedPart.HEAD);
            case STRAW -> Blocks.HAY_BLOCK.defaultBlockState();
            case BARREL -> Blocks.BARREL.defaultBlockState();
            case ROOM_TORCH -> torch();
            case BARS -> {
                // Die Gitterstäbe müssen längs der Mauer verbunden sein.
                boolean alongX = facing % 2 == 0;
                yield Blocks.IRON_BARS.defaultBlockState()
                        .setValue(alongX ? BlockStateProperties.EAST : BlockStateProperties.NORTH, true)
                        .setValue(alongX ? BlockStateProperties.WEST : BlockStateProperties.SOUTH, true);
            }
        };
    }

    /** Block für einen Teil eines Weilers. {@code links}: Verbindungen eines Zauns (Nord, Ost, Süd, West). */
    BlockState hamlet(HamletPlan.Cell cell, boolean[] links) {
        return switch (cell.mat()) {
            case DIRT -> (desert() ? Blocks.SANDSTONE : Blocks.DIRT).defaultBlockState();
            case FARMLAND -> Blocks.FARMLAND.defaultBlockState().setValue(BlockStateProperties.MOISTURE, 7);
            case WATER -> Blocks.WATER.defaultBlockState();
            case WHEAT -> Blocks.WHEAT.defaultBlockState().setValue(BlockStateProperties.AGE_7, cell.facing());
            case CARROTS -> Blocks.CARROTS.defaultBlockState().setValue(BlockStateProperties.AGE_7, cell.facing());
            case POTATOES -> Blocks.POTATOES.defaultBlockState().setValue(BlockStateProperties.AGE_7, cell.facing());
            case FENCE -> (switch (style) {
                case VillageRegistry.STYLE_SPRUCE, VillageRegistry.STYLE_SNOWY -> Blocks.SPRUCE_FENCE;
                case VillageRegistry.STYLE_SAVANNA -> Blocks.ACACIA_FENCE;
                default -> Blocks.OAK_FENCE;
            }).defaultBlockState()
                    .setValue(BlockStateProperties.NORTH, links[0])
                    .setValue(BlockStateProperties.EAST, links[1])
                    .setValue(BlockStateProperties.SOUTH, links[2])
                    .setValue(BlockStateProperties.WEST, links[3]);
            case GATE -> (switch (style) {
                case VillageRegistry.STYLE_SPRUCE, VillageRegistry.STYLE_SNOWY -> Blocks.SPRUCE_FENCE_GATE;
                case VillageRegistry.STYLE_SAVANNA -> Blocks.ACACIA_FENCE_GATE;
                default -> Blocks.OAK_FENCE_GATE;
            }).defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
            case STONE -> foundationFill();
            case POST -> (desert() ? Blocks.CHISELED_SANDSTONE : log()).defaultBlockState();
            case PLANKS -> (desert() ? Blocks.CUT_SANDSTONE : planks()).defaultBlockState();
            case SLAB -> (desert() ? Blocks.SANDSTONE_SLAB : switch (style) {
                case VillageRegistry.STYLE_SPRUCE, VillageRegistry.STYLE_SNOWY -> Blocks.SPRUCE_SLAB;
                case VillageRegistry.STYLE_SAVANNA -> Blocks.ACACIA_SLAB;
                default -> Blocks.OAK_SLAB;
            }).defaultBlockState();
            case HAY -> Blocks.HAY_BLOCK.defaultBlockState();
            case BARREL -> Blocks.BARREL.defaultBlockState();
            case COMPOSTER -> Blocks.COMPOSTER.defaultBlockState();
            case TORCH -> torch();
        };
    }

    BlockState air() {
        return Blocks.AIR.defaultBlockState();
    }
}
