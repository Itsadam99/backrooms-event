package fr.takuma.backrooms.game;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.util.DyeColor;
import net.minecraft.util.math.BlockPos;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/** Une escouade : un nom, une couleur (celle de ses morceaux de clé) et ses membres. */
public class Squad {
    public final String name;
    public final DyeColor color;
    public final Set<UUID> members = new LinkedHashSet<>();
    /** Point d'arrivée de l'escouade au Level 0 (pour qui revient après une déconnexion pendant la chute). */
    public BlockPos drop;

    public Squad(String name, DyeColor color) {
        this.name = name;
        this.color = color;
    }

    NbtCompound write() {
        NbtCompound nbt = new NbtCompound();
        nbt.putString("Name", name);
        nbt.putString("Color", color.getName());
        NbtList list = new NbtList();
        members.forEach(id -> list.add(NbtString.of(id.toString())));
        nbt.put("Members", list);
        if (drop != null) nbt.putLong("Drop", drop.asLong());
        return nbt;
    }

    static Squad read(NbtCompound nbt) {
        Squad squad = new Squad(nbt.getString("Name"), DyeColor.byName(nbt.getString("Color"), DyeColor.WHITE));
        NbtList list = nbt.getList("Members", 8);
        for (int i = 0; i < list.size(); i++) squad.members.add(UUID.fromString(list.getString(i)));
        if (nbt.contains("Drop")) squad.drop = BlockPos.fromLong(nbt.getLong("Drop"));
        return squad;
    }
}
