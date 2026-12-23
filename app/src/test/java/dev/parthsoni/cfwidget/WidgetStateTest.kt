package dev.parthsoni.cfwidget

import dev.parthsoni.cfwidget.data.DailyRow
import dev.parthsoni.cfwidget.data.Site
import dev.parthsoni.cfwidget.data.Snapshot
import dev.parthsoni.cfwidget.data.SnapshotCodec
import dev.parthsoni.cfwidget.data.WidgetUi
import dev.parthsoni.cfwidget.widget.WidgetText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetStateTest {
    private val snapshot = Snapshot(
        sites = listOf(Site("tag-a", "gamehours.pages.dev"), Site("tag-b", "terralensearth.pages.dev")),
        rows = listOf(DailyRow("tag-a", "2026-12-23", 10, 4)),
        fromDate = "2026-12-17",
        toDate = "2026-12-23",
        fetchedAtMillis = 1_797_000_000_000L,
    )

    @Test
    fun uiStateFollowsTokenCacheAndError() {
        assertEquals(WidgetUi.NoToken, WidgetUi.build(tokenSet = false, snapshot = snapshot, lastError = null))
        assertEquals(WidgetUi.NoToken, WidgetUi.build(tokenSet = false, snapshot = null, lastError = "boom"))
        assertEquals(WidgetUi.Loading, WidgetUi.build(tokenSet = true, snapshot = null, lastError = null))
        assertEquals(WidgetUi.Ready(snapshot), WidgetUi.build(tokenSet = true, snapshot = snapshot, lastError = null))
        assertEquals(WidgetUi.Error("offline", snapshot), WidgetUi.build(tokenSet = true, snapshot = snapshot, lastError = "offline"))
        assertEquals(WidgetUi.Error("No token", null), WidgetUi.build(tokenSet = true, snapshot = null, lastError = "No token"))
    }

    @Test
    fun snapshotRoundTripsThroughPrivateStorageFormat() {
        val decoded = SnapshotCodec.decode(SnapshotCodec.encode(snapshot))
        assertEquals(snapshot, decoded)
    }

    @Test
    fun snapshotCodecRejectsBadOrNegativeData() {
        assertNull(SnapshotCodec.decode(null))
        assertNull(SnapshotCodec.decode(""))
        assertNull(SnapshotCodec.decode("not json"))
        val negative = SnapshotCodec.encode(snapshot).replace("\"visits\":4", "\"visits\":-4")
        assertNull(SnapshotCodec.decode(negative))
    }

    @Test
    fun textHelpersShortenHostsAndGroupDigits() {
        assertEquals("gamehours", WidgetText.shortHost("gamehours.pages.dev", 20))
        assertEquals("contenttrackerd…", WidgetText.shortHost("contenttrackerdashboard.pages.dev", 16))
        assertEquals("terralensearth", WidgetText.shortHost("terralensearth.pages.dev", 40))
        assertEquals("example.com", WidgetText.shortHost("example.com", 40))
        assertEquals("1,234,567", WidgetText.count(1_234_567L))
        assertEquals("0", WidgetText.count(0L))
        assertTrue(WidgetText.shortHost("example.com", 1).endsWith("…"))
    }
}
