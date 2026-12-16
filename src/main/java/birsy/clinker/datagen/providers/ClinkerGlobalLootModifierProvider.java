package birsy.clinker.datagen.providers;

import birsy.clinker.core.Clinker;
import birsy.clinker.core.registry.ClinkerLootTables;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.data.GlobalLootModifierProvider;
import net.neoforged.neoforge.common.loot.AddTableLootModifier;
import net.neoforged.neoforge.common.loot.LootTableIdCondition;

import java.util.concurrent.CompletableFuture;

public class ClinkerGlobalLootModifierProvider extends GlobalLootModifierProvider {

    public ClinkerGlobalLootModifierProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries, Clinker.MOD_ID);
    }

    @Override
    protected void start() {
        add("mysterious_brew_additions", new AddTableLootModifier(new LootItemCondition[]{
                LootTableIdCondition.builder(BuiltInLootTables.SIMPLE_DUNGEON.location())
                        .or(LootTableIdCondition.builder(BuiltInLootTables.STRONGHOLD_CROSSING.location()))
                        .or(LootTableIdCondition.builder(BuiltInLootTables.STRONGHOLD_CORRIDOR.location()))
                        .or(LootTableIdCondition.builder(BuiltInLootTables.DESERT_PYRAMID.location()))
                        .or(LootTableIdCondition.builder(BuiltInLootTables.WOODLAND_MANSION.location()))
                        .or(LootTableIdCondition.builder(BuiltInLootTables.ANCIENT_CITY.location()))
                        .build()
        }, ClinkerLootTables.MYSTERIOUS_BREW_ADDITION));
    }
}
