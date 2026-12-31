/*
 * Copyright (C) 2026 OpenAni and contributors.
 * SPDX-License-Identifier: AGPL-3.0-only
 */
package me.him188.ani.app.data.network;

import me.him188.ani.client.models.AniSubjectRecommendation;
import java.util.ArrayList;

public final class LocalRecommendations {
    private LocalRecommendations() {}

    public static Iterable<AniSubjectRecommendation> subjects(Iterable<AniSubjectRecommendation> items) {
        var result = new ArrayList<AniSubjectRecommendation>();
        for (var item : items) {
            Long id = item.getSubjectId();
            if (id != null && id > 0 && id <= Integer.MAX_VALUE && item.getUri() == null) {
                result.add(item);
            }
        }
        return result;
    }
}
