package app.signkorean.adapter.net

import app.signkorean.domain.common.LocaleTag
import app.signkorean.domain.content.CardId
import app.signkorean.domain.place.PlaceSummaryProvider
import app.signkorean.domain.place.PlaceSummaryResult

/**
 * 중계 서버 주소가 없는 빌드의 요약 공급자. 평점·리뷰 수를 지어내지 않고 "공급자 없음"으로 답한다(다시 시도 안내 없음, QA-06).
 * 장소 이름·사진·주소는 콘텐츠 팩으로 그대로 보인다.
 */
object UnavailablePlaceSummaries : PlaceSummaryProvider {
    override suspend fun summaries(card: CardId, language: LocaleTag) = PlaceSummaryResult.Unsupported
}

/** 중계 서버 주소가 없는 빌드의 리뷰 공급자. 리뷰를 지어내지 않고 "아직 연결되지 않음"으로 답한다. */
object UnavailableReviews : app.signkorean.domain.review.ReviewProvider {
    override suspend fun reviews(place: app.signkorean.domain.content.PlaceId, language: LocaleTag) =
        app.signkorean.domain.review.ReviewResponse.Error(app.signkorean.domain.review.ReviewError.Unsupported, sourceUrl = null)
}

/** 중계 서버 주소가 없는 빌드의 경로 공급자. 직선거리·임의 속도로 대신하지 않고 "지원 안 됨"으로 답한다(FR15, M-03). */
object UnavailableRoutes : app.signkorean.domain.route.RouteProvider {
    override suspend fun route(request: app.signkorean.domain.route.RouteRequest) =
        app.signkorean.domain.route.RouteResult.Failed(app.signkorean.domain.route.RouteFailure.Unsupported)
}
