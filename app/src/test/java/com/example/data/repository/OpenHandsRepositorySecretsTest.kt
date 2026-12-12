package com.example.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Pins the secret write path: the cloud API only accepts scope "personal" or
 * "organization", and rejects anything else with a 422.
 */
@RunWith(RobolectricTestRunner::class)
class OpenHandsRepositorySecretsTest {

    private lateinit var server: MockWebServer
    private lateinit var database: AppDatabase
    private lateinit var repository: OpenHandsRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = OpenHandsRepository(context, database)
        repository.updateConfig("cloud-key", server.url("/").toString())
    }

    @After
    fun tearDown() {
        database.close()
        server.shutdown()
    }

    @Test
    fun `create secret posts a personal scope to the cloud secrets endpoint`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"message":"Secret created successfully"}"""))

        val result = repository.createSecret("QA_TEMP", "value", null)

        assertTrue("call failed: ${result.exceptionOrNull()}", result.isSuccess)
        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("/api/v1/secrets", recorded.path)
        val body = JSONObject(recorded.body.readUtf8())
        assertEquals("QA_TEMP", body.getString("name"))
        assertEquals("value", body.getString("value"))
        assertEquals("personal", body.getString("scope"))
    }
}
