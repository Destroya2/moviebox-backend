package com.moviebox.data.mapper

import com.moviebox.data.remote.dto.*
import com.moviebox.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class DtoMappersTest {

    @Test
    fun `SubjectDto maps to MediaItem correctly`() {
        val dto = SubjectDto(
            subjectId = "1234567890123456789",
            title = "Test Movie",
            subjectType = 1,
            releaseDate = "2024-06-15",
            cover = ImageDto(url = "https://cdn.com/cover.jpg", thumbnail = "https://cdn.com/thumb.jpg"),
            genre = "Action, Drama",
            description = "A test movie description",
            countryName = "United States",
            language = "English, French",
            imdbRatingValue = "8.5",
            durationSeconds = 7200,
            hasResource = true,
        )

        val result = dto.toDomain()

        assertEquals("1234567890123456789", result.subjectId)
        assertEquals("Test Movie", result.title)
        assertEquals(SubjectType.MOVIES, result.subjectType)
        assertEquals("2024-06-15", result.releaseDate)
        assertEquals("https://cdn.com/cover.jpg", result.coverUrl)
        assertEquals("https://cdn.com/thumb.jpg", result.coverThumbnail)
        assertEquals(listOf("Action", "Drama"), result.genre)
        assertEquals("United States", result.countryName)
        assertEquals(listOf("English", "French"), result.language)
        assertEquals(8.5, result.imdbRating, 0.01)
        assertEquals(7200, result.durationSeconds)
        assertTrue(result.hasResource)
        assertFalse(result.isCam)
    }

    @Test
    fun `SubjectDto with empty genre returns empty list`() {
        val dto = SubjectDto(subjectId = "1", title = "Test", genre = "")
        assertEquals(emptyList<String>(), dto.toDomain().genre)
    }

    @Test
    fun `SubjectDto type UNKNOWN mapped correctly`() {
        val dto = SubjectDto(subjectId = "1", title = "Test", subjectType = 999)
        assertEquals(SubjectType.UNKNOWN, dto.toDomain().subjectType)
    }

    @Test
    fun `ItemDetailDataDto maps all fields`() {
        val dto = ItemDetailDataDto(
            subjectId = "123",
            title = "Detail Movie",
            subjectType = 1,
            releaseDate = "2023-01-01",
            cover = ImageDto(url = "https://cdn.com/detail.jpg"),
            genre = "Comedy",
            description = "Detail description",
            countryName = "France",
            language = "French",
            imdbRatingValue = "7.2",
            durationSeconds = 5400,
            hasResource = true,
            staffList = listOf(
                StaffDto(staffId = "s1", staffType = 1, name = "John Doe", character = "Lead", avatarUrl = "https://cdn.com/actor.jpg"),
            ),
            dubs = listOf(
                DubDto(lanName = "English", lanCode = "en", original = true),
                DubDto(lanName = "French", lanCode = "fr", original = false),
            ),
            resourceDetectors = listOf(
                ResourceDetectorDto(
                    type = 1,
                    totalEpisode = 1,
                    totalSize = "5000000",
                    uploadTime = "2024-01-01",
                    uploadBy = "uploader",
                    resourceLink = "https://cdn.com/video.mp4",
                    source = "source1",
                    resourceId = "r1",
                    codecName = "h265",
                    resolutionList = listOf(
                        ResolutionDto(episode = 1, resourceLink = "https://cdn.com/720.mp4", size = 2000000L, resolution = 720, se = 1),
                        ResolutionDto(episode = 1, resourceLink = "https://cdn.com/1080.mp4", size = 5000000L, resolution = 1080, se = 1),
                    ),
                ),
            ),
        )

        val result = dto.toDomain()

        assertEquals("Detail Movie", result.title)
        assertEquals(SubjectType.MOVIES, result.subjectType)
        assertEquals(1, result.cast.size)
        assertEquals("John Doe", result.cast[0].name)
        assertEquals(2, result.dubs.size)
        assertTrue(result.dubs[0].isOriginal)
        assertEquals("fr", result.dubs[1].languageCode)
        assertEquals(1, result.resources.size)
        assertEquals(2, result.resources[0].resolutions.size)
    }

    @Test
    fun `ResourceDataDto maps to DownloadableVideo`() {
        val dto = ResourceDataDto(
            subjectId = "123",
            subjectType = 1,
            subjectTitle = "Test Movie",
            cover = ImageDto(url = "https://cdn.com/cover.jpg"),
            releaseDate = "2024-01-01",
            totalSize = "1.5GB",
            totalEpisode = 1,
            description = "Test description",
            genre = "Action",
            collectionResolutions = listOf(
                CollectionResolutionDto(resolution = 720, epNum = 1),
                CollectionResolutionDto(resolution = 1080, epNum = 1),
            ),
            list = listOf(
                VideoFileDto(title = "Test 720p", resourceLink = "https://cdn.com/720.mp4", size = 2000000L, resolution = 720, se = 1, ep = 1),
                VideoFileDto(title = "Test 1080p", resourceLink = "https://cdn.com/1080.mp4", size = 5000000L, resolution = 1080, se = 1, ep = 1),
            ),
        )

        val result = dto.toDomain()

        assertEquals("Test Movie", result.subjectTitle)
        assertEquals(listOf(720, 1080), result.resolutions)
        assertEquals(2, result.files.size)
        assertEquals(720, result.files[0].resolution)
        assertEquals(5000000L, result.files[1].size)
    }

    @Test
    fun `CaptionDto maps correctly`() {
        val dto = CaptionDto(id = "c1", lan = "fr", lanName = "French", url = "https://cdn.com/sub.srt", size = 5000, delay = 0)

        val result = dto.toDomain()

        assertEquals("fr", result.languageCode)
        assertEquals("French", result.languageName)
        assertEquals("https://cdn.com/sub.srt", result.url)
        assertEquals(5000, result.size)
    }

    @Test
    fun `SeasonDto maps correctly`() {
        val dto = SeasonDto(se = 1, maxEp = 10, allEp = "1-10",
            resolutions = listOf(SeasonResolutionDto(resolution = 720, epNum = 10)))

        val result = dto.toDomain()

        assertEquals(1, result.seasonNumber)
        assertEquals(10, result.maxEpisodes)
        assertEquals("1-10", result.episodeRange)
        assertEquals(listOf(720), result.resolutions)
    }

    @Test
    fun `SubjectType fromValue works for all values`() {
        assertEquals(SubjectType.ALL, SubjectType.fromValue(0))
        assertEquals(SubjectType.MOVIES, SubjectType.fromValue(1))
        assertEquals(SubjectType.TV_SERIES, SubjectType.fromValue(2))
        assertEquals(SubjectType.EDUCATION, SubjectType.fromValue(5))
        assertEquals(SubjectType.MUSIC, SubjectType.fromValue(6))
        assertEquals(SubjectType.ANIME, SubjectType.fromValue(7))
        assertEquals(SubjectType.UNKNOWN, SubjectType.fromValue(999))
    }

    @Test
    fun `DubDto maps to DubInfo with subjectId`() {
        val dto = DubDto(
            subjectId = "dub_fr_123",
            lanName = "Français",
            lanCode = "fr",
            original = false,
        )

        val result = dto.toDomain()

        assertEquals("dub_fr_123", result.subjectId)
        assertEquals("fr", result.languageCode)
        assertEquals("Français", result.languageName)
        assertFalse(result.isOriginal)
    }

    @Test
    fun `DubDto with blank subjectId still maps`() {
        val dto = DubDto(
            subjectId = "",
            lanName = "Original (VO)",
            lanCode = "en",
            original = true,
        )

        val result = dto.toDomain()

        assertEquals("", result.subjectId)
        assertTrue(result.isOriginal)
    }

    @Test
    fun `VideoFileDto title with version francaise preserved`() {
        val dto = VideoFileDto(
            title = "Forrest Gump 1994 [Version française] 1080p",
            resourceLink = "https://cdn.com/vf.mp4",
            size = 2_000_000_000L,
            resourceId = "res_vf",
            se = 0,
            ep = 0,
            resolution = 1080,
            codecName = "h265",
            duration = 8500,
        )

        val result = dto.toDomain()

        assertTrue(
            "Title should contain [Version française]",
            result.title.contains("[Version française]", ignoreCase = true)
        )
        assertEquals(1080, result.resolution)
    }
}
