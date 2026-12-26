package nerd.tuxmobil.fahrplan.congress.repositories

import android.content.ContentValues
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import info.metadude.android.eventfahrplan.database.models.Favorite
import info.metadude.android.eventfahrplan.database.repositories.FavoritesDatabaseRepository
import info.metadude.android.eventfahrplan.database.repositories.SessionsDatabaseRepository
import kotlinx.coroutines.test.runTest
import nerd.tuxmobil.fahrplan.congress.TestExecutionContext
import nerd.tuxmobil.fahrplan.congress.favoritesimport.FavoritesImportResult.Imported
import nerd.tuxmobil.fahrplan.congress.favoritesimport.FavoritesImportResult.ScheduleNotLoaded
import nerd.tuxmobil.fahrplan.congress.models.ScheduleData
import nerd.tuxmobil.fahrplan.congress.preferences.SettingsRepository
import nerd.tuxmobil.fahrplan.congress.preferences.SharedPreferencesRepository
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import info.metadude.android.eventfahrplan.database.models.Session as SessionDatabaseModel
import nerd.tuxmobil.fahrplan.congress.models.Session as SessionAppModel

/**
 * Covers the schedule favorites filter and [AppRepository.importFavorites].
 */
class AppRepositoryFavoritesTest {

    private val databaseSessions = listOf(
        SessionDatabaseModel(sessionId = "a1", dayIndex = 1, roomName = "Room A"),
        SessionDatabaseModel(sessionId = "b1", dayIndex = 1, roomName = "Room B"),
        SessionDatabaseModel(sessionId = "b2", dayIndex = 1, roomName = "Room B"),
        SessionDatabaseModel(sessionId = "canceled", dayIndex = 1, roomName = "Room B", changedIsCanceled = true),
    )
    private val favoritesDatabaseRepository = FakeFavoritesDatabaseRepository()

    @Nested
    inner class FavoritesFilter {

        @Test
        fun `loadUncanceledSessionsForDayIndex returns all sessions if the filter is disabled`() {
            favoritesDatabaseRepository.favoriteIds += "b2"
            val scheduleData = createRepository(filterEnabled = false).loadUncanceledSessionsForDayIndex()
            assertThat(scheduleData.toSessionIdsByRoom()).containsExactly("Room A", listOf("a1"), "Room B", listOf("b1", "b2"))
            assertThat(scheduleData.hasHiddenSessions).isFalse()
        }

        @Test
        fun `loadUncanceledSessionsForDayIndex returns favorites and their rooms only if the filter is enabled`() {
            favoritesDatabaseRepository.favoriteIds += "b2"
            val scheduleData = createRepository(filterEnabled = true).loadUncanceledSessionsForDayIndex()
            assertThat(scheduleData.toSessionIdsByRoom()).containsExactly("Room B", listOf("b2"))
            assertThat(scheduleData.hasHiddenSessions).isTrue()
        }

        @Test
        fun `loadUncanceledSessionsForDayIndex does not report hidden sessions for a day without sessions`() {
            val repository = createRepository(filterEnabled = true, sessions = emptyList())
            assertThat(repository.loadUncanceledSessionsForDayIndex()).isEqualTo(ScheduleData(1, emptyList()))
        }

        @Test
        fun `uncanceledSessionsForDayIndex emits when the filter is toggled and when a favorite is removed`() = runTest {
            favoritesDatabaseRepository.favoriteIds += "a1"
            val repository = createRepository(filterEnabled = false)
            repository.uncanceledSessionsForDayIndex.test {
                assertThat(awaitItem().allSessions.map { it.sessionId }).containsExactly("a1", "b1", "b2")

                repository.updateScheduleFavoritesFilterEnabled(true)
                assertThat(awaitItem().allSessions.map { it.sessionId }).containsExactly("a1")

                repository.deleteFavorites("a1")
                assertThat(awaitItem()).isEqualTo(ScheduleData(1, emptyList(), hasHiddenSessions = true))
            }
        }

    }

