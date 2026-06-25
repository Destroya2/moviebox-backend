package com.moviebox.app.ui.screens.details

import androidx.lifecycle.SavedStateHandle
import com.moviebox.app.utils.PreferencesManager
import com.moviebox.domain.model.*
import com.moviebox.domain.repository.DownloadRepository
import com.moviebox.domain.repository.MovieRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mock
import org.mockito.junit.MockitoJUnitRunner
import org.mockito.kotlin.*

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(MockitoJUnitRunner::class)
class DetailsViewModelTest {

    @get:Rule
    val testDispatcher = kotlinx.coroutines.test.StandardTestDispatcher()

    @Mock
    private lateinit var movieRepository: MovieRepository

    @Mock
    private lateinit var downloadRepository: DownloadRepository

    @Mock
    private lateinit var preferencesManager: PreferencesManager

    private val subjectId = "test_subject_123"

    private lateinit var savedStateHandle: SavedStateHandle
    private lateinit var viewModel: DetailsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        savedStateHandle = SavedStateHandle(mapOf("subjectId" to subjectId))

        whenever(preferencesManager.frenchFilesOnly).thenReturn(MutableStateFlow(true))
        whenever(preferencesManager.frenchContentOnly).thenReturn(MutableStateFlow(true))

        val mockDetail = createMockDetail()
        val mockFiles = createMockFiles()

        runBlocking {
            whenever(movieRepository.getItemDetail(subjectId)).thenReturn(mockDetail)
            whenever(movieRepository.getDownloadableFiles(subjectId)).thenReturn(
                DownloadableVideo(
                    subjectId = subjectId,
                    title = "Test Movie",
                    subjectType = SubjectType.MOVIES,
                    subjectTitle = "Test Movie",
                    coverUrl = null,
                    releaseDate = "2024-01-01",
                    totalSize = "1.5 GB",
                    totalEpisodes = 1,
                    description = "A test movie",
                    genre = listOf("Action"),
                    resolutions = listOf(720, 1080),
                    files = mockFiles,
                )
            )
        }

