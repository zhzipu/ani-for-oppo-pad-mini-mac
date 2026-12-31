/*
 * Copyright (C) 2026 OpenAni and contributors.
 * SPDX-License-Identifier: AGPL-3.0-only
 */
package me.him188.ani.app.desktop;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public final class MacOSLauncher {
    private MacOSLauncher() {}

    // AWT resolves its application menu once, during toolkit initialization.
    public static void main(String[] args) {
        String resources = System.getProperty("compose.application.resources.dir");
        if (resources != null && usesSimplifiedChinese(Locale.getDefault(Locale.Category.DISPLAY))) {
            Path menu = Path.of(resources, "AnimekoMenu-zh-Hans.nib");
            if (Files.isRegularFile(menu)) {
                System.setProperty("apple.awt.application.nib", menu.toAbsolutePath().toString());
            }
        }
        System.setProperty("apple.laf.useScreenMenuBar", "true");
        MacTouchInput.install();
        AniDesktop.main(args);
    }

    static boolean usesSimplifiedChinese(Locale locale) {
        if (!locale.getLanguage().equals("zh")) return false;
        if (!locale.getScript().isEmpty()) return locale.getScript().equals("Hans");
        return switch (locale.getCountry()) {
            case "TW", "HK", "MO" -> false;
            default -> true;
        };
    }
}
