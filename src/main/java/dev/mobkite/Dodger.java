package dev.mobkite;

import java.text.Normalizer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

public class Dodger {
    public static boolean bossOn = true, arrowOn = true;
    static final int MIN_DIST = 8;     // luôn né ít nhất 8 ô
    static final int HOLD_TICKS = 80;  // giữ khoảng cách 4 giây sau mỗi thông báo

    // chỉ nhận thông báo của server, người chơi gõ lại câu này sẽ không kích hoạt
    private static final Pattern WARNING = Pattern.compile(
            "^\\s*SkyDungeon\\s*».*Rời xa boss\\s+(\\d{1,2})\\s*ô",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static int bossTicks = 0, arrowTicks = 0;
    private static double goal = MIN_DIST, ax, az;
    private static Mob boss;
    private static boolean driving = false;
    private static double[] target;
    static final double PANIC = 2;     // mob đang đuổi cách dưới 2 ô thì chạy ngay
    private static int panicTicks = 0, orbitDir = 1;
    private static Mob near;

    public static void onMessage(String raw) {
        if (!bossOn) return;
        String s = Normalizer.normalize(raw.replaceAll("§.", ""), Normalizer.Form.NFC);
        Matcher m = WARNING.matcher(s);
        if (!m.find()) return;
        goal = Math.max(MIN_DIST, Integer.parseInt(m.group(1)) + 1);
        bossTicks = HOLD_TICKS;
        boss = null;
        target = null;
    }

    /** true = đang giành quyền điều khiển, Kiter tạm nghỉ */
    public static boolean tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || !p.isAlive()) {
            bossTicks = 0; arrowTicks = 0; panicTicks = 0; boss = null; near = null;
            release();
            return false;
        }
        boolean bossActive = bossTicks > 0;
        if (bossActive) bossTicks--;

        // ưu tiên cao nhất: mob đang đuổi đứng quá gần
        if ((Kiter.running || bossActive) && Kiter.nearCircle(p)) {
            Mob m = findClose(mc, p);
            if (m != null) { near = m; panicTicks = 10; }
            if (panicTicks > 0) {
                panicTicks--;
                if (near != null && near.isAlive() && flee(mc, p, near)) return true;
            }
        } else panicTicks = 0;

