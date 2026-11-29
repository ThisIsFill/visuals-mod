package filevisuals;

import filevisuals.mixin.BlockDisplayInvoker;
import filevisuals.mixin.DisplayInvoker;
import net.minecraft.block.Block;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.util.math.AffineTransformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

// Кусочки фигур, видимые только тебе
public final class Props {
    private static int nextId = -2_000_000;

    public static DisplayEntity.BlockDisplayEntity spawn(ClientWorld world, double x, double y, double z, Block block,
                                                         Vector3f offset, Quaternionf turn, Vector3f size) {
        DisplayEntity.BlockDisplayEntity e = new DisplayEntity.BlockDisplayEntity(EntityType.BLOCK_DISPLAY, world);
        e.setId(nextId--);
        e.setPosition(x, y, z);
        ((BlockDisplayInvoker) e).filevisuals$setBlockState(block.getDefaultState());
        ((DisplayInvoker) e).filevisuals$setTransformation(
                new AffineTransformation(offset, turn, size, new Quaternionf()));
        world.addEntity(e);
        return e;
    }

    public static void remove(ClientWorld world, List<DisplayEntity.BlockDisplayEntity> list) {
        for (Entity e : list) world.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
        list.clear();
    }
}
