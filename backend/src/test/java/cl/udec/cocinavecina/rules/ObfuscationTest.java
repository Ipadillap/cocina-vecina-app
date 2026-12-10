package cl.udec.cocinavecina.rules;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ObfuscationTest {
    private static final double LAT = -36.8270;
    private static final double LON = -73.0500;

    private static double meters(double lat1, double lon1, double lat2, double lon2) {
        final double dLat = (lat2 - lat1) * 111_320.0;
        final double dLon = (lon2 - lon1) * 111_320.0 * Math.cos(Math.toRadians((lat1 + lat2) / 2));
        return Math.hypot(dLat, dLon);
    }

    @Test
    void centerIsWithinMaxErrorOfOriginalPoint() {
        for (int i = 0; i < 200; i++) {
            final double lat = LAT + i * 0.00037;
            final double lon = LON - i * 0.00041;
            final Obfuscation.Cell cell = Obfuscation.cellCenter(lat, lon);
            assertThat(meters(lat, lon, cell.latitude(), cell.longitude()))
                .isLessThanOrEqualTo(Obfuscation.maxErrorMeters() + 1);
        }
    }

    @Test
    void centerIsNotTheExactPoint() {
        final Obfuscation.Cell cell = Obfuscation.cellCenter(LAT, LON);
        assertThat(cell.latitude()).isNotEqualTo(LAT);
        assertThat(cell.longitude()).isNotEqualTo(LON);
    }

    @Test
    void nearbyPointsShareTheSameCell() {
        final Obfuscation.Cell center = Obfuscation.cellCenter(LAT, LON);
        final Obfuscation.Cell moved = Obfuscation.cellCenter(center.latitude() + 0.0005, center.longitude() - 0.0005);
        assertThat(moved).isEqualTo(center);
    }

    @Test
    void cellCenterIsIdempotent() {
        final Obfuscation.Cell center = Obfuscation.cellCenter(LAT, LON);
        assertThat(Obfuscation.cellCenter(center.latitude(), center.longitude())).isEqualTo(center);
    }

    @Test
    void farPointsFallInDifferentCells() {
        final Obfuscation.Cell a = Obfuscation.cellCenter(LAT, LON);
        final Obfuscation.Cell b = Obfuscation.cellCenter(LAT + 0.01, LON + 0.01);
        assertThat(b).isNotEqualTo(a);
    }

    @Test
    void adjacentCellsAre400MetersApart() {
        final Obfuscation.Cell a = Obfuscation.cellCenter(LAT, LON);
        final Obfuscation.Cell north = Obfuscation.cellCenter(a.latitude() + 0.0036, a.longitude());
        assertThat(meters(a.latitude(), a.longitude(), north.latitude(), north.longitude()))
            .isCloseTo(Obfuscation.CELL_SIZE_METERS, within(1.0));
    }

    @Test
    void distancesRoundToNearest100() {
        assertThat(Obfuscation.roundDistance(0)).isZero();
        assertThat(Obfuscation.roundDistance(49)).isZero();
        assertThat(Obfuscation.roundDistance(149)).isEqualTo(100);
        assertThat(Obfuscation.roundDistance(150)).isEqualTo(200);
        assertThat(Obfuscation.roundDistance(1234)).isEqualTo(1200);
    }

    @Test
    void maxErrorIsHalfTheCellDiagonal() {
        assertThat(Obfuscation.maxErrorMeters()).isCloseTo(282.84, within(0.01));
    }
}
