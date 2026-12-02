package fr.takuma.backrooms.block;

import fr.takuma.backrooms.TakumaBackrooms;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;

public final class ModBlocks {
    // Les blocs de l'event sont incassables en survie/aventure : seule la régie (créatif) les pose et les retire.
    public static final Block EXIT_DOOR = register("porte_sortie", new ExitDoorBlock(AbstractBlock.Settings.create()
            .mapColor(MapColor.IRON_GRAY).strength(-1f, 3600000f).dropsNothing().sounds(BlockSoundGroup.METAL).luminance(s -> 3)));
    public static final Block FUSE_BOX = register("boitier", new FuseBoxBlock(AbstractBlock.Settings.create()
            .mapColor(MapColor.GRAY).strength(-1f, 3600000f).dropsNothing().sounds(BlockSoundGroup.METAL)
            .luminance(s -> s.get(FuseBoxBlock.POWERED) ? 6 : 0)));
    public static final Block CAGE_LOCK = register("verrou_cage", new CageLockBlock(AbstractBlock.Settings.create()
            .mapColor(MapColor.IRON_GRAY).strength(-1f, 3600000f).dropsNothing().sounds(BlockSoundGroup.CHAIN)));
    public static final Block HIDDEN_SYMBOL = register("symbole", new HiddenSymbolBlock(AbstractBlock.Settings.create()
            .strength(-1f, 3600000f).dropsNothing().noCollision().nonOpaque().replaceable().noBlockBreakParticles()));
    public static final Block INFO_POINT = register("point_info", new InfoPointBlock(AbstractBlock.Settings.create()
            .strength(-1f, 3600000f).dropsNothing().noCollision().nonOpaque().replaceable().noBlockBreakParticles()));

    public static final Block SYMBOL_PANEL = register("panneau_symboles", new SymbolPanelBlock(AbstractBlock.Settings.create()
            .mapColor(MapColor.GRAY).strength(-1f, 3600000f).dropsNothing().sounds(BlockSoundGroup.METAL).luminance(s -> 5)));
    public static final Block INTERCOM = register("interphone", new IntercomBlock(AbstractBlock.Settings.create()
            .mapColor(MapColor.GRAY).strength(-1f, 3600000f).dropsNothing().sounds(BlockSoundGroup.METAL).luminance(s -> 2)));
    public static final Block LOOT_CRATE = register("caisse", new LootCrateBlock(AbstractBlock.Settings.create()
            .mapColor(MapColor.OAK_TAN).strength(-1f, 3600000f).dropsNothing().sounds(BlockSoundGroup.WOOD)));

    private ModBlocks() {}

    private static Block register(String name, Block block) {
        return Registry.register(Registries.BLOCK, TakumaBackrooms.id(name), block);
    }

    public static void init() {
        // Le chargement de la classe enregistre tout.
    }
}