        if (bossActive) {
            if (!Kiter.nearCircle(p)) {
                if (bossTicks == HOLD_TICKS - 1) Kiter.say(mc, "Chưa đặt tâm vòng (phím J) nên không né boss");
            } else {
                if (boss == null || !boss.isAlive() || boss.level() != mc.level) boss = findBoss(mc, p);
                if (boss != null) { dodgeBoss(mc, p); return true; }
                if (bossTicks == HOLD_TICKS - 1) Kiter.say(mc, "Không tìm thấy boss");
            }
        }
        if (arrowOn && findArrow(mc, p)) arrowTicks = 6;
        if (arrowTicks > 0) {
            arrowTicks--;
            if (!Kiter.canStep(mc, p, ax, az)) { ax = -ax; az = -az; }
            if (Kiter.canStep(mc, p, ax, az)) {
                move(p, ax, az, false);
                return true;
            }
        }
        release();
        return false;
    }

    private static void release() {
        if (!driving) return;
        driving = false;
        Kiter.idle();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.setSprinting(false);
    }

    // mob đang đuổi có mép cách mình không quá PANIC ô
    private static Mob findClose(Minecraft mc, LocalPlayer p) {
        Mob best = null;
        double bestGap = PANIC;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof Mob m) || !m.isAlive() || Math.abs(m.getY() - p.getY()) > 2.5) continue;
            boolean pillager = BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).getPath().equals("pillager");
            if (!m.isAggressive() && !pillager && m != boss) continue;
            double gap = Math.hypot(m.getX() - p.getX(), m.getZ() - p.getZ()) - m.getBbWidth() / 2;
            if (gap <= bestGap) { best = m; bestGap = gap; }
        }
        return best;
    }

    // chọn hướng đi được trong vòng tròn mà ra xa mob nhất
    private static boolean flee(Minecraft mc, LocalPlayer p, Mob m) {
        double bx = 0, bz = 0, best = -1;
        for (int deg = 0; deg < 360; deg += 15) {
            double x = Math.cos(Math.toRadians(deg)), z = Math.sin(Math.toRadians(deg));
            if (!Kiter.canStep(mc, p, x, z)) continue;
            double d = Math.hypot(p.getX() + x * 2 - m.getX(), p.getZ() + z * 2 - m.getZ());
            if (d > best) { best = d; bx = x; bz = z; }
        }
        if (best < 0) return false;
        run(p, bx, bz);
        return true;
    }

    // quay mặt theo hướng chạy để chạy nước rút được
    private static void run(LocalPlayer p, double mx, double mz) {
        p.setYRot((float) Math.toDegrees(Math.atan2(-mx, mz)));
        move(p, mx, mz, true);
    }

    // boss = mob có máu tối đa cao nhất quanh đây, bằng nhau thì lấy con gần nhất
    private static Mob findBoss(Minecraft mc, LocalPlayer p) {
        Mob best = null;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof Mob m) || !m.isAlive() || m.distanceTo(p) > 32) continue;
            if (best == null || m.getMaxHealth() > best.getMaxHealth()
                    || (m.getMaxHealth() == best.getMaxHealth() && m.distanceTo(p) < best.distanceTo(p)))
                best = m;
        }
        if (best != null) Kiter.say(mc, "Né boss: " + best.getName().getString());
        return best;
    }

    // đủ xa thì chạy vòng liên tục, chưa đủ xa thì thoát ra trước
    private static void dodgeBoss(Minecraft mc, LocalPlayer p) {
        double px = p.getX(), pz = p.getZ(), bx = boss.getX(), bz = boss.getZ();
        double ring = Math.max(1, Kiter.radius - 1);
        // boss đứng giữa vòng thì có thể không đủ chỗ cho 8 ô, lấy mức xa nhất đạt được
        double need = Math.min(goal, Math.hypot(bx - Kiter.centerX, bz - Kiter.centerZ) + ring - 1);
        if (Math.hypot(px - bx, pz - bz) >= need - 0.5 && Kiter.fromCenter(px, pz) <= Kiter.radius + 0.5) {
            double[] o = Geo.orbit(px, pz, bx, bz, Kiter.centerX, Kiter.centerZ, ring, need - 0.5, orbitDir);
            if (o != null) {
                orbitDir = (int) o[2];
                double len = Math.hypot(o[0] - px, o[1] - pz);
                double[] d = Kiter.steer(mc, p, (o[0] - px) / len, (o[1] - pz) / len);
                if (d != null) { target = null; run(p, d[0], d[1]); return; }
            }
        }
        target = Geo.pick(px, pz, bx, bz, Kiter.centerX, Kiter.centerZ,
                Kiter.radius, goal, target, (x, z) -> walkable(mc, p, x - px, z - pz));
        double tx = target != null ? target[0] : Kiter.centerX;
        double tz = target != null ? target[1] : Kiter.centerZ;
        double len = Math.hypot(tx - px, tz - pz);
        if (len < 0.4) { target = null; orbitDir = -orbitDir; return; }
        double[] d = Kiter.steer(mc, p, (tx - px) / len, (tz - pz) / len);
        if (d != null) run(p, d[0], d[1]);
    }

    private static boolean walkable(Minecraft mc, LocalPlayer p, double mx, double mz) {
        return Kiter.safe(mc, p, mx, mz)
                && mc.level.noCollision(p, p.getBoundingBox().move(mx, 1.05, mz));
    }

    private static void move(LocalPlayer p, double mx, double mz, boolean run) {
        double yaw = Math.toRadians(p.getYRot());
        double f = mx * -Math.sin(yaw) + mz * Math.cos(yaw);
        double l = mx * Math.cos(yaw) + mz * Math.sin(yaw);
        Kiter.idle();
        Kiter.forward = (float) Mth.clamp(f, -1, 1);
        Kiter.left = (float) Mth.clamp(l, -1, 1);
        Kiter.sprint = run;
        Kiter.jump = p.horizontalCollision && p.onGround();
        Kiter.drive = true;
        driving = true;
    }

    // đoán đường bay: mũi tên nào sắp trúng thì bước ngang ra khỏi đường đó
    private static boolean findArrow(Minecraft mc, LocalPlayer p) {
        for (Entity e : mc.level.entitiesForRendering()) {
            String id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
            if (!id.equals("arrow") && !id.equals("spectral_arrow")) continue;
            Vec3 v = e.getDeltaMovement();
            double vv = v.x * v.x + v.z * v.z;
            if (vv < 0.25) continue; // đã cắm xuống đất
            double rx = p.getX() - e.getX(), rz = p.getZ() - e.getZ();
            double t = (rx * v.x + rz * v.z) / vv; // số tick nữa thì tới gần nhất
            if (t <= 0 || t > 15) continue;
            double ox = rx - v.x * t, oz = rz - v.z * t;
            if (ox * ox + oz * oz > 1.44) continue;
            double y = e.getY() + v.y * t - 0.025 * t * t - p.getY();
            if (y < -0.5 || y > 2.3) continue;
            double len = Math.sqrt(vv);
            double side = (-v.z * ox + v.x * oz) >= 0 ? 1 : -1;
            ax = -v.z / len * side;
            az = v.x / len * side;
            return true;
        }
        return false;
    }
}
