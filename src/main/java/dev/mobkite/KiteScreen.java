package dev.mobkite;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class KiteScreen extends Screen {
    private static final String[] LABELS = {"Tâm X", "Tâm Z", "Bán kính", "Khoảng cách giữ", "Speed (0=auto)"};
    private final EditBox[] boxes = new EditBox[5];

    public KiteScreen() { super(Text.grad("AnnaAntiMobs")); }

    @Override
    protected void init() {
        int x = width / 2, y = 30;
        addRenderableWidget(Button.builder(mobName(), b -> {
            Kiter.mobIndex = (Kiter.mobIndex + 1) % Kiter.MOBS.length;
            b.setMessage(mobName());
        }).bounds(x - 100, y, 200, 20).build());

        String[] values = {
            Kiter.centerSet ? fmt(Kiter.centerX) : "", Kiter.centerSet ? fmt(Kiter.centerZ) : "",
            fmt(Kiter.radius), fmt(Kiter.keep), fmt(Kiter.speed)};
        for (int i = 0; i < 5; i++) {
            boxes[i] = new EditBox(font, x + 10, y + 26 + i * 22, 90, 18, Component.literal(LABELS[i]));
            boxes[i].setValue(values[i]);
            boxes[i].setTextColor(0xFFAFD4FF);
            addRenderableWidget(boxes[i]);
        }
        addRenderableWidget(Button.builder(Text.grad("Lấy vị trí đứng làm tâm"), b -> {
            MobKite.setCenter(minecraft);
            boxes[0].setValue(fmt(Kiter.centerX));
            boxes[1].setValue(fmt(Kiter.centerZ));
        }).bounds(x - 100, y + 140, 200, 20).build());

        addRenderableWidget(Button.builder(Text.grad(Kiter.running ? "Dừng né" : "Bắt đầu né"), b -> {
            save();
            minecraft.setScreen(null);
            Kiter.toggle(minecraft);
        }).bounds(x - 100, y + 164, 200, 20).build());

        addRenderableWidget(Button.builder(onOff("Boss", Dodger.bossOn), b -> {
            Dodger.bossOn = !Dodger.bossOn;
            b.setMessage(onOff("Boss", Dodger.bossOn));
        }).bounds(x - 100, y + 188, 64, 20).build());
        addRenderableWidget(Button.builder(onOff("Tên", Dodger.arrowOn), b -> {
            Dodger.arrowOn = !Dodger.arrowOn;
            b.setMessage(onOff("Tên", Dodger.arrowOn));
        }).bounds(x - 32, y + 188, 64, 20).build());
        addRenderableWidget(Button.builder(onOff("Vòng", CircleView.on), b -> {
            CircleView.on = !CircleView.on;
            b.setMessage(onOff("Vòng", CircleView.on));
        }).bounds(x + 36, y + 188, 64, 20).build());
    }

    private static Component onOff(String name, boolean on) {
        return Text.grad(name + (on ? ": BẬT" : ": TẮT"));
    }

    private Component mobName() { return Text.grad("Mob cần né: " + Kiter.MOBS[Kiter.mobIndex][1]); }

    private static String fmt(double d) { return String.valueOf(Math.round(d * 10) / 10.0); }

    private static Double num(EditBox b) {
        try {
            double d = Double.parseDouble(b.getValue().trim().replace(',', '.'));
            return Double.isFinite(d) ? d : null;
        } catch (NumberFormatException e) { return null; }
    }

    private void save() {
        Double x = num(boxes[0]), z = num(boxes[1]), r = num(boxes[2]), k = num(boxes[3]), s = num(boxes[4]);
        if (x != null && z != null) { Kiter.centerX = x; Kiter.centerZ = z; Kiter.centerSet = true; }
        if (r != null) Kiter.radius = Math.max(3, Math.min(30, r));
        if (k != null) Kiter.keep = Math.max(3, Math.min(20, k));
        if (s != null) Kiter.speed = Math.max(0, Math.min(Kiter.MAX, s));
    }

    @Override
    public void onClose() { save(); super.onClose(); }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        g.drawString(font, title, width / 2 - font.width(title) / 2, 14, 0xFFFFFFFF);
        for (int i = 0; i < 5; i++)
            g.drawString(font, Text.grad(LABELS[i]), width / 2 - 100, 61 + i * 22, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
