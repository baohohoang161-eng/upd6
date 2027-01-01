package dev.mobkite;

/** Tính điểm né trong vòng tròn (toán thuần, không dùng lớp Minecraft) */
public final class Geo {
    public interface Walkable { boolean test(double x, double z); }

    // khoảng cách ngắn nhất từ (cx,cz) tới đoạn A-B
    static double segDist(double ax, double az, double bx, double bz, double cx, double cz) {
        double dx = bx - ax, dz = bz - az, len = dx * dx + dz * dz;
        double t = len < 1e-9 ? 0 : Math.max(0, Math.min(1, ((cx - ax) * dx + (cz - az) * dz) / len));
        return Math.hypot(ax + dx * t - cx, az + dz * t - cz);
    }

    static boolean path(double px, double pz, double x, double z, Walkable w) {
        double len = Math.hypot(x - px, z - pz);
        for (int i = 1, n = (int) Math.ceil(len / 0.5); i <= n; i++)
            if (!w.test(px + (x - px) * i / n, pz + (z - pz) * i / n)) return false;
        return true;
    }

    // càng nhỏ càng tốt: đủ xa boss trước, rồi tới đường ngắn và không cắt ngang boss
    static double score(double px, double pz, double x, double z, double bx, double bz, double goal) {
        double far = Math.hypot(x - bx, z - bz);
        double near = Math.min(3, Math.hypot(px - bx, pz - bz) - 0.3);
        double cost = Math.hypot(x - px, z - pz);
        if (segDist(px, pz, x, z, bx, bz) < near) cost += 40;
        if (far < goal) cost += 1000 + (goal - far) * 100;
        return cost;
    }

    /** Điểm kế tiếp {x, z, chiều} khi chạy vòng, đổi chiều nếu phía trước gần boss */
    public static double[] orbit(double px, double pz, double bx, double bz, double cx, double cz,
                                 double ring, double need, int dir) {
        double now = Math.atan2(pz - cz, px - cx);
        for (int d : new int[]{dir, -dir}) {
            double a = now + d * Math.toRadians(25), b = now + d * Math.toRadians(50);
            double x = cx + Math.cos(a) * ring, z = cz + Math.sin(a) * ring;
            if (Math.hypot(x - bx, z - bz) >= need
                    && Math.hypot(cx + Math.cos(b) * ring - bx, cz + Math.sin(b) * ring - bz) >= need)
                return new double[]{x, z, d};
        }
        return null;
    }

    /** Trả về {x, z} nằm trong vòng tròn, hoặc null nếu không đi tới đâu được */
    public static double[] pick(double px, double pz, double bx, double bz, double cx, double cz,
                                double radius, double goal, double[] old, Walkable w) {
        double max = radius - 0.7, bestScore = Double.MAX_VALUE;
        double[] best = null;
        // giữ điểm cũ nếu vẫn đủ xa, để không đổi hướng liên tục
        if (old != null && Math.hypot(old[0] - bx, old[1] - bz) >= goal
                && Math.hypot(old[0] - cx, old[1] - cz) <= max && path(px, pz, old[0], old[1], w))
            return old;
        for (double r = max; r > 0; r -= 1) {
            for (int deg = 0; deg < 360; deg += 10) {
                double a = Math.toRadians(deg), x = cx + Math.cos(a) * r, z = cz + Math.sin(a) * r;
                double s = score(px, pz, x, z, bx, bz, goal);
                if (s < bestScore && path(px, pz, x, z, w)) { bestScore = s; best = new double[]{x, z}; }
            }
        }
        return best;
    }
}
