package fr.takuma.backrooms.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;

/** Symbole caché sur un mur, que seul le caméscope du caméraman fait apparaître. */
public class HiddenSymbolBlock extends MarkerBlock {
    public static final String[] SYMBOLS = {
            "œil", "spirale", "triangle", "croix", "lune", "main", "clé", "porte",
            "flèche", "cercle", "étoile", "vague", "échelle", "lampe", "sablier", "visage"
    };
    public static final IntProperty SYMBOL = IntProperty.of("symbole", 0, SYMBOLS.length - 1);

    public HiddenSymbolBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(SYMBOL, 0));
    }

    public static String name(BlockState state) {
        return SYMBOLS[state.get(SYMBOL)];
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(SYMBOL);
    }
}
