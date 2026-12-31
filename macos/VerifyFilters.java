/*
 * Copyright (C) 2026 OpenAni and contributors.
 * SPDX-License-Identifier: AGPL-3.0-only
 */
import java.lang.reflect.Proxy;
import java.util.List;
import kotlin.coroutines.EmptyCoroutineContext;
import kotlinx.coroutines.BuildersKt;
import me.him188.ani.app.data.models.preference.HlsAdFilteringMode;
import me.him188.ani.app.data.models.preference.VideoScaffoldConfig;
import me.him188.ani.app.data.network.SubjectService;
import me.him188.ani.app.domain.episode.GetSubjectRecommendationUseCaseImpl;
import me.him188.ani.app.domain.episode.SubjectRecommendation;
import me.him188.ani.app.domain.media.hls.HlsManifestFilter;
import me.him188.ani.app.domain.media.hls.HlsManifestFilterResult;
import me.him188.ani.client.models.AniSubjectRecommendation;

final class VerifyFilters {
    static String segments(String name, int count, int duration) {
        var s = new StringBuilder();
        for (int i = 0; i < count; i++) {
            s.append("#EXTINF:").append(duration).append(".0,\n").append(name).append(i).append(".ts\n");
        }
        return s.toString();
    }

    public static void main(String[] args) throws Exception {
        var config = new VideoScaffoldConfig();
        if (config.getEffectiveHlsAdFilteringMode() != HlsAdFilteringMode.ALL) throw new AssertionError("HLS");
        var items = List.of(
                new AniSubjectRecommendation("show", "", "", "", "", 123L, null),
                new AniSubjectRecommendation("external", "", "", "", "", 123L, "https://example.org/"),
                new AniSubjectRecommendation("invalid", "", "", "", "", null, null));
        var service = (SubjectService) Proxy.newProxyInstance(SubjectService.class.getClassLoader(),
                new Class<?>[]{SubjectService.class}, (proxy, method, argv) -> items);
        var result = BuildersKt.<List<SubjectRecommendation>>runBlocking(EmptyCoroutineContext.INSTANCE,
                (scope, continuation) -> new GetSubjectRecommendationUseCaseImpl(service).invoke(1, continuation));
        if (result.size() != 1 || !result.getFirst().getName().equals("show")) throw new AssertionError("cards");

        String playlist = "#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-TARGETDURATION:6\n"
                + segments("first", 30, 3) + "#EXT-X-DISCONTINUITY\n" + segments("spot", 3, 6)
                + "#EXT-X-DISCONTINUITY\n" + segments("last", 30, 3) + "#EXT-X-ENDLIST\n";
        var filter = HlsManifestFilter.INSTANCE;
        var analysis = filter.analyze(playlist, "https://example.org/test.m3u8");
        var filtered = BuildersKt.<HlsManifestFilterResult>runBlocking(EmptyCoroutineContext.INSTANCE,
                (scope, c) -> filter.filter(analysis, (targets, k) -> List.of(1400L, 1466L, 91400L), c));
        if (filtered.getContent().contains("spot") || filtered.getContent().lines().filter(l -> l.endsWith(".ts")).count() != 60)
            throw new AssertionError(filtered.getReason());
        System.out.println("HLS ALL, 60/60 main segments retained, 3/3 ad segments removed, recommendations OK");
    }
}
