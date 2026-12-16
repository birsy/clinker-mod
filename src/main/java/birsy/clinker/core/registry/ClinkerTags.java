package birsy.clinker.core.registry;

import birsy.clinker.common.ordnance.OrdnanceModifierType;
import birsy.clinker.core.Clinker;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;

public class ClinkerTags {
    public static final class Blocks {
        public static final TagKey<Block> WORKSTATION = BlockTags.create(Clinker.resource("valid_workstation_blocks"));
        public static final TagKey<Block> BRAMBLE_FLOWERS = BlockTags.create(Clinker.resource("bramble_flowers"));
        public static final TagKey<Block> OTHERSHORE_SOIL = BlockTags.create(Clinker.resource("othershore_soil"));
        public static final TagKey<Block> BRAMBLES = BlockTags.create(Clinker.resource("brambles"));
        public static final TagKey<Block> FOOTPRINTABLE = BlockTags.create(Clinker.resource("footprintable"));
        public static final TagKey<Block> MOGUL_DESTRUCTIBLE = BlockTags.create(Clinker.resource("mogul_destructible"));
        public static final TagKey<Block> OTHERSHORE_ORE_REPLACEABLES = BlockTags.create(Clinker.resource("othershore_ore_replaceables"));

        public static final TagKey<Block> SKIP_COLLISIONS_LUNGWYRM = BlockTags.create(Clinker.resource("skip_collisions_lungwyrm"));
        public static final TagKey<Block> SKIP_COLLISIONS_MOGUL = BlockTags.create(Clinker.resource("skip_collisions_mogul"));
    }

    public static final class Items {
        public static final TagKey<Item> NOT_BUOYANT = ItemTags.create(Clinker.resource("not_buoyant"));
        public static final TagKey<Item> ALCHEMISTS_CROSSBOW_REPAIRABLE = ItemTags.create(Clinker.resource("alchemists_crossbow_repairable"));
        public static final TagKey<Item> BASALT = ItemTags.create(Clinker.resource("basalt"));
        public static final TagKey<Item> SALTMOSS_PLANTS = ItemTags.create(Clinker.resource("saltmoss_plants"));
        public static final TagKey<Item> HERBS = ItemTags.create(Clinker.resource("herbs"));

    }

    public static class Entities {
        public static final TagKey<EntityType<?>> DOESNT_SCARE_GNOMAD_RUNTS = TagKey.create(Registries.ENTITY_TYPE, Clinker.resource("doesnt_scare_gnomad_runts"));
        public static final TagKey<EntityType<?>> GNOMADS = TagKey.create(Registries.ENTITY_TYPE, Clinker.resource("gnomads"));
        public static final TagKey<EntityType<?>> BIRTHABLE_HOMUNCULOIDS = TagKey.create(Registries.ENTITY_TYPE, Clinker.resource("birthable_homunculoids"));
        public static final TagKey<EntityType<?>> THORN_IMMUNE = TagKey.create(Registries.ENTITY_TYPE, Clinker.resource("thorn_immune"));
    }

    public static class Biomes {
        public static final TagKey<Biome> AVOID_PLAYER_SPAWN = TagKey.create(Registries.BIOME, Clinker.resource("avoid_player_spawn"));
        public static final TagKey<Biome> HAS_TOWN_RUINS = TagKey.create(Registries.BIOME, Clinker.resource("has_structure/town_ruins"));
        public static final TagKey<Biome> OTHERSHORE_CAVE_BIOME_REPLACEABLE = TagKey.create(Registries.BIOME, Clinker.resource("othershore_cave_biome_replaceable"));
    }

    public static final class DamageTypes {
        public static final TagKey<DamageType> THORNY = TagKey.create(Registries.DAMAGE_TYPE, Clinker.resource("thorny"));
    }

    public static class OrdnanceModifiers {
        public static final TagKey<OrdnanceModifierType<?>> DETONATES = TagKey.create(ClinkerRegistries.ORDNANCE_MODIFIER_TYPE_REGISTRY_KEY, Clinker.resource("detonates"));
        public static final TagKey<OrdnanceModifierType<?>> CAUSES_DETONATION = TagKey.create(ClinkerRegistries.ORDNANCE_MODIFIER_TYPE_REGISTRY_KEY, Clinker.resource("causes_detonation"));
    }
}
