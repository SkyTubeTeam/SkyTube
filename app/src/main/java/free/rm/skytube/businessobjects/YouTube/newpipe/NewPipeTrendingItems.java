/*
 * SkyTube
 * Copyright (C) 2020  Zsombor Gegesy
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

package free.rm.skytube.businessobjects.YouTube.newpipe;

import free.rm.skytube.app.SkyTubeApp;
import free.rm.skytube.businessobjects.TrendingSource;
import free.rm.skytube.businessobjects.YouTube.NewPipeVideos;

/**
 * Fetches the videos of the trending data source selected in the Trending tab's filter panel.
 */
public class NewPipeTrendingItems extends NewPipeVideos {

    @Override
    protected VideoPager createNewPager() throws NewPipeException {
        final TrendingSource source = SkyTubeApp.getSettings().getTrendingSource();
        final String kioskId = source.getKioskId();
        if (kioskId == null) {
            // The source follows the extractor's default kiosk.
            return NewPipeService.get().getDefaultKiosk();
        }
        return NewPipeService.get().getKiosk(kioskId);
    }
}
