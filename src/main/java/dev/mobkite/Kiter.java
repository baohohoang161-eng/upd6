package dev.mobkite;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

public class Kiter {
    // id, tên hiển thị, tốc độ đuổi ước tính (block/giây)
    public static final String[][] MOBS = {
        {"minecraft:iron_golem", "Iron Golem", "2.7"},
        {"minecraft:zombified_piglin", "Zombified Piglin", "3.4"},
        {"minecraft:wither_skeleton", "Wither Skeleton", "3.9"},
        {"minecraft:zombie", "Zombie", "2.3"},
        {"minecraft:husk", "Husk", "2.3"},
        {"minecraft:skeleton", "Skeleton", "2.7"},
        {"minecraft:pillager", "Pillager", "5.3"},
        {"minecraft:vindicator", "Vindicator", "5.3"},
    };
    static final double WALK = 4.317, MAX = 10;
    private static final Identifier BOOST = Identifier.fromNamespaceAndPath("mobkite", "boost");

    public static int mobIndex = 0;
    public static double centerX, centerZ, radius = 8, keep = 6, speed = 0; // speed 0 = tự động
    public static boolean centerSet = false;

    public static boolean running = false, jump = false, sprint = false, drive = false;
    public static float forward = 0, left = 0;
    private static int dir = 1;
    private static boolean returning = false;

    static double fromCenter(double x, double z) { return Math.hypot(x - centerX, z - centerZ); }

    // ở quá xa tâm (đã sang phòng khác) thì không tự đi về
    static boolean nearCircle(LocalPlayer p) {
        return centerSet && fromCenter(p.getX(), p.getZ()) <= radius + 12;
    }

    // đi được theo hướng này và không ra khỏi vòng (đang ở ngoài thì phải tiến vào gần hơn)
    static boolean canStep(Minecraft mc, LocalPlayer p, double mx, double mz) {
        if (centerSet) {
            double now = fromCenter(p.getX(), p.getZ());
            double next = fromCenter(p.getX() + mx, p.getZ() + mz);
            if (next > radius && next >= now) return false;
        }
        return clearWay(mc, p, mx, mz);
    }

    private static boolean clearWay(Minecraft mc, LocalPlayer p, double mx, double mz) {
        for (double d = 0.5; d <= 1.0; d += 0.5) {
            if (!safe(mc, p, mx * d, mz * d)) return false;
            if (!mc.level.noCollision(p, p.getBoundingBox().move(mx * d, 1.05, mz * d))) return false;
        }
        return true;
    }

    // hướng muốn đi bị chặn thì lệch dần sang hai bên
    static double[] steer(Minecraft mc, LocalPlayer p, double mx, double mz) {
        double base = Math.atan2(mz, mx);
        boolean outside = centerSet && fromCenter(p.getX(), p.getZ()) > radius;
        for (int pass = 0; pass < (outside ? 2 : 1); pass++) {
            for (int deg : new int[]{0, 30, -30, 60, -60, 90, -90, 120, -120, 150, -150}) {
                double a = base + Math.toRadians(deg), x = Math.cos(a), z = Math.sin(a);
                if (pass == 0 ? canStep(mc, p, x, z) : clearWay(mc, p, x, z)) return new double[]{x, z};
            }
        }
        return null;
    }

    private static void walkToCenter(Minecraft mc, LocalPlayer p) {
        double r = Math.max(0.1, fromCenter(p.getX(), p.getZ()));
        double[] d = steer(mc, p, (centerX - p.getX()) / r, (centerZ - p.getZ()) / r);
        idle();
        if (d == null) return;
        double yaw = Math.toRadians(p.getYRot());
        forward = (float) Mth.clamp(d[0] * -Math.sin(yaw) + d[1] * Math.cos(yaw), -1, 1);
        left = (float) Mth.clamp(d[0] * Math.cos(yaw) + d[1] * Math.sin(yaw), -1, 1);
        jump = p.horizontalCollision && p.onGround();
    }

    public static void toggle(Minecraft mc) {
        if (running) { stop(mc, "Đã dừng né"); return; }
        if (!centerSet) { say(mc, "Chưa đặt tâm vòng tròn"); return; }
        running = true;
        say(mc, "Bắt đầu né " + MOBS[mobIndex][1]);
    }

    public static void stop(Minecraft mc, String why) {
        running = false;
        idle();
        say(mc, why);
    }

    public static void say(Minecraft mc, String s) {
        if (mc.player != null) mc.player.displayClientMessage(Text.grad("[AnnaAntiMobs] " + s), true);
    }

    static void idle() { forward = 0; left = 0; jump = false; sprint = false; drive = false; boost(0); }

