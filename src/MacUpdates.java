// SPDX-License-Identifier: AGPL-3.0-only
package me.him188.ani.app.desktop;

import kotlinx.serialization.json.Json;
import kotlinx.serialization.json.JsonArray;
import kotlinx.serialization.json.JsonObject;
import kotlinx.serialization.json.JsonNull;
import kotlinx.serialization.json.JsonPrimitive;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import kotlin.coroutines.Continuation;
import kotlinx.coroutines.BuildersKt;
import kotlinx.coroutines.Dispatchers;
import me.him188.ani.app.ui.update.Changelog;
import me.him188.ani.app.ui.update.NewVersion;

public final class MacUpdates {
    private static final String REPO = "zhzipu/ani-for-oppo-pad-mini-mac";
    public static final String API = "https://api.github.com/repos/" + REPO + "/releases";
    private static final String DOWNLOAD = "https://github.com/" + REPO + "/releases/download/";

    private MacUpdates() {}

    // The desktop installer prepares ZIP archives. Only offer builds with a compatible asset.
    public static NewVersion select(String json, String current) {
        var best = Runtime.Version.parse(current.replaceFirst("([.]0)+$", ""));
        NewVersion result = null;
        for (var item : (JsonArray) Json.Default.parseToJsonElement(json)) {
            var release = (JsonObject) item;
            if (!"false".equals(text(release, "draft")) || !"false".equals(text(release, "prerelease"))) continue;
            String tag = text(release, "tag_name");
            if (!tag.matches("v?[0-9]+[.][0-9]+[.][0-9]+")) continue;
            String name = tag.replaceFirst("^v", "");
            var value = Runtime.Version.parse(name.replaceFirst("([.]0)+$", ""));
            if (value.compareTo(best) <= 0) continue;
            for (var file : (JsonArray) release.get("assets")) {
                String url = text((JsonObject) file, "browser_download_url");
                String filename = url.substring(url.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
                if (!url.startsWith(DOWNLOAD + tag + "/") || !filename.endsWith(".zip")
                        || !(filename.contains("arm64") || filename.contains("aarch64"))) continue;
                String date = text(release, "published_at");
                result = new NewVersion(name, List.of(new Changelog(name, date, text(release,"body"))),
                        List.of(url), date);
                best = value;
                break;
            }
        }
        return result;
    }

    private static String text(JsonObject o, String key) {
        var value = o.get(key);
        return value instanceof JsonPrimitive p && !(p instanceof JsonNull) ? p.getContent() : "";
    }

    public static Object check(String current, Continuation<? super NewVersion> continuation) {
        return BuildersKt.withContext(Dispatchers.getIO(), (scope, state) -> {
            try {
                var connection = (HttpURLConnection) URI.create(API).toURL().openConnection();
                connection.setRequestProperty("Accept", "application/vnd.github+json");
                connection.setRequestProperty("User-Agent", "Ani-Mac/" + current);
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(15000);
                try (var stream = connection.getInputStream()) {
                    return select(new String(stream.readAllBytes(), StandardCharsets.UTF_8), current);
                } finally {
                    connection.disconnect();
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }, continuation);
    }
}
