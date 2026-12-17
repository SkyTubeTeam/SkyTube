/*
 * SkyTube
 * Copyright (C) 2026  SkyTube contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation (version 3 of the License).
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package free.rm.skytube.businessobjects;

import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import free.rm.skytube.R;

/**
 * The YouTube kiosk feeds which can be displayed in the Trending tab.
 *
 * <p>The {@link #getKioskId() kiosk id} is passed to
 * {@code StreamingService.getKioskList().getExtractorById(...)} and therefore has to match the
 * ids registered by the NewPipe extractor.  A {@code null} kiosk id means the source follows the
 * extractor's default kiosk ({@code KioskList.getDefaultKioskExtractor()}) instead of a fixed
 * kiosk.</p>
 */
public enum TrendingSource {
    /** Follows the extractor's default kiosk (currently the trending feed). */
    TRENDING(null, R.string.trending_source_trending),
    PODCASTS("trending_podcasts_episodes", R.string.trending_source_podcasts),
    GAMING("trending_gaming", R.string.trending_source_gaming),
    MOVIES_AND_SHOWS("trending_movies_and_shows", R.string.trending_source_movies_and_shows),
    MUSIC("trending_music", R.string.trending_source_music);

    @Nullable
    private final String kioskId;
    private final int nameResId;

    TrendingSource(@Nullable String kioskId, @StringRes int nameResId) {
        this.kioskId = kioskId;
        this.nameResId = nameResId;
    }

    /**
     * @return The id of the kiosk in the NewPipe extractor, or {@code null} when this source
     * follows the extractor's default kiosk.
     */
    @Nullable
    public String getKioskId() {
        return kioskId;
    }

    @StringRes
    public int getNameResId() {
        return nameResId;
    }

    @Nullable
    public static TrendingSource fromName(@Nullable String name) {
        if (name != null) {
            for (TrendingSource source : values()) {
                if (source.name().equals(name)) {
                    return source;
                }
            }
        }
        return null;
    }
}
