package app.signkorean.domain.route

import app.signkorean.domain.content.PlaceId
import app.signkorean.domain.location.Coordinate
import app.signkorean.domain.trip.Origin
import app.signkorean.domain.trip.StopId
import app.signkorean.domain.trip.TripDay
import app.signkorean.domain.trip.TripId
import app.signkorean.domain.trip.TripStop
import app.signkorean.testing.ContentFixtures
import app.signkorean.testing.FakeRouteProvider
import app.signkorean.testing.InMemoryContentRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** 하루 경로 (FR13~15, NFR08, 설계서 §6.5). M-01·03~06, T-07·16 */
class DayRoutePlannerTest {

    private val a = ContentFixtures.place("a").copy(coordinate = Coordinate(37.570, 126.990))
    private val b = ContentFixtures.place("b").copy(coordinate = Coordinate(37.575, 126.985))
    private val c = ContentFixtures.place("c").copy(coordinate = Coordinate(37.580, 126.980))
    /** a 에서 걸어서 20분이 넘는 곳(가짜 도보 6,560초). */
    private val far = ContentFixtures.place("far").copy(coordinate = Coordinate(37.600, 126.955))
    private val pack = ContentFixtures.pack(places = listOf(a, b, c, far))
    private val provider = FakeRouteProvider()
    private val planner = DayRoutePlanner(provider, InMemoryContentRepository(pack))
    private val trip = TripId("t")
    private val date = LocalDate.of(2026, 11, 3)

    private fun day(vararg ids: String, origin: Origin? = null, revision: Int = 1) =
        TripDay(date, origin = origin, stops = ids.map { TripStop(StopId("s-$it"), PlaceId(it)) }, revision = revision)

    @Test
    fun `M-01 기본 이동 수단은 도보`() = runTest {
        planner.legs(trip, day("a", "b"))
        assertTrue(provider.requests.all { it.mode == TravelMode.Walk })
    }

    @Test
    fun `M-04 목적지는 등록 장소의 실제 좌표다(지역 중심점이 아니다)`() = runTest {
        planner.legs(trip, day("a", "b"))
        assertEquals(RouteRequest(a.coordinate, b.coordinate, TravelMode.Walk), provider.requests.single())
    }

    @Test
    fun `출발지가 있으면 첫 구간은 출발지에서 첫 장소`() = runTest {
        val station = Coordinate(37.5547, 126.9707)
        val legs = planner.legs(trip, day("a", "b", origin = Origin.AtCoordinate(station, "Seoul Station")))
        assertEquals(2, legs.size)
        assertEquals(station, provider.requests.first().origin)
        val placeOrigin = planner.legs(trip, day("b", origin = Origin.AtPlace(PlaceId("c"))))
        assertEquals(1, placeOrigin.size)
        assertEquals(RouteRequest(c.coordinate, b.coordinate, TravelMode.Walk), provider.requests.last())
    }

    @Test
    fun `M-05 구간 하나가 실패하면 그 구간만 모름, 나머지는 공급자 시간`() = runTest {
        provider.failing += (b.coordinate to c.coordinate)
        assertEquals(listOf(provider.seconds(a.coordinate, b.coordinate), null), planner.legs(trip, day("a", "b", "c")))
    }

    @Test
    fun `M-03 실패를 직선거리나 임의 속도로 채우지 않는다`() = runTest {
        provider.failAll = RouteFailure.NoRoute
        assertEquals(listOf<Long?>(null, null), planner.legs(trip, day("a", "b", "c")))
    }

    @Test
    fun `M-06 순서를 바꾸면 새로 생긴 구간만 요청한다`() = runTest {
        fun walks() = provider.requests.count { it.mode == TravelMode.Walk }
        planner.legs(trip, day("a", "b", "c"))
        assertEquals(2, walks())
        planner.legs(trip, day("a", "c", "b", revision = 2))
        // a→c, c→b 둘 다 처음 보는 구간. b→c 결과를 c→b 로 쓰지 않는다(방향이 다르다).
        // (a→c 는 가짜 도보 34분이라 대중교통도 한 번 묻는다 — 도보 요청 수로 센다.)
        assertEquals(4, walks())
        val all = provider.requests.size
        planner.legs(trip, day("a", "b", "c", revision = 3))
        assertEquals(all, provider.requests.size, "이미 계산한 구간은 다시 묻지 않는다")
    }

