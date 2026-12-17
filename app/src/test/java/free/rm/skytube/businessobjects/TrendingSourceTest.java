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

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TrendingSourceTest {

    @Test
    void kioskIdsAreUniqueAndNonEmpty() {
        Set<String> kioskIds = new HashSet<>();
        for (TrendingSource source : TrendingSource.values()) {
            if (source.getKioskId() == null) {
                // A null kiosk id means the source follows the extractor's default kiosk.
                assertSame(TrendingSource.TRENDING, source);
                continue;
            }
            assertTrue(kioskIds.add(source.getKioskId()));
            assertFalse(source.getKioskId().isEmpty());
        }
    }

    @Test
    void fromNameResolvesEverySource() {
        for (TrendingSource source : TrendingSource.values()) {
            assertSame(source, TrendingSource.fromName(source.name()));
        }
    }

    @Test
    void unknownOrMissingNameReturnsNull() {
        assertNull(TrendingSource.fromName(null));
        assertNull(TrendingSource.fromName("no_such_source"));
    }
}
