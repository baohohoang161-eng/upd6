package dev.mobkite;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Chữ chuyển màu xanh dương sang trắng */
public final class Text {
    public static Component grad(String s) {
        MutableComponent out = Component.empty();
        int n = s.length();
        for (int i = 0; i < n; i++) {
            float t = n < 2 ? 0 : (float) i / (n - 1);
            int r = (int) (0x3D + (0xFF - 0x3D) * t);
            int g = (int) (0x8B + (0xFF - 0x8B) * t);
            int rgb = r << 16 | g << 8 | 0xFF;
            out.append(Component.literal(String.valueOf(s.charAt(i))).withStyle(st -> st.withColor(rgb)));
        }
        return out;
    }
}
