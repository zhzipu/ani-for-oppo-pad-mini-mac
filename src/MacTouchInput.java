/*
 * Copyright (C) 2026 OpenAni and contributors.
 * SPDX-License-Identifier: AGPL-3.0-only
 */
package me.him188.ani.app.desktop;

import me.him188.ani.app.platform.window.ComposeSceneTouchBridge;
import me.him188.ani.app.platform.window.WindowsPointerData;
import me.him188.ani.app.platform.window.WindowsPointerKind;
import me.him188.ani.app.platform.window.WindowsTouchEvent;
import me.him188.ani.app.platform.window.WindowsTouchEventType;
import me.him188.ani.app.platform.window.WindowsTouchPointer;

import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.EventQueue;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;
import java.util.List;
import java.util.Locale;
import java.util.prefs.Preferences;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/** 将以鼠标左键上报的单点触控交给 Compose 的触摸手势识别器。 */
final class MacTouchInput extends EventQueue {
    private static final String TOUCH = "macTouchInput";
    private final Preferences preferences = Preferences.userNodeForPackage(MacTouchInput.class);
    private boolean enabled = preferences.getBoolean(TOUCH, true);
    private JFrame frame;
    private JCheckBoxMenuItem touch;
    private ComposeSceneTouchBridge bridge;
    private boolean pressed;
    private int startX, startY, edge;
    private boolean navigating;
    private long contact;

    static void install() {
        Toolkit.getDefaultToolkit().getSystemEventQueue().push(new MacTouchInput());
    }

    private void attach(JFrame window) {
        frame = window;
        JMenuBar bar = window.getJMenuBar();
        if (bar == null) bar = new JMenuBar();
        boolean chinese = MacOSLauncher.usesSimplifiedChinese(Locale.getDefault(Locale.Category.DISPLAY));
        JMenu menu = new JMenu(chinese ? "操作" : "Controls");
        touch = new JCheckBoxMenuItem(chinese ? "触控模式" : "Touch Mode", enabled);
        touch.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_T, KeyEvent.META_DOWN_MASK | KeyEvent.SHIFT_DOWN_MASK));
        touch.addActionListener(event -> {
            cancel();
            enabled = touch.isSelected();
            preferences.putBoolean(TOUCH, enabled);
        });
        menu.add(touch);
        bar.add(menu);
        window.setJMenuBar(bar);
    }

    @Override
    protected void dispatchEvent(AWTEvent event) {
        if (event instanceof WindowEvent w) {
            if (w.getID() == WindowEvent.WINDOW_OPENED && frame == null &&
                    w.getWindow() instanceof JFrame f && "Ani".equals(f.getTitle())) {
                attach(f);
            } else if (frame != null && w.getWindow() == frame) {
                if (w.getID() == WindowEvent.WINDOW_LOST_FOCUS) cancel();
                if (w.getID() == WindowEvent.WINDOW_CLOSED) {
                    cancel();
                    if (bridge != null) bridge.close();
                    bridge = null;
                    frame = null;
                }
            }
        } else if (enabled && frame != null && event instanceof MouseEvent mouse) {
            Component source = mouse.getComponent();
            Window owner = source instanceof Window w ? w : SwingUtilities.getWindowAncestor(source);
            if (owner == frame && frame.isShowing()) {
                try {
                    if (handle(mouse)) return;
                } catch (RuntimeException failure) {
                    // Compose 升级导致桥接不可用时，保留原生鼠标输入。
                    System.err.println("Animeko touch input unavailable: " + failure);
                    enabled = false;
                    touch.setSelected(false);
                    cancel();
                }
            }
        }
        super.dispatchEvent(event);
    }

    private void cancel() {
        boolean active = pressed && !navigating;
        pressed = navigating = false;
        if (active) bridge.cancel();
    }

    private boolean handle(MouseEvent e) {
        int id = e.getID();
        // 触摸屏可能在按下前发送一次鼠标移动，导致播放器重新套用鼠标手势。
        if (id == MouseEvent.MOUSE_MOVED && e.getModifiersEx() == 0 && bridge != null) return true;
        if (id == MouseEvent.MOUSE_PRESSED) {
            cancel();
            if (!SwingUtilities.isLeftMouseButton(e) || e.isPopupTrigger() ||
                    e.isControlDown() || e.isMetaDown() || e.isAltDown() || e.isShiftDown()) return false;
            Component content = frame.getContentPane();
            Point origin = content.getLocationOnScreen();
            int x = e.getXOnScreen() - origin.x, y = e.getYOnScreen() - origin.y;
            if (!content.contains(x, y)) return false;
            if (bridge == null) bridge = ComposeSceneTouchBridge.Companion.create(frame);
            if (bridge == null) return false;
            edge = x < 24 ? 1 : x >= content.getWidth() - 24 ? -1 : 0;
            startX = e.getXOnScreen();
            startY = e.getYOnScreen();
            contact++;
            pressed = true;
            send(e, WindowsTouchEventType.PRESS);
            return true;
        }
        if (!pressed) return false;
        boolean release = id == MouseEvent.MOUSE_RELEASED && SwingUtilities.isLeftMouseButton(e);
        if (!release && id != MouseEvent.MOUSE_DRAGGED) {
            return id == MouseEvent.MOUSE_EXITED || id == MouseEvent.MOUSE_ENTERED || id == MouseEvent.MOUSE_MOVED;
        }

        int inward = edge * (e.getXOnScreen() - startX);
        int vertical = Math.abs(e.getYOnScreen() - startY);
        if (edge != 0 && !navigating) {
            if ((vertical >= 8 && vertical >= inward) || inward <= -8) edge = 0;
            else if (inward >= 8 && inward > vertical * 1.5) {
                // 横向返回和播放器进度拖动不能同时提交。
                bridge.cancel();
                navigating = true;
            }
        }
        if (!navigating) send(e, release ? WindowsTouchEventType.RELEASE : WindowsTouchEventType.MOVE);
        if (release) {
            boolean back = navigating && inward >= 68 && inward > vertical * 1.5;
            pressed = navigating = false;
            if (back) dispatchBack(e.getWhen());
        }
        return true;
    }

    private void send(MouseEvent e, WindowsTouchEventType type) {
        // 共用的场景桥接器使用物理像素，AWT 屏幕坐标使用逻辑点。
        var scale = frame.getGraphicsConfiguration().getDefaultTransform();
        int x = (int) Math.round(e.getXOnScreen() * scale.getScaleX());
        int y = (int) Math.round(e.getYOnScreen() * scale.getScaleY());
        boolean down = type != WindowsTouchEventType.RELEASE;
        WindowsPointerKind kind = WindowsPointerKind.TOUCH;
        float pressure = down ? 1f : 0f;
        var data = new WindowsPointerData(contact, 2, down ? 4 : 0, x, y, e.getWhen(), kind, pressure);
        var pointer = new WindowsTouchPointer(contact, x, y, down, kind, pressure, List.of());
        bridge.send(new WindowsTouchEvent(type, data, List.of(pointer)));
    }

    private void dispatchBack(long when) {
        // 复用窗口的 Escape 事件处理，优先关闭浮层和退出全屏。
        Component target = frame.getFocusOwner();
        if (target == null) return;
        for (int id : new int[]{KeyEvent.KEY_PRESSED, KeyEvent.KEY_RELEASED}) {
            target.dispatchEvent(new KeyEvent(target, id, when, 0, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED));
        }
    }
}