    @Test
    fun `T-16 오프라인이면 모름으로 두고, 다시 연결되면 모르는 구간만 묻는다`() = runTest {
        planner.legs(trip, day("a", "b"))
        provider.failAll = RouteFailure.Network
        val offline = planner.legs(trip, day("a", "b", "c", revision = 2))
        assertEquals(listOf(provider.seconds(a.coordinate, b.coordinate), null), offline)
        provider.failAll = null
        val before = provider.requests.size
        val online = planner.legs(trip, day("a", "b", "c", revision = 2))
        assertEquals(before + 1, provider.requests.size)
        assertTrue(online.none { it == null })
    }

    @Test
    fun `실패한 구간은 기억하지 않는다(다시 연결되면 다시 묻는다)`() = runTest {
        provider.failAll = RouteFailure.Timeout
        planner.legs(trip, day("a", "b"))
        provider.failAll = null
        assertTrue(planner.legs(trip, day("a", "b")).single() != null)
    }

    @Test
    fun `없는 장소가 끼어 있으면 그 앞뒤 구간은 모름`() = runTest {
        assertEquals(listOf<Long?>(null, null), planner.legs(trip, day("a", "gone", "b")))
    }

    @Test
    fun `같은 날의 결과는 revision 과 함께 돌려준다(오래된 응답 판별, T-07)`() = runTest {
        val result = planner.plan(trip, day("a", "b", revision = 3))
        assertEquals(3, result.revision)
        assertTrue(RouteFreshness.isCurrent(result, day("a", "b", revision = 3)))
        assertTrue(!RouteFreshness.isCurrent(result, day("a", "b", "c", revision = 4)))
    }

    @Test
    fun `단일 경로 - 거리·시간·경로선, 실패는 이유`() = runTest {
        val ok = planner.single(a.coordinate, b.coordinate) as RouteResult.Found
        assertTrue(ok.route.distanceMeters > 0 && ok.route.path.size >= 2)
        provider.failAll = RouteFailure.Unsupported
        assertEquals(RouteResult.Failed(RouteFailure.Unsupported), planner.single(a.coordinate, c.coordinate))
    }

    // ---------- Phase 19 리뷰 수정 ----------

    @Test
    fun `RTE-H1 known 은 묻지 않고 이미 계산한 구간만 돌려준다`() = runTest {
        assertEquals(listOf<Long?>(null, null), planner.known(trip, day("a", "b", "c")))
        assertTrue(provider.requests.isEmpty())
        planner.legs(trip, day("a", "b"))
        val before = provider.requests.size
        assertEquals(listOf(provider.seconds(a.coordinate, b.coordinate), null), planner.known(trip, day("a", "b", "c")))
        assertEquals(before, provider.requests.size)
    }

    @Test
    fun `RTE-H1 구간 하나가 응답하지 않으면 그 구간만 Timeout, 나머지는 계산된다`() = runTest {
        val stuck = object : RouteProvider {
            override suspend fun route(request: RouteRequest): RouteResult =
                if (request.origin == b.coordinate) kotlinx.coroutines.awaitCancellation() else provider.route(request)
        }
        val p = DayRoutePlanner(stuck, InMemoryContentRepository(pack), legTimeoutMillis = 1_000)
        val plan = p.plan(trip, day("a", "b", "c"))
        assertTrue(plan.routes[0] != null)
        assertEquals(RouteFailure.Timeout, plan.failures[1])
    }

    @Test
    fun `RTE-L 같은 구간을 동시에 물으면 공급자에는 한 번만 묻는다`() = runTest {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        var calls = 0
        val slow = object : RouteProvider {
            override suspend fun route(request: RouteRequest): RouteResult {
                calls++
                gate.await()
                return provider.route(request)
            }
        }
        val p = DayRoutePlanner(slow, InMemoryContentRepository(pack))
        val first = async { p.single(a.coordinate, b.coordinate) }
        val second = async { p.single(a.coordinate, b.coordinate) }
        kotlinx.coroutines.yield()
        gate.complete(Unit)
        assertEquals(first.await(), second.await())
        assertEquals(1, calls)
    }

    @Test
    fun `RTE-M5 출처 표기를 구간 시간과 함께 돌려준다`() = runTest {
        val times = planner.times(trip, day("a", "b"))
        assertEquals(listOf(provider.seconds(a.coordinate, b.coordinate)), times.legs)
        assertEquals(listOf("Fake routes"), times.attributions)
    }

