package app.signkorean.ui.map

import app.signkorean.domain.location.Coordinate
import org.junit.Assert.assertEquals
import org.junit.Test

/** QA-17: 대중교통 경로선은 버스·지하철 구간만이라 장소 번호(1·2·3)와 이어지지 않았다. 끊긴 곳은 점선으로 잇는다. */
class LegConnectorsTest {

    private val stopA = Coordinate(37.5800, 126.9770)
    private val stopB = Coordinate(37.5790, 126.9910)

    @Test
    fun `경로선 끝이 장소에서 떨어져 있으면 장소와 선 끝을 잇는다`() {
        val busPath = listOf(Coordinate(37.5760, 126.9780), Coordinate(37.5765, 126.9900))
        assertEquals(listOf(stopA to busPath.first(), busPath.last() to stopB), LegConnectors.of(stopA, stopB, busPath))
    }

    @Test
    fun `도보 경로처럼 장소에서 시작해 장소에서 끝나면 잇지 않는다`() {
        val walk = listOf(stopA, Coordinate(37.5795, 126.9840), stopB)
        assertEquals(emptyList<Pair<Coordinate, Coordinate>>(), LegConnectors.of(stopA, stopB, walk))
    }
}
