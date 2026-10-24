package app.signkorean.ui.learn

import kotlinx.coroutines.launch
import app.signkorean.domain.content.CardId
import app.signkorean.domain.content.CardKind
import app.signkorean.domain.learning.CardStatus
import app.signkorean.domain.learning.Face
import app.signkorean.domain.learning.JudgeCard
import app.signkorean.domain.learning.Mode
import app.signkorean.domain.learning.SessionSource
import app.signkorean.domain.learning.StartOutcome
import app.signkorean.domain.learning.StartSession
import app.signkorean.domain.learning.UndoJudgement
import app.signkorean.domain.learning.Verdict
import app.signkorean.testing.ContentFixtures
import app.signkorean.testing.FakeLearningStateStore
import app.signkorean.testing.FakeSessionStore
import app.signkorean.testing.FakeTransactionRunner
import app.signkorean.testing.FakeOnboardingStore
import app.signkorean.testing.FixedClock
import app.signkorean.testing.InMemoryContentRepository
import app.signkorean.testing.SequentialIdGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class LearnViewModelTest {

    private val cards = listOf(
        ContentFixtures.card("t-market-1", "국밥", CardKind.PlaceSign("market")).copy(audio = app.signkorean.domain.content.AudioClip("audio/t-market-1.m4a", "s", 1, 900)),
        ContentFixtures.basic("b01", "화장실"),
        ContentFixtures.basic("b02", "출구"),
    )
    private val pack = ContentFixtures.pack(cards = cards, places = listOf(ContentFixtures.place("gwangjang")))
    private val states = FakeLearningStateStore()
    private val sessions = FakeSessionStore()
    private val tx = FakeTransactionRunner(states, sessions)
    private val onboarding = FakeOnboardingStore(coach = true)
    private val player = app.signkorean.testing.FakeAudioPlayer()
    private val bookmarkStore = app.signkorean.testing.FakeBookmarkStore()
    private var entitlement = app.signkorean.domain.entitlement.Entitlement.Free
    private val setBookmark by lazy {
        app.signkorean.domain.bookmark.SetBookmark(bookmarkStore, FakeTransactionRunner(bookmarkStore), { entitlement }, clock)
    }
    private val clock = FixedClock(Instant.parse("2026-10-21T09:00:00Z"))
    private val pendingStore = app.signkorean.testing.FakePendingActionStore()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun viewModel(): LearnViewModel {
        val started = StartSession(sessions, states, tx, SequentialIdGenerator())(SessionSource.Basics, Mode.All, cards, false)
        assertTrue(started is StartOutcome.Started)
        return LearnViewModel(InMemoryContentRepository(pack), sessions, JudgeCard(sessions, states, tx, clock), UndoJudgement(sessions, states, tx), onboarding, player, bookmarkStore, setBookmark, pendingStore)
    }

    @Test
    fun `첫 카드를 앞면으로 보이고, 장소 있는 카드는 아래 방향을 연다`() = runTest {
        val s = viewModel().state.value
        assertEquals(CardId("t-market-1"), s.card?.id)
        assertEquals(Face.Front, s.face)
        assertTrue(s.hasPlaces)
        assertEquals(0, s.decisions)
        assertFalse(s.canUndo)
    }

    @Test
    fun `알아요 판정 뒤 다음 카드, Basics 는 아래 방향이 없다`() = runTest {
        val vm = viewModel()
        vm.onAction(LearnAction.Judge(Verdict.Know))
        val s = vm.state.value
        assertEquals(CardId("b01"), s.card?.id)
        assertFalse(s.hasPlaces)
        assertEquals(1, s.decisions)
        assertTrue(s.canUndo)
        assertEquals(CardStatus.Known, states.all()[CardId("t-market-1")])
    }

    @Test
    fun `뒤집기는 판정이 아니고 다음 카드는 앞면`() = runTest {
        val vm = viewModel()
        vm.onAction(LearnAction.Flip)
        assertEquals(Face.Back, vm.state.value.face)
        assertEquals("뒤집기는 저장하지 않는다(시작 저장 1회뿐)", 1, sessions.saveCount)
        vm.onAction(LearnAction.Judge(Verdict.DontKnow))
        assertEquals(Face.Front, vm.state.value.face)
    }

    @Test
    fun `저장 실패면 같은 카드에 머물고 오류를 보인다, 다시 시도하면 판정된다`() = runTest {
        val vm = viewModel()
        sessions.failNextSave = true
        vm.onAction(LearnAction.Judge(Verdict.Know))
        assertEquals(CardId("t-market-1"), vm.state.value.card?.id)
        assertNotNull(vm.state.value.error)
        vm.onAction(LearnAction.Retry)
        assertNull(vm.state.value.error)
        assertEquals(CardId("b01"), vm.state.value.card?.id)
    }

    @Test
    fun `Undo 는 직전 카드로 돌아간다`() = runTest {
        val vm = viewModel()
        vm.onAction(LearnAction.Judge(Verdict.Know))
        vm.onAction(LearnAction.Undo)
        assertEquals(CardId("t-market-1"), vm.state.value.card?.id)
        assertFalse(vm.state.value.canUndo)
    }

    @Test
    fun `장소 목록은 판정이 아니고 이동 효과만 낸다`() = runTest {
        val vm = viewModel()
        vm.onAction(LearnAction.OpenPlaces)
        assertEquals(LearnEffect.OpenPlaces(CardId("t-market-1")), vm.effects.tryReceive().getOrNull())
        assertEquals(0, vm.state.value.decisions)
    }

    @Test
    fun `장소 없는 카드에서 장소 목록 요청은 무시한다 (FR31)`() = runTest {
        val vm = viewModel()
        vm.onAction(LearnAction.Judge(Verdict.Know))
        vm.onAction(LearnAction.OpenPlaces)
        assertNull(vm.effects.tryReceive().getOrNull())
    }

    @Test
    fun `마지막 판정 뒤 끝남 효과`() = runTest {
        val vm = viewModel()
        repeat(3) { vm.onAction(LearnAction.Judge(Verdict.Know)) }
        assertTrue(vm.state.value.finished)
        assertEquals(LearnEffect.Finished, vm.effects.tryReceive().getOrNull())
    }

    @Test
    fun `세션이 없으면 빈 상태`() = runTest {
        val vm = LearnViewModel(InMemoryContentRepository(pack), FakeSessionStore(), JudgeCard(sessions, states, tx, clock), UndoJudgement(sessions, states, tx), onboarding, player, bookmarkStore, setBookmark, pendingStore)
        assertNull(vm.state.value.card)
        assertFalse(vm.state.value.loading)
        assertTrue(vm.state.value.noSession)
    }

    @Test
    fun `다른 곳에서 세션이 바뀌어 지난 입력이 되면 오류가 아니라 새 세션을 보인다 (리뷰 HIGH-3)`() = runTest {
        val vm = viewModel()
        // 다른 화면이 같은 세션에서 판정을 하나 진행했다.
        val s = sessions.current()!!
        JudgeCard(sessions, states, tx, clock)(s.id, s.decisionSeq, Verdict.Know)
        vm.onAction(LearnAction.Judge(Verdict.Know))
        assertNull(vm.state.value.error)
        assertEquals(CardId("b01"), vm.state.value.card?.id)
        assertEquals(1, vm.state.value.decisions)
    }

    /** 다른 탭에서 세션 B 를 시작해 끝냈다. 세션 A 를 보던 이 화면은 B 로 바뀐 사실을 모른다. */
    private suspend fun replacedByFinishedSession() {
        val b = StartSession(sessions, states, tx, SequentialIdGenerator("b"))(SessionSource.Saved, Mode.All, cards.takeLast(1), true) as StartOutcome.Started
        JudgeCard(sessions, states, tx, clock)(b.session.id, 0, Verdict.Know)
    }

    @Test
    fun `QA-01 다른 곳에서 새 세션이 시작돼 끝나면 옛 화면의 판정은 빈 카드가 아니라 돌아갈 길을 보인다`() = runTest {
        val vm = viewModel()
        replacedByFinishedSession()
        vm.onAction(LearnAction.Judge(Verdict.Know))
        val s = vm.state.value
        assertTrue("카드도 결과 이동도 없는 빈 화면이면 안 된다", s.noSession)
        assertNull("남의 세션 결과로 보내지 않는다", vm.effects.tryReceive().getOrNull())
    }

    @Test
    fun `QA-01 화면에 다시 들어오면 세션이 바뀌었는지 확인해 옛 카드를 보이지 않는다`() = runTest {
        val vm = viewModel()
        replacedByFinishedSession()
        vm.onAction(LearnAction.Resync)
        assertTrue(vm.state.value.noSession)
        assertNull(vm.state.value.card)
    }

    @Test
    fun `QA-01 다시 들어왔을 때 같은 세션이 다른 화면에서 끝났으면 결과로 보낸다`() = runTest {
        val vm = viewModel()
        val s = sessions.current()!!
        val judge = JudgeCard(sessions, states, tx, clock)
        judge(s.id, 0, Verdict.Know); judge(s.id, 1, Verdict.Know); judge(s.id, 2, Verdict.Know)
        vm.onAction(LearnAction.Resync)
        assertEquals(LearnEffect.Finished, vm.effects.tryReceive().getOrNull())
    }

    @Test
    fun `QA-01 다시 들어왔을 때 세션이 그대로면 화면을 건드리지 않는다`() = runTest {
        val vm = viewModel()
        vm.onAction(LearnAction.Flip)
        vm.onAction(LearnAction.Resync)
        assertEquals(Face.Back, vm.state.value.face)
        assertEquals(CardId("t-market-1"), vm.state.value.card?.id)
    }

    @Test
    fun `콘텐츠를 읽지 못하면 멈추지 않고 다시 시도로 다시 읽는다 (리뷰 HIGH-4)`() = runTest {
        StartSession(sessions, states, tx, SequentialIdGenerator())(SessionSource.Basics, Mode.All, cards, false)
        var fail = true
        val flaky = object : app.signkorean.domain.content.ContentRepository {
            override suspend fun load() = if (fail) throw java.io.IOException("asset") else pack
        }
        val vm = LearnViewModel(flaky, sessions, JudgeCard(sessions, states, tx, clock), UndoJudgement(sessions, states, tx), onboarding, player, bookmarkStore, setBookmark, pendingStore)
        assertTrue(vm.state.value.loadFailed)
        fail = false
        vm.onAction(LearnAction.Retry)
        assertEquals(CardId("t-market-1"), vm.state.value.card?.id)
    }

    @Test
    fun `끝난 세션으로 들어오면 결과로 보낸다`() = runTest {
        val one = StartSession(sessions, states, tx, SequentialIdGenerator())(SessionSource.Basics, Mode.All, cards.take(1), false) as StartOutcome.Started
        JudgeCard(sessions, states, tx, clock)(one.session.id, 0, Verdict.Know)
        val vm = LearnViewModel(InMemoryContentRepository(pack), sessions, JudgeCard(sessions, states, tx, clock), UndoJudgement(sessions, states, tx), onboarding, player, bookmarkStore, setBookmark, pendingStore)
        assertEquals(LearnEffect.Finished, vm.effects.tryReceive().getOrNull())
    }

    @Test
    fun `콘텐츠에서 사라진 카드면 빈 화면 대신 돌아갈 길을 보인다`() = runTest {
        viewModel()
        val withoutFirst = ContentFixtures.pack(cards = cards.drop(1))
        val vm = LearnViewModel(InMemoryContentRepository(withoutFirst), sessions, JudgeCard(sessions, states, tx, clock), UndoJudgement(sessions, states, tx), onboarding, player, bookmarkStore, setBookmark, pendingStore)
        assertTrue(vm.state.value.noSession)
    }

    @Test
    fun `뒤집어도 저장 오류 안내는 남는다`() = runTest {
        val vm = viewModel()
        sessions.failNextSave = true
        vm.onAction(LearnAction.Judge(Verdict.Know))
        vm.onAction(LearnAction.Flip)
        assertNotNull(vm.state.value.error)
        assertEquals(Face.Back, vm.state.value.face)
    }

    @Test
    fun `같은 카드가 다시 나와도 순번이 바뀌어 화면이 카드를 제자리로 돌린다`() = runTest {
        val vm = viewModel()
        val before = vm.state.value.seq
        vm.onAction(LearnAction.Judge(Verdict.Know))
        vm.onAction(LearnAction.Undo)
        assertEquals(CardId("t-market-1"), vm.state.value.card?.id)
        assertTrue(vm.state.value.seq != before)
    }

    @Test
    fun `처음이면 스와이프 시연을 보이고, 닫으면 기록해 다시 보이지 않는다`() = runTest {
        val fresh = FakeOnboardingStore(coach = false)
        StartSession(sessions, states, tx, SequentialIdGenerator())(SessionSource.Basics, Mode.All, cards, false)
        val vm = LearnViewModel(InMemoryContentRepository(pack), sessions, JudgeCard(sessions, states, tx, clock), UndoJudgement(sessions, states, tx), fresh, player, bookmarkStore, setBookmark, pendingStore)
        assertTrue(vm.state.value.showCoach)
        vm.onAction(LearnAction.DismissCoach)
        assertFalse(vm.state.value.showCoach)
        assertTrue(fresh.coachSeen())
        vm.onAction(LearnAction.Judge(Verdict.Know))
        assertFalse("판정 뒤에도 다시 나오지 않는다", vm.state.value.showCoach)
    }

    @Test
    fun `U-03 판정·Undo 결과를 스크린리더 알림으로 싣는다`() = runTest {
        val vm = viewModel()
        assertNull(vm.state.value.announcement)
        vm.onAction(LearnAction.Judge(Verdict.DontKnow))
        assertEquals(app.signkorean.ui.text.UiText.Res(app.signkorean.R.string.learn_announce_dont_know), vm.state.value.announcement)
        vm.onAction(LearnAction.Undo)
        assertEquals(app.signkorean.ui.text.UiText.Res(app.signkorean.R.string.learn_announce_undo), vm.state.value.announcement)
    }

    @Test
    fun `L-11 발음 듣기는 판정이 아니고 학습 상태를 바꾸지 않는다`() = runTest {
        val vm = viewModel()
        vm.onAction(LearnAction.PlayAudio)
        assertEquals(AudioUi.Playing, vm.state.value.audio)
        assertEquals(1, player.played.size)
        assertEquals(0, vm.state.value.decisions)
        assertEquals(emptyMap<CardId, Any>(), states.all())
        vm.onAction(LearnAction.PlayAudio)
        assertEquals("재생 중 다시 누르면 처음부터", 2, player.played.size)
        player.complete()
        assertEquals(AudioUi.Ready, vm.state.value.audio)
    }

    @Test
    fun `U-12 음성이 없는 카드는 Unavailable 이고 재생을 부르지 않는다`() = runTest {
        val vm = viewModel()
        vm.onAction(LearnAction.Judge(Verdict.Know)) // 다음 카드(b01)는 음성이 없다
        assertEquals(AudioUi.Unavailable, vm.state.value.audio)
        vm.onAction(LearnAction.PlayAudio)
        assertEquals(0, player.played.size)
    }

    @Test
    fun `다른 카드로 넘어가면 재생을 멈춘다`() = runTest {
        val vm = viewModel()
        vm.onAction(LearnAction.PlayAudio)
        vm.onAction(LearnAction.Judge(Verdict.Know))
        assertEquals(app.signkorean.domain.audio.PlaybackState.Idle, player.state.value)
    }

    @Test
    fun `재생 도중 늦게 난 오류는 그 카드를 Audio unavailable 로 바꾼다 (리뷰 M-2)`() = runTest {
        val vm = viewModel()
        vm.onAction(LearnAction.PlayAudio)
        player.failLater()
        assertEquals(AudioUi.Unavailable, vm.state.value.audio)
    }

    @Test
    fun `다른 화면이 튼 음성은 이 화면이 멈추지 않는다`() = runTest {
        val vm = viewModel()
        val other = app.signkorean.domain.content.AudioClip("audio/x.m4a", "s", 1, 900)
        player.play(other)
        vm.onAction(LearnAction.StopAudio)
        assertEquals(app.signkorean.domain.audio.PlaybackState.Playing(other), player.state.value)
    }

    @Test
    fun `북마크는 판정이 아니고 카드를 넘기거나 뒤집지 않는다`() = runTest {
        val vm = viewModel()
        vm.onAction(LearnAction.ToggleBookmark)
        assertTrue(vm.state.value.bookmarked)
        assertEquals(CardId("t-market-1"), vm.state.value.card?.id)
        assertEquals(Face.Front, vm.state.value.face)
        assertEquals(0, vm.state.value.decisions)
        assertTrue(bookmarkStore.contains(CardId("t-market-1")))
        vm.onAction(LearnAction.ToggleBookmark)
        assertFalse(vm.state.value.bookmarked)
        assertFalse(bookmarkStore.contains(CardId("t-market-1")))
    }

    @Test
    fun `무료 한도면 저장하지 않고 안내와 업그레이드 효과`() = runTest {
        (1..5).forEach { bookmarkStore.add(app.signkorean.domain.bookmark.Bookmark(CardId("x$it"), clock.now())) }
        val vm = viewModel()
        vm.onAction(LearnAction.ToggleBookmark)
        assertFalse(vm.state.value.bookmarked)
        assertNotNull(vm.state.value.notice)
        assertEquals(LearnEffect.BookmarkLimit(5, 5), vm.effects.tryReceive().getOrNull())
        assertEquals("B-07: SC21 을 열기 전에 6번째 저장을 보류해 둔다",
            app.signkorean.domain.upgrade.PendingAction.SaveBookmark(CardId("t-market-1")), pendingStore.peek())
    }

    @Test
    fun `저장된 카드로 돌아오면 저장 표시가 켜져 있다`() = runTest {
        bookmarkStore.add(app.signkorean.domain.bookmark.Bookmark(CardId("t-market-1"), clock.now()))
        assertTrue(viewModel().state.value.bookmarked)
    }

    @Test
    fun `P11 북마크 별은 저장에 성공한 뒤에만 채운다 (한도·실패에서 잠깐 채워지지 않는다)`() = runTest {
        (1..5).forEach { bookmarkStore.add(app.signkorean.domain.bookmark.Bookmark(CardId("x$it"), clock.now())) }
        val vm = viewModel()
        val seen = mutableListOf<Boolean>()
        backgroundScope.launch(kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler)) { vm.state.collect { seen += it.bookmarked } }
        vm.onAction(LearnAction.ToggleBookmark)
        assertFalse("한도에서 별이 잠깐 채워졌다: $seen", seen.any { it })
        bookmarkStore.clear()
        bookmarkStore.failNextWrite = true
        vm.onAction(LearnAction.ToggleBookmark)
        assertFalse("실패에서 별이 잠깐 채워졌다: $seen", seen.any { it })
        vm.onAction(LearnAction.ToggleBookmark)
        assertTrue(vm.state.value.bookmarked)
    }

    @Test
    fun `P11 저장 중에 별을 또 누르면 무시한다 (한 번만 저장, 결과는 저장됨)`() = runTest {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        var runs = 0
        val slowTx = object : app.signkorean.domain.learning.TransactionRunner {
            override suspend fun <T> run(block: suspend () -> T): T {
                runs++
                gate.await()
                return block()
            }
        }
        val started = StartSession(sessions, states, tx, SequentialIdGenerator())(SessionSource.Basics, Mode.All, cards, false)
        assertTrue(started is StartOutcome.Started)
        val slowSet = app.signkorean.domain.bookmark.SetBookmark(bookmarkStore, slowTx, { entitlement }, clock)
        val vm = LearnViewModel(InMemoryContentRepository(pack), sessions, JudgeCard(sessions, states, tx, clock), UndoJudgement(sessions, states, tx), onboarding, player, bookmarkStore, slowSet, pendingStore)
        vm.onAction(LearnAction.ToggleBookmark)
        vm.onAction(LearnAction.ToggleBookmark)
        assertFalse("저장이 끝나기 전에는 별이 그대로", vm.state.value.bookmarked)
        gate.complete(Unit)
        assertEquals(1, runs)
        assertTrue(vm.state.value.bookmarked)
        assertTrue(bookmarkStore.contains(CardId("t-market-1")))
    }
}
