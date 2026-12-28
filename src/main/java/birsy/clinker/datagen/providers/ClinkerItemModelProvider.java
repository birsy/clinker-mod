package birsy.clinker.datagen.providers;

import birsy.clinker.core.Clinker;
import birsy.clinker.core.registry.ClinkerItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.model.generators.*;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.registries.DeferredItem;

public class ClinkerItemModelProvider extends ItemModelProvider {
    public ClinkerItemModelProvider(PackOutput output, ExistingFileHelper exFileHelper) {
        super(output, Clinker.MOD_ID, exFileHelper);
    }

    @Override
    protected void registerModels() {
        this.basicItem(ClinkerItems.VITRIOL_BUCKET);
        this.basicItem(ClinkerItems.PAGE);
        this.basicItem(ClinkerItems.FISTFUL_OF_MAGGOTS);
        this.basicItem(ClinkerItems.CROSSBOW_REPEATER_ATTACHMENT);

        this.basicItem(ClinkerItems.SULFUR);
        this.basicItem(ClinkerItems.SALTPETRE);
        this.basicItem(ClinkerItems.HERBAL_AMALGAM);
        this.basicItem(ClinkerItems.HERBAL_SPIRIT);
        this.basicItem(ClinkerItems.MYSTERIOUS_BREW.get());

        this.handheldItem(ClinkerItems.PECULIAR_MIRROR.get());
        this.handheldItem(ClinkerItems.PESTLE.get());

        this.basicItem(ClinkerItems.MUSIC_DISC_CODA);

        this.basicItem(ClinkerItems.CORPSE_LILY_SEEDS);
        this.basicItem(ClinkerItems.HEAT_DUCT);

        this.spawnEggItem(ClinkerItems.GNOMAD_SPAWN_EGG.get());
        this.spawnEggItem(ClinkerItems.GNOMAD_RUNT_SPAWN_EGG.get());
        this.spawnEggItem(ClinkerItems.GNOMAD_MOGUL_SPAWN_EGG.get());
        this.spawnEggItem(ClinkerItems.SLAB_CRAB_SPAWN_EGG.get());

        this.withExistingParent(BuiltInRegistries.ITEM.getKey(ClinkerItems.DEBUG_ENTITY_ATTRACTOR.get()).toString(), BuiltInRegistries.ITEM.getKey(Items.CARROT_ON_A_STICK));
        this.withExistingParent(BuiltInRegistries.ITEM.getKey(ClinkerItems.DEBUG_ENTITY_POINTER.get()).toString(), BuiltInRegistries.ITEM.getKey(Items.ARROW));
        this.withExistingParent(BuiltInRegistries.ITEM.getKey(ClinkerItems.DEBUG_ENTITY_STRAFER.get()).toString(), BuiltInRegistries.ITEM.getKey(Items.STRING));
    }

    public ItemModelBuilder basicItem(DeferredItem<? extends Item> item) {
        return super.basicItem(item.get());
    }
}
