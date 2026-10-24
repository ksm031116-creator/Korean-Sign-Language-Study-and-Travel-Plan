package app.signkorean.ui.map

import app.signkorean.domain.location.Coordinate

/** 경로선과 장소 표시 사이에 비는 곳 (QA-17). */
object LegConnectors {
    fun of(from: Coordinate?, to: Coordinate?, path: List<Coordinate>): List<Pair<Coordinate, Coordinate>> = emptyList()
}
