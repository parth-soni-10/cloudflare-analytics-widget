package dev.parthsoni.cfwidget

import dev.parthsoni.cfwidget.data.ApiFormatException
import dev.parthsoni.cfwidget.data.CloudflareJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fixed sample payloads in the shapes verified against the live Cloudflare API. */
class CloudflareJsonTest {

    @Test
    fun cleanHostRemovesRumPatternWrapping() {
        assertEquals("contenttrackerdashboard.pages.dev", CloudflareJson.cleanHost("(contenttrackerdashboard.pages.dev)$"))
        assertEquals("example.com", CloudflareJson.cleanHost("^example.com$"))
        assertEquals("terralensearth.pages.dev", CloudflareJson.cleanHost("terralensearth.pages.dev"))
        assertEquals("example.org", CloudflareJson.cleanHost("  (example.org)$  "))
    }

    @Test
    fun parseAccountsReadsIds() {
        val body = """{"success":true,"errors":[],"result":[{"id":"acc-one","name":"A"},{"id":"acc-two","name":"B"}]}"""
        assertEquals(listOf("acc-one", "acc-two"), CloudflareJson.parseAccounts(body))
    }

    @Test(expected = ApiFormatException::class)
    fun parseAccountsRejectsUnsuccessfulResponse() {
        CloudflareJson.parseAccounts("""{"success":false,"errors":[{"message":"Invalid token"}],"result":null}""")
    }

    @Test(expected = ApiFormatException::class)
    fun parseAccountsRejectsEmptyList() {
        CloudflareJson.parseAccounts("""{"success":true,"result":[]}""")
    }

    @Test
    fun parseSitesReadsTagAndCleanedHost() {
        val body = """
            {"success":true,"result":[
              {"site_tag":"tag-b","host":"(gamehours.pages.dev)$","auto_install":false},
              {"site_tag":"tag-a","host":"terralensearth.pages.dev","auto_install":false},
              {"site_tag":"tag-a","host":"(terralensearth.pages.dev)$"}
            ]}
        """.trimIndent()
        val sites = CloudflareJson.parseSites(body)
        assertEquals(2, sites.size)
        assertEquals("tag-b", sites[0].siteTag)
        assertEquals("gamehours.pages.dev", sites[0].host)
        assertEquals("https://terralensearth.pages.dev", sites[1].url)
    }

    @Test(expected = ApiFormatException::class)
    fun parseSitesRejectsEntryWithoutHost() {
        CloudflareJson.parseSites("""{"success":true,"result":[{"site_tag":"tag-a","host":""}]}""")
    }

    @Test
    fun parseRowsReadsPageViewsAndVisits() {
        val body = """
            {"data":{"viewer":{"accounts":[{"rumPageloadEventsAdaptiveGroups":[
              {"count":12,"sum":{"visits":7},"dimensions":{"date":"2026-12-22","siteTag":"tag-a"}},
              {"count":3,"sum":{"visits":2},"dimensions":{"date":"2026-12-21","siteTag":"tag-a"}}
            ]}]}}}
        """.trimIndent()
        val rows = CloudflareJson.parseRows(body)
        assertEquals(2, rows.size)
        assertEquals("tag-a", rows[0].siteTag)
        assertEquals("2026-12-22", rows[0].date)
        assertEquals(12L, rows[0].pageViews)
        assertEquals(7L, rows[0].visits)
        assertEquals(3L, rows[1].pageViews)
    }

    @Test
    fun parseRowsAcceptsAnEmptyDataset() {
        val body = """{"data":{"viewer":{"accounts":[{"rumPageloadEventsAdaptiveGroups":[]}]}}}"""
        assertTrue(CloudflareJson.parseRows(body).isEmpty())
    }

    @Test
    fun parseRowsSurfacesGraphQlErrors() {
        val body = """{"data":null,"errors":[{"message":"not authorized for that account"}]}"""
        try {
            CloudflareJson.parseRows(body)
            throw AssertionError("expected ApiFormatException")
        } catch (e: ApiFormatException) {
            assertTrue(e.message!!.contains("not authorized for that account"))
        }
    }

    @Test(expected = ApiFormatException::class)
    fun parseRowsRejectsMissingVisits() {
        val body = """
            {"data":{"viewer":{"accounts":[{"rumPageloadEventsAdaptiveGroups":[
              {"count":5,"sum":{},"dimensions":{"date":"2026-12-22","siteTag":"tag-a"}}
            ]}]}}}
        """.trimIndent()
        CloudflareJson.parseRows(body)
    }

    @Test(expected = ApiFormatException::class)
    fun parseRowsRejectsNegativeCount() {
        val body = """
            {"data":{"viewer":{"accounts":[{"rumPageloadEventsAdaptiveGroups":[
              {"count":-1,"sum":{"visits":0},"dimensions":{"date":"2026-12-22","siteTag":"tag-a"}}
            ]}]}}}
        """.trimIndent()
        CloudflareJson.parseRows(body)
    }

    @Test(expected = ApiFormatException::class)
    fun parseRowsRejectsBadDate() {
        val body = """
            {"data":{"viewer":{"accounts":[{"rumPageloadEventsAdaptiveGroups":[
              {"count":1,"sum":{"visits":1},"dimensions":{"date":"22-12-2026","siteTag":"tag-a"}}
            ]}]}}}
        """.trimIndent()
        CloudflareJson.parseRows(body)
    }

    @Test
    fun graphQlErrorsReturnsEmptyForCleanResponse() {
        assertTrue(CloudflareJson.graphQlErrors("""{"data":{"viewer":{"accounts":[]}}}""").isEmpty())
        assertEquals(
            listOf("first problem", "second problem"),
            CloudflareJson.graphQlErrors("""{"errors":[{"message":"first problem"},{"message":"second problem"}]}"""),
        )
    }

    @Test
    fun apiErrorMessageUsesCloudflareMessageAndHttpCode() {
        val body = """{"success":false,"errors":[{"code":10000,"message":"Authentication error"}]}"""
        val message = CloudflareJson.apiErrorMessage(body, 400)
        assertTrue(message.contains("HTTP 400"))
        assertTrue(message.contains("Authentication error"))
        assertFalse(message.contains("Bearer"))
    }

    @Test
    fun apiErrorMessageFallsBackToCodeWhenBodyIsNotJson() {
        val message = CloudflareJson.apiErrorMessage("<html>bad gateway</html>", 502)
        assertEquals("Cloudflare API error (HTTP 502)", message)
    }
}
