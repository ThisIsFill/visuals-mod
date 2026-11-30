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

import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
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

    // вся модель стоит в одной точке, а куски смещены внутри неё: так она поворачивается целиком
    public static List<DisplayEntity.BlockDisplayEntity> model(ClientWorld world, double x, double y, double z,
                                                               ModelData.Part[] parts, float scale) {
        List<DisplayEntity.BlockDisplayEntity> out = new ArrayList<>();
        for (ModelData.Part p : parts) {
            float unit = scale / 16f;
            out.add(spawn(world, x, y, z, p.block(),
                    new Vector3f((p.x() - p.w() / 2) * unit, p.y() * unit, (p.z() - p.d() / 2) * unit),
                    new Quaternionf(), new Vector3f(p.w() * unit, p.h() * unit, p.d() * unit)));
        }
        return out;
    }

    public static void place(List<DisplayEntity.BlockDisplayEntity> list, double x, double y, double z, float yaw) {
        for (DisplayEntity.BlockDisplayEntity e : list) {
            e.setPosition(x, y, z);
            // поворачиваем по кратчайшему пути, иначе модель крутится на 360
            e.setYaw(e.getYaw() + MathHelper.wrapDegrees(yaw - e.getYaw()));
        }
    }

    // новая поза для всех кусочков модели
    public static void pose(List<DisplayEntity.BlockDisplayEntity> list, ModelData.Part[] parts, int[] groups,
                            int type, ModelPose.State state, float scale) {
        float unit = scale / 16f;
        for (int i = 0; i < parts.length && i < list.size(); i++) {
            ModelData.Part p = parts[i];
            Vector3f corner = new Vector3f(p.x() - p.w() / 2, p.y(), p.z() - p.d() / 2);
            Quaternionf turn = new Quaternionf();
            if (state != null) ModelPose.apply(type, groups[i], state, corner, turn);
            DisplayInvoker display = (DisplayInvoker) list.get(i);
            display.filevisuals$setInterpolationDuration(1);
            display.filevisuals$setStartInterpolation(0);
            display.filevisuals$setTransformation(new AffineTransformation(corner.mul(unit), turn,
                    new Vector3f(p.w() * unit, p.h() * unit, p.d() * unit), new Quaternionf()));
        }
    }

    public static void remove(ClientWorld world, List<DisplayEntity.BlockDisplayEntity> list) {
        for (Entity e : list) world.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
        list.clear();
    }
}
