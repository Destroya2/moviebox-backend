package com.moviebox.app.ui.screens.search

import com.moviebox.app.utils.PreferencesManager
import com.moviebox.data.local.dao.SearchHistoryDao
import com.moviebox.data.local.entity.SearchHistoryEntity
import com.moviebox.domain.model.MediaItem
import com.moviebox.domain.model.PagedResult
import com.moviebox.domain.model.SubjectType
import com.moviebox.domain.repository.MovieRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.*
import org.mockito.kotlin.any
import org.mockito.kotlin.eq

class SearchViewModelTest {

    private lateinit var repository: MovieRepository
    private lateinit var searchHistoryDao: SearchHistoryDao
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var viewModel: SearchViewModel
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        repository = mock()
        searchHistoryDao = mock()
        preferencesManager = mock()
        `when`(searchHistoryDao.getRecentSearches()).thenReturn(flowOf(emptyList()))
        `when`(preferencesManager.frenchContentOnly).thenReturn(MutableStateFlow(false))
        viewModel = SearchViewModel(repository, searchHistoryDao, preferencesManager)
    }

    @After
    fun cleanup() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state is empty`() = runTest {
        assertEquals("", viewModel.uiState.value.query)
        assertTrue(viewModel.uiState.value.results.isEmpty())
        assertFalse(viewModel.uiState.value.isSearching)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun `query change updates state`() = runTest {
        viewModel.onQueryChanged("Avatar")
        assertEquals("Avatar", viewModel.uiState.value.query)
    }

    @Test
    fun `search calls repository and updates results`() = runTest {
        val items = listOf(
            MediaItem("1", "Avatar", SubjectType.MOVIES, "2009", null, null,
                "A film", listOf("Sci-Fi"), "US", listOf("English"), 7.8, 12000,
                true, 0, false),
        )
        `when`(repository.search(eq("Avatar"), any(), eq(1), any()))
            .thenReturn(PagedResult(items, 1, false, 1))

        viewModel.search("Avatar")
        advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.results.size)
        assertEquals("Avatar", viewModel.uiState.value.results[0].title)
        assertFalse(viewModel.uiState.value.isSearching)
    }

    @Test
    fun `search with french title returns results`() = runTest {
        val items = listOf(
            MediaItem("2", "Intouchables", SubjectType.MOVIES, "2011", null, null,
                "", listOf("Comedy"), "France", listOf("Français"), 8.5, 8000,
                true, 0, false),
        )
        `when`(repository.search(eq("Intouchables"), any(), eq(1), any()))
            .thenReturn(PagedResult(items, 1, false, 1))

        viewModel.search("Intouchables")
        advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.results.size)
        assertEquals("Intouchables", viewModel.uiState.value.results[0].title)
    }

    @Test
    fun `search handles error gracefully`() = runTest {
        `when`(repository.search(any(), any(), any(), any()))
            .thenThrow(RuntimeException("API Error"))

        viewModel.search("Test")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isSearching)
        assertEquals("API Error", viewModel.uiState.value.error)
    }

    @Test
    fun `clearSearch resets query and results`() = runTest {
        viewModel.onQueryChanged("Test")

        viewModel.clearSearch()
        assertEquals("", viewModel.uiState.value.query)
        assertTrue(viewModel.uiState.value.results.isEmpty())
    }

    @Test
    fun `loadMore paginates results`() = runTest {
        val page1 = listOf(
            MediaItem("1", "Film 1", SubjectType.MOVIES, "2024", null, null, "", emptyList(), "", emptyList(), 0.0, 0, false, 0, false),
        )
        val page2 = listOf(
            MediaItem("2", "Film 2", SubjectType.MOVIES, "2024", null, null, "", emptyList(), "", emptyList(), 0.0, 0, false, 0, false),
        )
        `when`(repository.search(eq("films"), any(), eq(1), any()))
            .thenReturn(PagedResult(page1, 1, true, 10))
        `when`(repository.search(eq("films"), any(), eq(2), any()))
            .thenReturn(PagedResult(page2, 2, false, 10))

        viewModel.search("films")
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.results.size)

        viewModel.loadMore()
        advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.results.size)
        assertFalse(viewModel.uiState.value.hasMore)
    }
}