    // ---------- 대중교통 (TRN) ----------

    @Test
    fun `TRN-01 대중교통으로 물으면 대중교통 수단으로 묻고 환승·요금 요약을 돌려준다`() = runTest {
        val plan = planner.plan(trip, day("a", "b"), TravelMode.Transit)
        assertEquals(TravelMode.Transit, provider.requests.single().mode)
        assertEquals(provider.seconds(a.coordinate, b.coordinate, TravelMode.Transit), plan.legs.single())
        assertTrue(plan.routes.single()!!.transit != null)
    }

    @Test
    fun `TRN-02 같은 구간이라도 도보 결과를 대중교통으로 쓰지 않는다(수단별로 따로 기억)`() = runTest {
        planner.legs(trip, day("a", "b"))
        planner.plan(trip, day("a", "b"), TravelMode.Transit)
        assertEquals(listOf(TravelMode.Walk, TravelMode.Transit), provider.requests.map { it.mode })
        planner.plan(trip, day("a", "b"), TravelMode.Transit)
        assertEquals(2, provider.requests.size, "대중교통 결과도 기억한다")
    }

    @Test
    fun `TRN-03 known 은 도보를 아직 모르면 지도에서 본 대중교통 결과로 채우지 않는다`() = runTest {
        planner.plan(trip, day("a", "b"), TravelMode.Transit)
        assertEquals(listOf<Long?>(null), planner.known(trip, day("a", "b")))
    }

    @Test
    fun `TRN-08 forget 은 그 수단의 기억만 지운다`() = runTest {
        planner.legs(trip, day("a", "b"))
        planner.plan(trip, day("a", "b"), TravelMode.Transit)
        planner.forget(TravelMode.Transit)
        planner.plan(trip, day("a", "b"), TravelMode.Transit)
        planner.legs(trip, day("a", "b"))
        assertEquals(listOf(TravelMode.Walk, TravelMode.Transit, TravelMode.Transit), provider.requests.map { it.mode })
    }

    // ---------- 일정 구간의 이동 수단 (QA-14 후속) ----------

    @Test
    fun `LEG-01 걸어서 20분 이하면 도보로 계산하고 대중교통은 묻지 않는다`() = runTest {
        val t = planner.times(trip, day("a", "b"))
        assertEquals(listOf<TravelMode?>(TravelMode.Walk), t.modes)
        assertTrue(provider.requests.all { it.mode == TravelMode.Walk })
    }

    @Test
    fun `LEG-02 걸어서 먼 구간은 더 빠른 대중교통 시간으로 일정을 계산한다`() = runTest {
        val t = planner.times(trip, day("a", "far"))
        assertEquals(listOf<TravelMode?>(TravelMode.Transit), t.modes)
        assertEquals(listOf<Long?>(provider.seconds(a.coordinate, far.coordinate, TravelMode.Transit)), t.legs)
    }

    @Test
    fun `LEG-03 대중교통 경로가 없고 걷기에 멀면 택시 시간과 예상 요금`() = runTest {
        provider.failingModes += TravelMode.Transit
        val t = planner.times(trip, day("a", "far"))
        assertEquals(listOf<TravelMode?>(TravelMode.Car), t.modes)
        assertEquals(listOf<Long?>(provider.seconds(a.coordinate, far.coordinate, TravelMode.Car)), t.legs)
        assertEquals(listOf<Int?>(12_300), t.taxiFares)
    }

    @Test
    fun `LEG-04 대중교통도 택시도 없으면 도보 시간을 그대로 쓴다(지어내지 않는다)`() = runTest {
        provider.failingModes += TravelMode.Transit
        provider.failingModes += TravelMode.Car
        val t = planner.times(trip, day("a", "far"))
        assertEquals(listOf<TravelMode?>(TravelMode.Walk), t.modes)
        assertEquals(listOf<Long?>(provider.seconds(a.coordinate, far.coordinate)), t.legs)
    }

    @Test
    fun `LEG-05 known 은 묻지 않고 같은 규칙으로 이미 아는 구간만`() = runTest {
        planner.times(trip, day("a", "far"))
        val asked = provider.requests.size
        assertEquals(listOf<Long?>(provider.seconds(a.coordinate, far.coordinate, TravelMode.Transit)), planner.known(trip, day("a", "far")))
        assertEquals(asked, provider.requests.size)
    }
}