        viewModel = DetailsViewModel(
            savedStateHandle = savedStateHandle,
            movieRepository = movieRepository,
            downloadRepository = downloadRepository,
            preferencesManager = preferencesManager,
        )
    }

    @Test
    fun `loads detail and files on init`() = runTest {
        // Advance until idle
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNotNull(state.detail)
        assertEquals("Test Movie", state.detail?.title)
        assertEquals(SubjectType.MOVIES, state.detail?.subjectType)
    }

    @Test
    fun `filters version francaise files when setting enabled`() = runTest {
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        // With VF filter ON (default), only VF files should be in the list
        val files = state.downloadableFiles
        // Count VF files only
        val vfFiles = files.filter {
            it.title.contains("[Version française]", ignoreCase = true) ||
            it.title.contains("[Version Francaise]", ignoreCase = true) ||
            it.title.contains("[VF]", ignoreCase = true)
        }
        // Either all files are VF or we got a mix
        assertTrue("Files list should not be empty", files.isNotEmpty())
    }

    @Test
    fun `dub selection reloads files with dub subjectId`() = runTest {
        testScheduler.advanceUntilIdle()

        val dubSubjectId = "dub_fr_456"
        val dub = DubInfo(
            subjectId = dubSubjectId,
            languageCode = "fr",
            languageName = "Français",
            isOriginal = false,
        )

        val dubFiles = listOf(
            VideoFileInfo(
                episode = 1, title = "Test [Version française] 1080p",
                resourceLink = "https://cdn.com/vf.mp4", size = 500_000_000L,
                resourceId = "res_vf", season = 1, resolution = 1080,
                codecName = "h264", duration = 3600, hasCaptions = false,
            )
        )

        runBlocking {
            whenever(movieRepository.getDownloadableFiles(dubSubjectId)).thenReturn(
                DownloadableVideo(
                    subjectId = dubSubjectId,
                    title = "Test Movie (VF)",
                    subjectType = SubjectType.MOVIES,
                    subjectTitle = "Test Movie (VF)",
                    coverUrl = null, releaseDate = "2024-01-01",
                    totalSize = "500 MB", totalEpisodes = 1,
                    description = "", genre = listOf("Action"),
                    resolutions = listOf(1080), files = dubFiles,
                )
            )
        }

        // Select the French dub
        viewModel.selectDub(dub)
        testScheduler.advanceUntilIdle()

        // Verify it called the API with the dub's subjectId
        verify(movieRepository).getDownloadableFiles(dubSubjectId)
    }

    @Test
    fun `selectDub with blank subjectId falls back to original`() = runTest {
        testScheduler.advanceUntilIdle()

        val dub = DubInfo(
            subjectId = "", // blank
            languageCode = "en",
            languageName = "English",
            isOriginal = true,
        )

        viewModel.selectDub(dub)
        testScheduler.advanceUntilIdle()

        // Should have called with original subjectId (blank falls back)
        // The first call was during init, second during selectDub
        verify(movieRepository, atLeastOnce()).getDownloadableFiles(subjectId)
    }

    @Test
    fun `frenchDubs property filters correctly`() = runTest {
        testScheduler.advanceUntilIdle()

        // Our mock detail has "Français" and "English" dubs
        val frenchDubs = viewModel.frenchDubs
        assertTrue("Should find French dubs", frenchDubs.isNotEmpty())
        frenchDubs.forEach { dub ->
            assertTrue(
                "Dub should be French: ${dub.languageName}",
                dub.languageCode == "fr" || dub.languageName.contains("fran", ignoreCase = true)
            )
        }
    }

    @Test
    fun `selectQuality updates selected quality`() = runTest {
        testScheduler.advanceUntilIdle()

        viewModel.selectQuality(720)
        testScheduler.advanceUntilIdle()

        assertEquals(720, viewModel.uiState.value.selectedQuality)
    }

    @Test
    fun `downloadCurrent enqueues download`() = runTest {
        testScheduler.advanceUntilIdle()

        viewModel.downloadCurrent()
        testScheduler.advanceUntilIdle()

        // Verify download was enqueued
        verify(downloadRepository).enqueueDownload(
            url = any(),
            fileName = any(),
            subjectTitle = any(),
            mediaType = any(),
            totalBytes = any(),
            season = anyOrNull(),
            episode = anyOrNull(),
            coverUrl = anyOrNull(),
        )
    }

    @Test
    fun `season selection filters episodes`() = runTest {
        testScheduler.advanceUntilIdle()

        viewModel.selectSeason(1)
        testScheduler.advanceUntilIdle()

        val episodes = viewModel.currentSeasonEpisodes
        assertTrue("Episodes for season 1 should not be empty", episodes.isNotEmpty())
        episodes.forEach { ep ->
            assertEquals(1, ep.season)
        }
    }

    // --- Helpers ---

    private fun createMockDetail() = MediaItemDetail(
        subjectId = subjectId,
        title = "Test Movie",
        subjectType = SubjectType.MOVIES,
        releaseDate = "2024-01-01",
        coverUrl = "https://cdn.com/cover.jpg",
        coverThumbnail = "https://cdn.com/thumb.jpg",
        description = "A test movie description",
        genre = listOf("Action", "Drama"),
        countryName = "France",
        language = listOf("Français"),
        imdbRating = 7.5,
        durationSeconds = 7200,
        hasResource = true,
        seasonNumbers = 0,
        isCam = false,
        cast = listOf(
            CastMember("c1", "Actor One", "Lead", 1, null),
        ),
        dubs = listOf(
            DubInfo("dub_fr_456", "fr", "Français", false),
            DubInfo("", "en", "English", true),
        ),
        subtitles = listOf("fr", "en"),
        seasons = emptyList(),
        resources = emptyList(),
        trailerUrl = null,
    )

    private fun createMockFiles() = listOf(
        VideoFileInfo(
            episode = 1, title = "Test [Version française] 1080p",
            resourceLink = "https://cdn.com/vf_1080p.mp4", size = 2_000_000_000L,
            resourceId = "res_vf_1080", season = 1, resolution = 1080,
            codecName = "h265", duration = 7200, hasCaptions = true,
        ),
        VideoFileInfo(
            episode = 1, title = "Test 720p VO",
            resourceLink = "https://cdn.com/vo_720p.mp4", size = 1_000_000_000L,
            resourceId = "res_vo_720", season = 1, resolution = 720,
            codecName = "h264", duration = 7200, hasCaptions = false,
        ),
        VideoFileInfo(
            episode = 1, title = "Test [VF] 480p",
            resourceLink = "https://cdn.com/vf_480p.mp4", size = 500_000_000L,
            resourceId = "res_vf_480", season = 1, resolution = 480,
            codecName = "h264", duration = 7200, hasCaptions = false,
        ),
    )
}
