package ave.visuals;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import java.util.ArrayDeque;

public class AveVisuals implements ClientModInitializer {
    private static final int[] COLORS = {0xFF9B4DFF, 0xFFFF4D4D, 0xFF3D8BFF, 0xFF2FBF71, 0xFFFF9F1C};
    private static final String[] COLOR_NAMES = {"Binafsha", "Qizil", "Ko'k", "Yashil", "To'q sariq"};
    private final Properties cfg = new Properties();
    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("avevisuals.properties");
    private static final int BG = 0x90000000, WHITE = 0xFFFFFFFF;
    private final ArrayDeque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();
    private boolean wasLeft, wasRight;
    private LivingEntity target;
    private long seen;

    @Override
    public void onInitializeClient() {
        try (var in = Files.newInputStream(file)) {
            cfg.load(in);
        } catch (IOException ignored) {
        }
        KeyMapping menu = KeyBindingHelper.registerKeyBinding(new KeyMapping("AVE Visuals menu",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("avevisuals", "main"))));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menu.consumeClick()) {
                if (mc.screen == null) mc.setScreen(new Menu());
            }
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("avevisuals", "hud"), this::render);
    }

    private void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        long now = System.currentTimeMillis();
        var o = mc.options;

        boolean l = o.keyAttack.isDown(), r = o.keyUse.isDown();
        if (l && !wasLeft) left.add(now);
        if (r && !wasRight) right.add(now);
        wasLeft = l;
        wasRight = r;
        while (!left.isEmpty() && now - left.peek() > 1000) left.poll();
        while (!right.isEmpty() && now - right.peek() > 1000) right.poll();

        int color = color();
        int kx = on("keysRight") ? g.guiWidth() - 74 : 0;

        if (on("info")) {
        g.fill(5, 5, 90, 19, BG);
        g.fill(5, 5, 7, 19, color);
        g.drawString(mc.font, "AVE | " + mc.getFps() + " FPS", 11, 8, WHITE);
        }

        if (on("keys")) {
        g.pose().pushMatrix();
        g.pose().translate(kx, 0);

        key(g, mc, "W", 27, 24, 20, o.keyUp.isDown());
        key(g, mc, "A", 5, 46, 20, o.keyLeft.isDown());
        key(g, mc, "S", 27, 46, 20, o.keyDown.isDown());
        key(g, mc, "D", 49, 46, 20, o.keyRight.isDown());
        key(g, mc, "LMB " + left.size(), 5, 68, 31, l);
        key(g, mc, "RMB " + right.size(), 38, 68, 31, r);
        key(g, mc, "SPACE", 5, 90, 64, o.keyJump.isDown());
        g.pose().popMatrix();
        }

        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        if (on("cross")) {
        g.fill(cx - 7, cy, cx - 3, cy + 1, color);
        g.fill(cx + 4, cy, cx + 8, cy + 1, color);
        g.fill(cx, cy - 7, cx + 1, cy - 3, color);
        g.fill(cx, cy + 4, cx + 1, cy + 8, color);
        }
        if (!on("target")) return;

        if (mc.crosshairPickEntity instanceof LivingEntity e && !e.isInvisible()) {
            target = e;
            seen = now;
        }
        if (target == null || now - seen > 2000 || target.isRemoved() || target.isInvisible()) return;
        int x = cx + 20, y = cy + 20;
        float hp = target.getHealth();
        float part = Math.max(0, Math.min(1, hp / target.getMaxHealth()));
        g.fill(x, y, x + 120, y + 36, BG);
        g.fill(x, y, x + 2, y + 36, color);
        g.drawString(mc.font, target.getName().getString(), x + 7, y + 5, WHITE);
        g.drawString(mc.font, String.format("%.1f HP", hp), x + 7, y + 17, WHITE);
        g.fill(x + 7, y + 29, x + 113, y + 32, 0xFF333333);
        g.fill(x + 7, y + 29, x + 7 + (int) (106 * part), y + 32, color);
    }

    private void key(GuiGraphics g, Minecraft mc, String text, int x, int y, int w, boolean down) {
        g.fill(x, y, x + w, y + 20, down ? color() : BG);
        g.pose().pushMatrix();
        float s = Math.min(1f, (w - 2f) / mc.font.width(text));
        g.pose().translate(x + (w - mc.font.width(text) * s) / 2f, y + 6);
        g.pose().scale(s, s);
        g.drawString(mc.font, text, 0, 0, WHITE);
        g.pose().popMatrix();
    }

    private boolean on(String k) {
        return Boolean.parseBoolean(cfg.getProperty(k, k.equals("keysRight") ? "false" : "true"));
    }

    private int color() {
        try {
            return COLORS[Math.floorMod(Integer.parseInt(cfg.getProperty("color", "0")), COLORS.length)];
        } catch (NumberFormatException e) {
            return COLORS[0];
        }
    }

    private int colorIndex() {
        for (int i = 0; i < COLORS.length; i++) if (COLORS[i] == color()) return i;
        return 0;
    }

    private void save() {
        try (var out = Files.newOutputStream(file)) {
            cfg.store(out, "AVE Visuals");
        } catch (IOException e) {
            System.err.println("AVE Visuals: " + e);
        }
    }

    private class Menu extends Screen {
        Menu() {
            super(Component.literal("AVE Visuals"));
        }

        @Override
        protected void init() {
            toggle(0, "info", "FPS belgisi");
            toggle(1, "keys", "Tugmalar va CPS");
            toggle(2, "keysRight", "Tugmalar o'ngda");
            toggle(3, "cross", "Crosshair bezagi");
            toggle(4, "target", "Target HUD");
            add(5, "Rang: " + COLOR_NAMES[colorIndex()], () -> {
                cfg.setProperty("color", String.valueOf((colorIndex() + 1) % COLORS.length));
                save();
                rebuildWidgets();
            });
            add(6, "Tayyor", this::onClose);
        }

        private void toggle(int row, String key, String name) {
            add(row, name + ": " + (on(key) ? "HA" : "YO'Q"), () -> {
                cfg.setProperty(key, String.valueOf(!on(key)));
                save();
                rebuildWidgets();
            });
        }

        private void add(int row, String text, Runnable action) {
            addRenderableWidget(Button.builder(Component.literal(text), b -> action.run())
                    .bounds(width / 2 - 80, height / 2 - 84 + row * 24, 160, 20).build());
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
