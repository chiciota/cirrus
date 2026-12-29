package io.github.chiciota.cirrus.data.repository

import io.github.chiciota.cirrus.data.local.SettingsRepositoryTest.InMemoryPreferencesDataStore
import io.github.chiciota.cirrus.data.local.SettingsRepository
import io.github.chiciota.cirrus.data.remote.github.GitHubApi
import io.github.chiciota.cirrus.data.remote.github.GitHubReleaseDto
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateRepositoryTest {

    private var now = 1_798_558_300_000L
    private val clock = object : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?): Clock = this
        override fun instant(): Instant = Instant.ofEpochMilli(now)
    }

    @Test
    fun aRealReleaseReplyIsRead() {
        val captured = requireNotNull(
            javaClass.classLoader?.getResource("fixtures/github_latest_release.json"),
        ).readText()

        val release = Json { ignoreUnknownKeys = true }.decodeFromString<GitHubReleaseDto>(captured)

        assertEquals("0.0.4", release.tagName)
    }

    @Test
    fun gitHubIsAskedAtMostOnceADay() = runTest {
        val api = FakeApi("v1.0.0")
        val repository = repository(api)

        repeat(3) { repository.checkIfDue() }
        now += DAY - 1
        repository.checkIfDue()
        assertEquals(1, api.requests)

        now += 1
        repository.checkIfDue()
        assertEquals(2, api.requests)
    }

    @Test
    fun aFailureIsQuietAndAlsoCountsForTheDay() = runTest {
        val api = FakeApi(tag = null)
        val repository = repository(api)

        repeat(2) { repository.checkIfDue() }

        assertEquals(1, api.requests)
        assertNull(repository.availableUpdate.first())
    }

    @Test
    fun onlyANewerVersionIsAnnounced() = runTest {
        val api = FakeApi("v1.0.0")
        val repository = repository(api)
        repository.checkIfDue()
        assertNull(repository.availableUpdate.first())

        now += DAY
        api.tag = "v1.0.1"
        repository.checkIfDue()

        assertEquals(AvailableUpdate("1.0.1", isDismissed = false), repository.availableUpdate.first())
    }

    @Test
    fun aDismissedVersionStaysQuietUntilTheNextOne() = runTest {
        val api = FakeApi("v1.0.1")
        val repository = repository(api)
        repository.checkIfDue()
        repository.dismiss()
        assertEquals(true, repository.availableUpdate.first()?.isDismissed)

        now += DAY
        api.tag = "v1.1.0"
        repository.checkIfDue()

        assertEquals(AvailableUpdate("1.1.0", isDismissed = false), repository.availableUpdate.first())
    }

    @Test
    fun turnedOffMeansNoRequestAndNoNote() = runTest {
        val api = FakeApi("v1.0.1")
        val store = InMemoryPreferencesDataStore()
        val settings = SettingsRepository(store)
        val repository = UpdateRepository(api, store, settings, clock, INSTALLED)
        repository.checkIfDue()
        settings.setUpdateCheck(false)
        now += DAY
        repository.checkIfDue()

        assertEquals(1, api.requests)
        assertNull(repository.availableUpdate.first())
    }

    private fun repository(api: GitHubApi): UpdateRepository {
        val store = InMemoryPreferencesDataStore()
        return UpdateRepository(api, store, SettingsRepository(store), clock, INSTALLED)
    }

    private class FakeApi(var tag: String?) : GitHubApi {
        var requests = 0

        override suspend fun getLatestRelease(): GitHubReleaseDto {
            requests++
            return GitHubReleaseDto(tag ?: throw IOException("404"))
        }
    }

    private companion object {
        const val DAY = 24L * 60L * 60L * 1_000L
        const val INSTALLED = "1.0.0"
    }
}
