package app.signkorean.ui.map

import app.signkorean.domain.location.Coordinate
import kotlin.math.cos
import kotlin.math.hypot

/**
 * 경로선과 장소 표시 사이에 비는 곳 (QA-17). 대중교통 경로는 탈 것의 구간만 와서 정류장에서 시작하고 끝난다 —
 * 장소에서 정류장까지 걷는 부분은 점선으로 잇는다. 도보 경로처럼 장소에서 시작·끝나면(가까우면) 잇지 않는다.
 */
object LegConnectors {
    /** 이보다 가까우면 같은 곳으로 본다. */
    private const val SAME_PLACE_METERS = 30.0

    fun of(from: Coordinate?, to: Coordinate?, path: List<Coordinate>): List<Pair<Coordinate, Coordinate>> {
        if (path.isEmpty()) return emptyList()
        return buildList {
            if (from != null && meters(from, path.first()) > SAME_PLACE_METERS) add(from to path.first())
            if (to != null && meters(path.last(), to) > SAME_PLACE_METERS) add(path.last() to to)
        }
    }

    /** 짧은 거리용 근사(등장방형). 서울 안의 몇 km 에서는 충분하다. */
    private fun meters(a: Coordinate, b: Coordinate): Double {
        val kx = cos(Math.toRadians((a.lat + b.lat) / 2))
        return hypot((a.lng - b.lng) * kx, a.lat - b.lat) * 111_320.0
    }
}
