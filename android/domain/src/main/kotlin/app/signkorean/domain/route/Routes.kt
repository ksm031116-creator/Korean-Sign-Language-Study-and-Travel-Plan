package app.signkorean.domain.route

import app.signkorean.domain.content.ContentRepository
import app.signkorean.domain.content.PlaceId
import app.signkorean.domain.location.Coordinate
import app.signkorean.domain.place.PlaceListing
import app.signkorean.domain.trip.Origin
import app.signkorean.domain.trip.TripDay
import app.signkorean.domain.trip.TripId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 이동 수단. 도보가 기본이다(FR14, M-01). 지도 화면(SC18)은 도보·대중교통을 고른다. 택시(Car)는 일정 계산의 대안이다. */
enum class TravelMode { Walk, Transit, Car }

enum class TransitKind { Walk, Bus, Subway }

/**
 * 대중교통 경로의 한 단계. [lines] 는 탈 노선 이름("3호선", "7212") — 걷기는 비어 있다.
 * 시간·거리는 공급자 값 그대로이고, 주지 않으면 null 이다(지어내지 않는다).
 */
data class TransitStep(val kind: TransitKind, val lines: List<String>, val seconds: Long?, val distanceMeters: Int?)

/** 대중교통 경로 요약. 요금은 공급자가 주지 않으면 null 이다(지어내지 않는다). */
data class TransitSummary(val transfers: Int, val fareWon: Int?, val steps: List<TransitStep>)

data class RouteRequest(val origin: Coordinate, val destination: Coordinate, val mode: TravelMode = TravelMode.Walk)

/** 공급자가 계산한 경로. 거리·시간은 공급자 값 그대로다. [attribution] 은 지도·경로 출처 표기. */
data class Route(
    val distanceMeters: Int,
    val durationSeconds: Long,
    val path: List<Coordinate>,
    val attribution: String,
    /** 대중교통일 때만 있다. */
    val transit: TransitSummary? = null,
    /** 택시(Car)일 때 공급자의 예상 요금. 주지 않으면 null(지어내지 않는다). */
    val taxiFareWon: Int? = null,
)

enum class RouteFailure {
    /** 걸어서 갈 길이 없다. */
    NoRoute,

    /** 공급자가 이 지역·수단을 지원하지 않거나 연결되지 않았다. */
    Unsupported,
    Timeout,
    Network,
}

sealed interface RouteResult {
    data class Found(val route: Route) : RouteResult
    data class Failed(val reason: RouteFailure) : RouteResult
}

/** 경로 포트 (설계서 §6.6). 구현은 중계 서버 `POST /v1/routes`. 직선거리·임의 속도로 대신하지 않는다(FR15). */
interface RouteProvider {
    suspend fun route(request: RouteRequest): RouteResult
}

/**
 * 하루 경로 결과. [revision] 은 계산에 쓴 그날의 revision 이다. 지금 revision 과 다르면 버린다(T-07, AT12).
 * [failures] 는 구간별 실패 이유. 끝점 좌표를 몰라 묻지 않은 구간은 경로도 이유도 null 이다.
 */
data class DayRoutePlan(val revision: Int, val legs: List<Long?>, val routes: List<Route?>, val failures: List<RouteFailure?> = routes.map { null }) {
    /** 모든 구간을 공급자가 계산했다. 일정의 "다시 계산" 표시를 끌 수 있다(T-16). */
    val complete: Boolean get() = routes.none { it == null }
}

/**
 * 일정 구간의 이동 수단 규칙 (QA-14 후속).
 * 1. 도보 [WALK_SECONDS] 이하 → 도보
 * 2. 대중교통이 도보보다 빠르면(또는 도보 경로가 없으면) → 대중교통
 * 3. 도보 [LONG_WALK_SECONDS] 이하 → 도보
 * 4. 택시가 있으면 → 택시
 * 5. 그 밖 → 도보(있으면), 없으면 모름
 */
object LegModeRule {
    const val WALK_SECONDS = 20 * 60L
    const val LONG_WALK_SECONDS = 40 * 60L

