package fr.takuma.backrooms.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.StringIdentifiable;

/**
 * Point d'information invisible. Type « radio » : le talkie capte le message du canal dans un rayon de 16 blocs.
 * Type « plan » : le journal du cartographe lit le plan à 4 blocs. Les textes se règlent avec /takuma info.
 */
public class InfoPointBlock extends MarkerBlock {
    public enum Kind implements StringIdentifiable {
        RADIO("radio"), PLAN("plan");

        private final String id;

        Kind(String id) {
            this.id = id;
        }

        @Override
        public String asString() {
            return id;
        }
    }

    public static final EnumProperty<Kind> KIND = EnumProperty.of("type", Kind.class);
    public static final IntProperty CHANNEL = IntProperty.of("canal", 0, 15);

    public InfoPointBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(KIND, Kind.RADIO).with(CHANNEL, 0));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(KIND, CHANNEL);
    }
}
