package dev.mobkite;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Vẽ vòng tròn bằng hạt bụi màu, chỉ mình bạn thấy */
public class CircleView {
    public static boolean on = true;
    private static int timer = 0;

    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (!on || !Kiter.centerSet || p == null || mc.level == null || ++timer % 5 != 0) return;
        if (Math.hypot(p.getX() - Kiter.centerX, p.getZ() - Kiter.centerZ) > Kiter.radius + 32) return;
        int n = (int) (Kiter.radius * 12);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            dot(mc, p, Kiter.centerX + Math.cos(a) * Kiter.radius,
                    Kiter.centerZ + Math.sin(a) * Kiter.radius, 0x1E6BFF);
        }
        dot(mc, p, Kiter.centerX, Kiter.centerZ, 0xFF3333); // tâm
    }

    private static void dot(Minecraft mc, LocalPlayer p, double x, double z, int color) {
        double y = p.getY() + 0.15;
        // bám theo mặt đất gần độ cao của người chơi
        BlockPos top = BlockPos.containing(x, p.getY() + 1.5, z);
        for (int i = 0; i <= 5; i++) {
            BlockPos pos = top.below(i);
            VoxelShape s = mc.level.getBlockState(pos).getCollisionShape(mc.level, pos);
            if (!s.isEmpty()) { y = pos.getY() + s.bounds().maxY + 0.15; break; }
        }
        mc.level.addParticle(new DustParticleOptions(color, 1.0f), true, true, x, y, z, 0, 0, 0);
    }
}