    /** [ask] 가 있으면 아직 모르는 수단을 묻고, 없으면(known) 이미 아는 것만 쓴다. */
    inline fun pick(
        walk: Route?,
        transit: () -> Route?,
        car: () -> Route?,
        ask: (TravelMode) -> Route? = { null },
    ): Pair<TravelMode, Route>? {
        if (walk != null && walk.durationSeconds <= WALK_SECONDS) return TravelMode.Walk to walk
        val t = transit() ?: ask(TravelMode.Transit)
        if (t != null && (walk == null || t.durationSeconds < walk.durationSeconds)) return TravelMode.Transit to t
        if (walk != null && walk.durationSeconds <= LONG_WALK_SECONDS) return TravelMode.Walk to walk
        val c = car() ?: ask(TravelMode.Car)
        if (c != null) return TravelMode.Car to c
        return walk?.let { TravelMode.Walk to it }
    }
}

object RouteFreshness {
    fun isCurrent(plan: DayRoutePlan, day: TripDay): Boolean = plan.revision == day.revision
}

/**
 * 하루 경로 계산 (설계서 §6.5). 구간(출발 → 도착 좌표, 방향 있음)마다 성공한 결과를 기억해서, 순서를 바꾸면
 * 새로 생긴 구간만 묻는다(NFR08, M-06). 실패는 기억하지 않는다 — 다시 연결되면 다시 묻는다(T-16, AT14).
 * 구간은 동시에 묻고, 구간마다 [legTimeoutMillis] 를 넘기면 그 구간만 Timeout 이다(NFR02). 같은 구간을 동시에 물으면
 * 공급자에는 한 번만 묻는다. 앱에 하나만 두고 프로세스 동안 기억한다.
 */