    // tăng tốc trên WALK: chỉ dùng trong chơi đơn
    private static void boost(double extra) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        AttributeInstance a = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (a == null) return;
        if (extra <= 0) a.removeModifier(BOOST);
        else a.addOrUpdateTransientModifier(new AttributeModifier(
                BOOST, extra, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    private static Mob findThreat(Minecraft mc, LocalPlayer p) {
        Mob best = null;
        double bestD = 24;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof Mob m) || !m.isAlive()) continue;
            // pillager không luôn bật cờ hung hăng nên chỉ xét hướng đầu
            if (!m.isAggressive() && !MOBS[mobIndex][0].equals("minecraft:pillager")) continue;
            if (!BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).toString().equals(MOBS[mobIndex][0])) continue;
            double d = m.distanceTo(p);
            // client không biết chắc mob đang target ai: đoán qua hướng đầu
            float toMe = yawTo(m.position(), p.position());
            if (d > 5 && Math.abs(Mth.wrapDegrees(m.getYHeadRot() - toMe)) > 45) continue;
            if (d < bestD) { best = m; bestD = d; }
        }
        return best;
    }

    private static float yawTo(Vec3 from, Vec3 to) {
        return (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
    }

    public static void tick(Minecraft mc) {
        if (!running) return;
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || !p.isAlive()) { running = false; idle(); return; }

        // ra khỏi vòng thì đi về, không cần đợi có mob
        double out = fromCenter(p.getX(), p.getZ());
        if (!nearCircle(p)) { returning = false; idle(); say(mc, "Quá xa vòng tròn, hãy đặt lại tâm (J)"); return; }
        if (out > radius + 0.75) returning = true;
        else if (out < radius - 1) returning = false;
        if (returning) { walkToCenter(mc, p); return; }

        Mob mob = findThreat(mc, p);
        if (mob == null) { idle(); return; }
        double dist = mob.distanceTo(p);

        float face = yawTo(p.position(), mob.position());
        p.setYRot(p.getYRot() + Mth.wrapDegrees(face - p.getYRot()) * 0.5f);
        p.setXRot(10);

        if (dist > keep + 1) { idle(); return; }

        double rx = p.getX() - centerX, rz = p.getZ() - centerZ;
        double r = Math.max(0.1, Math.sqrt(rx * rx + rz * rz));
        double ux = rx / r, uz = rz / r;

        // chọn chiều vòng ra xa mob, chỉ đổi khi chênh lệch rõ
        double side = -uz * (mob.getX() - p.getX()) + ux * (mob.getZ() - p.getZ());
        if (side * dir > 1.5) dir = -dir;

        double fix = Mth.clamp((radius - 0.5 - r) / 2.0, -1, 1);
        double mx = -uz * dir + ux * fix, mz = ux * dir + uz * fix;
        double len = Math.sqrt(mx * mx + mz * mz);
        mx /= len; mz /= len;

        double look = Math.max(1, (speed > 0 ? speed : WALK) * 0.3);
        if (!safe(mc, p, mx, mz) || !safe(mc, p, mx * look, mz * look)) {
            dir = -dir;
            walkToCenter(mc, p);
            return;
        }

        double target = speed > 0 ? speed : Double.parseDouble(MOBS[mobIndex][2]);
        if (dist < keep - 1.5) target = Math.max(target, WALK); // mob áp sát thì đi nhanh
        double limit = mc.hasSingleplayerServer() ? MAX : WALK;
        target = Math.min(target, limit);

        double yaw = Math.toRadians(p.getYRot());
        double f = mx * -Math.sin(yaw) + mz * Math.cos(yaw);
        double l = mx * Math.cos(yaw) + mz * Math.sin(yaw);
        // game nhân thêm hệ số cho hướng chéo, nên phải bù lại
        double square = 1.0 / Math.max(Math.abs(f), Math.abs(l));
        double mag = Math.min(1.0, target / WALK / square);
        boost(target / WALK - 1);
        forward = (float) (f * mag);
        left = (float) (l * mag);
        jump = p.horizontalCollision && p.onGround();
    }

    // không bước vào dung nham, nước hoặc hố sâu quá 3 block
    static boolean safe(Minecraft mc, LocalPlayer p, double mx, double mz) {
        BlockPos ahead = BlockPos.containing(p.getX() + mx, p.getY() + 0.1, p.getZ() + mz);
        for (int i = 0; i <= 3; i++) {
            BlockPos pos = ahead.below(i);
            if (!mc.level.getFluidState(pos).isEmpty()) return false;
            if (!mc.level.getBlockState(pos).getCollisionShape(mc.level, pos).isEmpty()) return true;
        }
        return false;
    }
}
