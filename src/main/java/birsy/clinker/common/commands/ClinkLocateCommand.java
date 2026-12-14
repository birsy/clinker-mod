package birsy.clinker.common.commands;

import birsy.clinker.common.world.level.gen.OthershoreBiomeSource;
import birsy.clinker.common.world.level.gen.OthershoreChunkGenerator;
import birsy.clinker.common.world.level.gen.system.metachunk.MetaChunkMap;
import birsy.clinker.common.world.level.gen.system.metachunk.MetaChunkMapHolder;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeature;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeaturePlacementContext;
import birsy.clinker.core.Clinker;
import birsy.clinker.core.registry.ClinkerRegistries;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.datafixers.util.Pair;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.commands.LocateCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.RandomState;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;

public class ClinkLocateCommand {
    private static final int DEFAULT_RADIUS = 10000;

    private static final DynamicCommandExceptionType UNKNOWN_TYPE = new DynamicCommandExceptionType(
            id -> Component.literal("unknown world feature type: " + id)
    );
    private static final DynamicCommandExceptionType INVALID_DIMENSION = new DynamicCommandExceptionType(
            id -> Component.literal("dimension " + id + " does not support world features!")
    );

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext context) {
        dispatcher.register(Commands.literal("clinklocate")
                .requires(src -> src.hasPermission(2))
                .then(Commands.argument("type", ResourceLocationArgument.id())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(ClinkerRegistries.WORLD_FEATURE_REGISTRY.keySet(), builder))
                        .executes(ctx -> run(ctx, DEFAULT_RADIUS))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(16, 100_000))
                                .executes(ctx -> run(ctx, IntegerArgumentType.getInteger(ctx, "radius"))))));
    }

    private static int run(CommandContext<CommandSourceStack> ctx, int radius) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        ServerLevel level = src.getLevel();

        ResourceLocation id = ResourceLocationArgument.getId(ctx, "type");
        WorldFeature.Type<?,?> type = ClinkerRegistries.WORLD_FEATURE_REGISTRY.getOptional(id)
                .orElseThrow(() -> UNKNOWN_TYPE.create(id));

        if (!(level.getChunkSource().getGenerator() instanceof OthershoreChunkGenerator generator))
            throw INVALID_DIMENSION.create(level.dimension());

        if (!(generator.getBiomeSource() instanceof OthershoreBiomeSource biomeSource))
            throw INVALID_DIMENSION.create(level.dimension());

        RandomState randomState = level.getChunkSource().chunkMap.randomState();
        MetaChunkMap map = ((MetaChunkMapHolder) (Object) randomState).clinker$metaChunkMap();
        WorldFeaturePlacementContext placementContext = new WorldFeaturePlacementContext(generator, biomeSource, level, randomState);

        BlockPos origin = BlockPos.containing(src.getPosition());
        MinecraftServer server = src.getServer();

        CompletableFuture.supplyAsync(() -> map.findNearestWorldFeature(
                        type, origin.getX(), origin.getY(), origin.getZ(), radius, placementContext),
                        Util.backgroundExecutor())
                .whenComplete((result, error) -> server.execute(() -> {
                    if (error != null) {
                        Clinker.LOGGER.error("clinkLocate failed ", error);
                        src.sendFailure(Component.literal("search failed for mysterious reasons"));
                    } else if (result.isEmpty()) {
                        src.sendFailure(Component.literal("could not find a world feature of type " + id + " within a reasonable distance."));
                    } else {
                        sendResult(src, id, origin, result.get());
                    }
                }));
        return Command.SINGLE_SUCCESS;
    }

    private static void sendResult(CommandSourceStack src, ResourceLocation id, BlockPos origin, BlockPos found) {
        int dist = Mth.floor(Mth.length(found.getX() - origin.getX(), found.getZ() - origin.getZ()));
        Component component = ComponentUtils.wrapInSquareBrackets(Component.translatable("chat.coordinates", found.getX(), found.getY(), found.getZ()))
                .withStyle(
                        c -> c.withColor(ChatFormatting.GREEN)
                                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/tp @s " + found.getX() + " " + found.getY() + " " + found.getZ()))
                                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("chat.coordinates.tooltip")))
                );
        src.sendSuccess(() -> Component.literal("The nearest " + id + " at ").append(component)
                .append(" (" + dist + " blocks away)"), false);
    }
}
