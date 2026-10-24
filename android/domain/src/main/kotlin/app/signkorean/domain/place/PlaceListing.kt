package app.signkorean.domain.place

import app.signkorean.domain.common.LocaleTag
import app.signkorean.domain.content.Area
import app.signkorean.domain.content.CardId
import app.signkorean.domain.content.CardPlaceLinker
import app.signkorean.domain.content.ContentPack
import app.signkorean.domain.content.Place
import app.signkorean.domain.content.PlaceId
import app.signkorean.domain.content.SignCard

/** 한 지역의 장소들. SC08 은 지역별로 묶어 보인다 (구현 계획 Phase 14 D2). */
data class AreaPlaces(val area: Area, val places: List<Place>)

/** 콘텐츠 팩에서 장소 목록을 만든다. 연결 규칙은 [CardPlaceLinker] 하나만 쓴다 (C-01~03). */
object PlaceListing {

    /** 활성 지역의 장소. 장소 수·진입점·목록이 모두 이것을 써서 서로 어긋나지 않는다(Phase 14 리뷰 PLC-12). */
    fun visiblePlaces(pack: ContentPack): List<Place> {
        val active = pack.areas.filter { it.active }.map { it.id }.toSet()
        return pack.places.filter { it.areaId in active }
    }

    /**
     * 여행 일정·출발지·경로의 목적지가 될 수 있는 장소. 예시 장소(isExample)는 실제 가게가 아니고 좌표도 근처
     * 임의 지점이라 빠진다 (QA-07).
     */
    fun destinations(pack: ContentPack): List<Place> = visiblePlaces(pack).filterNot { it.isExample }

    /** 간판을 볼 수 있는 장소 수. Learn 의 아래 방향·Saved 의 "n places" 가 쓴다. */
    fun count(pack: ContentPack, card: SignCard): Int = CardPlaceLinker.placesFor(card, visiblePlaces(pack)).size

    /** 간판을 볼 수 있는 장소. 팩의 지역 순서, 지역 안에서는 팩의 장소 순서. 비활성 지역은 뺀다. */
    fun forCard(pack: ContentPack, card: SignCard): List<AreaPlaces> {
        val places = CardPlaceLinker.placesFor(card, visiblePlaces(pack))
        return pack.areas.filter { it.active }
            .map { area -> AreaPlaces(area, places.filter { it.areaId == area.id }) }
            .filter { it.places.isNotEmpty() }
    }

    /** 그 장소에서 볼 수 있는 간판. 출제할 수 있는(활성) 카드만. */
    fun signsAt(pack: ContentPack, place: Place): List<SignCard> =
        CardPlaceLinker.cardsFor(place, pack.cards).filter { it.active }
}

/**
 * 장소 목록에 붙는 리뷰 요약 (PRD §10.3 `GET /v1/cards/{id}/places`). 공급자의 값을 그대로 보인다.
 * [excerpt] 는 요청한 언어의 발췌이며, 없으면 비워 둔다(번역해서 채우지 않는다, FR11).
 */
data class PlaceSummary(val rating: Double?, val reviewCount: Int, val excerpt: String?)

sealed interface PlaceSummaryResult {
    data class Loaded(val byPlace: Map<PlaceId, PlaceSummary>) : PlaceSummaryResult

    /** 서버에 닿지 않거나 실패했다. 장소 이름·사진·주소는 콘텐츠 팩으로 그대로 보인다. */
    data object Unavailable : PlaceSummaryResult

    /** 평점·리뷰 공급자가 없다(서버 UNSUPPORTED, 또는 서버 없는 빌드). 다시 시도해도 같으므로 안내하지 않는다 (QA-06). */
    data object Unsupported : PlaceSummaryResult
}

/** 장소 요약 포트 (설계서 §6.6). 구현은 중계 서버 HTTP (Phase 15). */
interface PlaceSummaryProvider {
    suspend fun summaries(card: CardId, language: LocaleTag): PlaceSummaryResult
}