    @Nested
    inner class ImportFavorites {

        @Test
        fun `importFavorites adds favorites and keeps existing ones`() {
            favoritesDatabaseRepository.favoriteIds += listOf("a1", "b1")
            val result = createRepository().importFavorites(setOf("b1", "b2", "canceled", "unknown"))
            assertThat(result).isEqualTo(Imported(newCount = 1, alreadyFavoriteCount = 1, notFoundCount = 2))
            assertThat(favoritesDatabaseRepository.favoriteIds).containsExactly("a1", "b1", "b2")
        }

        @Test
        fun `importFavorites does not change favorites when the same sessions are imported again`() {
            val repository = createRepository()
            repository.importFavorites(setOf("a1", "b2"))
            val result = repository.importFavorites(setOf("a1", "b2"))
            assertThat(result).isEqualTo(Imported(newCount = 0, alreadyFavoriteCount = 2, notFoundCount = 0))
            assertThat(favoritesDatabaseRepository.favoriteIds).containsExactly("a1", "b2")
        }

        @Test
        fun `importFavorites returns ScheduleNotLoaded if there are no sessions`() {
            val result = createRepository(sessions = emptyList()).importFavorites(setOf("a1"))
            assertThat(result).isEqualTo(ScheduleNotLoaded)
            assertThat(favoritesDatabaseRepository.favoriteIds).isEmpty()
        }

        @Test
        fun `importFavorites updates the filtered schedule`() = runTest {
            val repository = createRepository(filterEnabled = true)
            repository.uncanceledSessionsForDayIndex.test {
                assertThat(awaitItem().allSessions).isEmpty()
                repository.importFavorites(setOf("b1"))
                assertThat(awaitItem().allSessions.map { it.sessionId }).containsExactly("b1")
            }
        }

    }

    private fun ScheduleData.toSessionIdsByRoom() =
        roomDataList.associate { room -> room.roomName to room.sessions.map(SessionAppModel::sessionId) }

    private fun createRepository(
        filterEnabled: Boolean = false,
        sessions: List<SessionDatabaseModel> = databaseSessions,
    ): AppRepository {
        var isFilterEnabled = filterEnabled
        AppRepository.initialize(
            context = mock(),
            logging = mock(),
            executionContext = TestExecutionContext,
            databaseScope = DatabaseScope.of(TestExecutionContext, mock()),
            networkScope = mock(),
            okHttpClient = mock(),
            alarmsDatabaseRepository = mock(),
            sessionsDatabaseRepository = mock<SessionsDatabaseRepository> {
                on { querySessionsOrderedByDateUtc() } doReturn sessions
                on { querySessionsForDayIndexOrderedByDateUtc(any()) } doReturn sessions
            },
            favoritesDatabaseRepository = favoritesDatabaseRepository,
            metaDatabaseRepository = mock(),
            scheduleNetworkRepository = mock(),
            engelsystemRepository = mock(),
            sharedPreferencesRepository = mock<SharedPreferencesRepository> {
                on { getDisplayDayIndex() } doReturn 1
            },
            settingsRepository = mock<SettingsRepository> {
                on { isScheduleFavoritesFilterEnabled() } doAnswer { isFilterEnabled }
                on { setScheduleFavoritesFilter(any()) } doAnswer { isFilterEnabled = it.getArgument(0) }
            },
            sessionsTransformer = SessionsTransformer(object : RoomProvider {
                override val prioritizedRooms: List<String> = emptyList()
                override val deprioritizedRooms: List<String> = emptyList()
            }),
        )
        return AppRepository
    }

}

private class FakeFavoritesDatabaseRepository : FavoritesDatabaseRepository {

    val favoriteIds = mutableSetOf<String>()

    override fun update(values: ContentValues, sessionId: String): Long {
        favoriteIds += sessionId
        return 0L
    }

    override fun query() = favoriteIds.map { Favorite(sessionId = it, isFavorite = true) }

    override fun queryBySessionId(sessionId: String) = query().singleOrNull { it.sessionId == sessionId }

    override fun delete(sessionIds: Set<String>): Int {
        favoriteIds -= sessionIds
        return sessionIds.size
    }

    override fun deleteAll(): Int = delete(favoriteIds.toSet())

}