class DayRoutePlanner(
    private val provider: RouteProvider,
    private val content: ContentRepository,
    private val legTimeoutMillis: Long = LEG_TIMEOUT_MILLIS,
) : DayLegs {
    private val cache = mutableMapOf<RouteRequest, Route>()
    private val inflight = mutableMapOf<RouteRequest, CompletableDeferred<RouteResult>>()
    private val lock = Mutex()

    override suspend fun legs(trip: TripId, day: TripDay): List<Long?> = times(trip, day).legs

    /**
     * 일정 구간마다 이동 수단을 골라 그 시간으로 계산한다 (QA-14 후속). 걸어서 가까우면 도보, 멀면 더 빠른 대중교통,
     * 대중교통이 없고 걷기에 너무 멀면 택시. 아무것도 없으면 도보 시간을 그대로 둔다(지어내지 않는다, FR15).
     */
    override suspend fun times(trip: TripId, day: TripDay): LegTimes {
        val points = endpoints(day)
        val chosen = coroutineScope {
            points.zipWithNext { from, to -> async { if (from == null || to == null) null else choose(from, to) } }.awaitAll()
        }
        return LegTimes(
            legs = chosen.map { it?.second?.durationSeconds },
            attributions = chosen.mapNotNull { it?.second?.attribution?.takeIf(String::isNotBlank) }.distinct(),
            modes = chosen.map { it?.first },
            taxiFares = chosen.map { it?.second?.taxiFareWon },
        )
    }

    override suspend fun known(trip: TripId, day: TripDay): List<Long?> = knownTimes(trip, day).legs

    override suspend fun knownTimes(trip: TripId, day: TripDay): LegTimes {
        val points = endpoints(day)
        val chosen = lock.withLock {
            points.zipWithNext { from, to ->
                if (from == null || to == null) return@zipWithNext null
                // 도보를 아직 모르면 비워 둔다. 도보가 가까운지 모르고 대중교통·택시를 쓰지 않는다.
                val walk = cache[RouteRequest(from, to)] ?: return@zipWithNext null
                LegModeRule.pick(walk, { cache[RouteRequest(from, to, TravelMode.Transit)] }, { cache[RouteRequest(from, to, TravelMode.Car)] })
            }
        }
        return LegTimes(chosen.map { it?.second?.durationSeconds }, modes = chosen.map { it?.first }, taxiFares = chosen.map { it?.second?.taxiFareWon })
    }

    /** 필요한 수단만 차례로 묻는다. 가까운 도보 구간은 대중교통·택시를 묻지 않는다(쿼터, NFR08). */
    private suspend fun choose(from: Coordinate, to: Coordinate): Pair<TravelMode, Route>? {
        val walk = (single(from, to, TravelMode.Walk) as? RouteResult.Found)?.route
        var transit: Route? = null
        var car: Route? = null
        return LegModeRule.pick(
            walk,
            { transit },
            { car },
            ask = { mode -> (single(from, to, mode) as? RouteResult.Found)?.route.also { if (mode == TravelMode.Transit) transit = it else car = it } },
        )
    }

    /** [mode] 로 기억한 결과를 모두 버린다. 대중교통은 시간대마다 달라서 "다시 계산"이 실제로 다시 묻게 한다(TRN-08). */
    suspend fun forget(mode: TravelMode) {
        lock.withLock { cache.keys.removeAll { it.mode == mode } }
    }

    suspend fun plan(trip: TripId, day: TripDay, mode: TravelMode = TravelMode.Walk): DayRoutePlan {
        val points = endpoints(day)
        val results = coroutineScope {
            points.zipWithNext { from, to -> async { if (from == null || to == null) null else single(from, to, mode) } }.awaitAll()
        }
        val routes = results.map { (it as? RouteResult.Found)?.route }
        return DayRoutePlan(day.revision, routes.map { it?.durationSeconds }, routes, results.map { (it as? RouteResult.Failed)?.reason })
    }

    /** 한 장소까지의 경로(SC18 단일 경로). 실패하면 이유를 그대로 돌려준다(FR15). */
    suspend fun single(origin: Coordinate, destination: Coordinate, mode: TravelMode = TravelMode.Walk): RouteResult {
        val request = RouteRequest(origin, destination, mode)
        var owner = false
        val pending = lock.withLock {
            cache[request]?.let { return RouteResult.Found(it) }
            inflight[request] ?: CompletableDeferred<RouteResult>().also {
                inflight[request] = it
                owner = true
            }
        }
        if (!owner) {
            return try {
                pending.await()
            } catch (e: CancellationException) {
                // 먼저 물은 쪽이 취소됐다. 내가 살아 있으면 직접 묻는다.
                currentCoroutineContext().ensureActive()
                single(origin, destination, mode)
            }
        }
        try {
            val result = withTimeoutOrNull(legTimeoutMillis) { ask(request) } ?: RouteResult.Failed(RouteFailure.Timeout)
            withContext(NonCancellable) {
                lock.withLock {
                    if (result is RouteResult.Found) cache[request] = result.route
                    inflight.remove(request)
                }
            }
            pending.complete(result)
            return result
        } catch (e: Throwable) {
            withContext(NonCancellable) { lock.withLock { inflight.remove(request) } }
            pending.completeExceptionally(e)
            throw e
        }
    }

    private suspend fun ask(request: RouteRequest): RouteResult = try {
        provider.route(request)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        RouteResult.Failed(RouteFailure.Network)
    }

    /**
     * 그날 구간의 끝점들. 출발지가 있으면 맨 앞. 목적지는 등록 장소(활성 지역)의 좌표만이다(FR13, M-04).
     * 모르는 장소는 null 이라 그 앞뒤 구간은 "모름"이 된다.
     */
    private suspend fun endpoints(day: TripDay): List<Coordinate?> {
        if (day.stops.isEmpty()) return emptyList()
        val places = try {
            PlaceListing.visiblePlaces(content.load()).associateBy { it.id }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyMap()
        }
        fun at(id: PlaceId) = places[id]?.coordinate
        val origin = when (val o = day.origin) {
            null -> emptyList()
            is Origin.AtPlace -> listOf(at(o.place))
            is Origin.AtCoordinate -> listOf(o.coordinate)
        }
        return origin + day.stops.map { at(it.place) }
    }

    companion object {
        /** ApiClient 의 연결·읽기 제한(각 8초)보다 조금 길게. */
        const val LEG_TIMEOUT_MILLIS = 10_000L
    }
}
