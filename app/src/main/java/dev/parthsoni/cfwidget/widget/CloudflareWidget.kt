package dev.parthsoni.cfwidget.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity as launchActivity
import androidx.glance.action.clickable
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity as launchIntent
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.parthsoni.cfwidget.R
import dev.parthsoni.cfwidget.data.DateUtils
import dev.parthsoni.cfwidget.data.SevenDay
import dev.parthsoni.cfwidget.data.Site
import dev.parthsoni.cfwidget.data.Snapshot
import dev.parthsoni.cfwidget.data.WidgetNav
import dev.parthsoni.cfwidget.data.WidgetPage
import dev.parthsoni.cfwidget.data.WidgetStore
import dev.parthsoni.cfwidget.data.WidgetUi
import dev.parthsoni.cfwidget.ui.MainActivity

// One deep-navy palette in light and dark themes, so the card reads the same
// on any wallpaper and the local chart bitmap never needs a second colour set.
private val CardBg = ColorProvider(Color(0xFF0E1A2B))
private val CardSurface = ColorProvider(Color(0xFF16263D))
private val Ink = ColorProvider(Color(0xFFFFF4DC))
private val Muted = ColorProvider(Color(0xFFA9B8CF))
private val Amber = ColorProvider(Color(0xFFFFC857))
private val Teal = ColorProvider(Color(0xFF5FE3C0))
private val Blue = ColorProvider(Color(0xFF6FA8FF))

private enum class CardSize { COMPACT, MEDIUM, LARGE }

class CloudflareWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext
        val store = WidgetStore(app)
        val snapshot = store.loadSnapshot()
        val ui = WidgetUi.build(store.token.isNotBlank(), snapshot, store.lastError)
        val nav = store.navFor(id.toString())
        val selectedTag = store.selectedTag ?: snapshot?.sites?.firstOrNull()?.siteTag
        val anchored = if (ui is WidgetUi.Ready || ui is WidgetUi.Error) snapshot else null
        val series = if (anchored != null && selectedTag != null) {
            SevenDay.forSite(anchored.rows, selectedTag, anchored.toDate)
        } else {
            null
        }
        val graph = if (series != null) GraphBitmap.render(series) else null

        provideContent {
            val size = classify(LocalSize.current)
            CardContent(
                ui = ui,
                nav = nav,
                selectedTag = selectedTag,
                series = series,
                graph = graph,
                size = size,
            )
        }
    }
}

private fun classify(size: DpSize): CardSize = when {
    size.width < 180.dp || size.height < 160.dp -> CardSize.COMPACT
    size.width >= 220.dp && size.height >= 220.dp -> CardSize.LARGE
    else -> CardSize.MEDIUM
}

private fun navAction(page: Int, listPage: Int) = actionRunCallback<NavAction>(
    actionParametersOf(KEY_PAGE to page.toString(), KEY_LIST to listPage.toString())
)

@Composable
private fun CardContent(
    ui: WidgetUi,
    nav: WidgetNav,
    selectedTag: String?,
    series: SevenDay.Series?,
    graph: Bitmap?,
    size: CardSize,
) {
    val compact = size == CardSize.COMPACT
    val snapshot: Snapshot? = when (ui) {
        is WidgetUi.Ready -> ui.snapshot
        is WidgetUi.Error -> ui.snapshot
        else -> null
    }
    val showsData = (ui is WidgetUi.Ready || ui is WidgetUi.Error) && snapshot != null && series != null && selectedTag != null
    val pad = if (compact) 10.dp else 13.dp
    val (title, subtitle) = headerText(ui, nav, snapshot, selectedTag, size)

    Column(
        modifier = GlanceModifier.fillMaxSize()
            .cornerRadius(22.dp)
            .background(CardBg)
            .padding(pad)
    ) {
        Header(title, subtitle, compact)
        Spacer(GlanceModifier.height(if (compact) 3.dp else 7.dp))
        Box(modifier = GlanceModifier.fillMaxWidth().defaultWeight(), contentAlignment = Alignment.TopStart) {
            when {
                ui is WidgetUi.NoToken -> MessageBlock(
                    title = "Token not set",
                    body = "Open the app and paste your Cloudflare token. It stays on this phone.",
                    actionLabel = "Open settings ›",
                    openSettings = true,
                )
                ui is WidgetUi.Loading -> MessageBlock(
                    title = "Loading…",
                    body = "Waiting for Cloudflare. Tap ↻ to fetch now.",
                    actionLabel = null,
                    openSettings = false,
                )
                showsData -> {
                    Column(GlanceModifier.fillMaxSize()) {
                        if (ui is WidgetUi.Error) {
                            Text(
                                "Saved data · update failed",
                                style = TextStyle(color = Amber, fontSize = if (compact) 8.sp else 9.sp, fontWeight = FontWeight.Bold),
                                maxLines = 1,
                            )
                            Spacer(GlanceModifier.height(2.dp))
                        }
                        when (nav.page) {
                            WidgetPage.TODAY -> TodayPage(snapshot, series, compact)
                            WidgetPage.WEEK -> WeekPage(series, graph, compact)
                            WidgetPage.SITES -> SitesPage(snapshot.sites, nav, size)
                        }
                    }
                }
                else -> MessageBlock(
                    title = "Update failed",
                    body = (ui as? WidgetUi.Error)?.message ?: "Cloudflare returned no data.",
                    actionLabel = "Tap ↻ to retry",
                    openSettings = false,
                )
            }
        }
        if (ui is WidgetUi.Ready || (ui is WidgetUi.Error && ui.snapshot != null)) {
            Spacer(GlanceModifier.height(if (compact) 1.dp else 4.dp))
            Footer(nav, compact)
        }
    }
}

private fun headerText(
    ui: WidgetUi,
    nav: WidgetNav,
    snapshot: Snapshot?,
    selectedTag: String?,
    size: CardSize,
): Pair<String, String> {
    if (ui is WidgetUi.NoToken) return "Cloudflare Analytics" to "Token not set"
    if (ui is WidgetUi.Loading) return "Cloudflare Analytics" to "Loading…"
    val showsData = (ui is WidgetUi.Ready || ui is WidgetUi.Error) && snapshot != null
    if (!showsData) return "Cloudflare Analytics" to "Update failed"
    val clock = DateUtils.formatClockLocal(snapshot.fetchedAtMillis)
    val saved = if (ui is WidgetUi.Error) " · saved" else ""
    val shortLimit = if (size == CardSize.COMPACT) 15 else 26
    val title = when (nav.page) {
        WidgetPage.TODAY -> snapshot.sites.firstOrNull { it.siteTag == selectedTag }
            ?.let { WidgetText.shortHost(it.host, shortLimit) } ?: "Today"
        WidgetPage.WEEK -> "Last 7 days"
        WidgetPage.SITES -> "All sites · ${snapshot.sites.size}"
    }
    return title to "Updated $clock$saved"
}

@Composable
private fun Header(title: String, subtitle: String, compact: Boolean) {
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Image(
            provider = ImageProvider(R.drawable.ic_pixel_cloud),
            contentDescription = null,
            modifier = GlanceModifier.size(if (compact) 22.dp else 30.dp),
        )
        Spacer(GlanceModifier.width(if (compact) 6.dp else 8.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                title,
                style = TextStyle(color = Ink, fontSize = if (compact) 11.sp else 13.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
            Text(
                subtitle,
                style = TextStyle(color = Muted, fontSize = if (compact) 8.sp else 10.sp),
                maxLines = 1,
            )
        }
        Text(
            "↻",
            modifier = GlanceModifier.clickable(actionRunCallback<RefreshAction>())
                .padding(horizontal = 6.dp, vertical = 2.dp),
            style = TextStyle(color = Amber, fontSize = if (compact) 16.sp else 20.sp, fontWeight = FontWeight.Bold),
        )
    }
}

@Composable
private fun TodayPage(snapshot: Snapshot, series: SevenDay.Series, compact: Boolean) {
    val today = series.on(snapshot.toDate)
    val views = today?.pageViews ?: 0L
    val visits = today?.visits ?: 0L
    val viewsText = WidgetText.count(views)
    val visitsText = WidgetText.count(visits)
    val bigSp = when {
        !compact -> 44.sp
        viewsText.length >= 9 -> 20.sp
        viewsText.length >= 7 -> 25.sp
        else -> 32.sp
    }
    Column(GlanceModifier.fillMaxSize()) {
        Text(
            viewsText,
            style = TextStyle(color = Ink, fontSize = bigSp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
        Text(
            "page views · ${DateUtils.dayMonth(snapshot.toDate)} UTC",
            style = TextStyle(color = Muted, fontSize = if (compact) 9.sp else 11.sp),
            maxLines = 1,
        )
        Spacer(GlanceModifier.height(if (compact) 2.dp else 6.dp))
        Text(
            "$visitsText visits",
            style = TextStyle(color = Teal, fontSize = if (compact) 11.sp else 13.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
    }
}

@Composable
private fun WeekPage(series: SevenDay.Series, graph: Bitmap?, compact: Boolean) {
    Column(GlanceModifier.fillMaxSize()) {
        if (graph != null) {
            Image(
                provider = ImageProvider(graph),
                contentDescription = "Seven day bar chart of page views and visits",
                contentScale = ContentScale.Fit,
                modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
            )
        }
        if (compact) {
            Text(
                "${WidgetText.count(series.totalPageViews)} views · ${WidgetText.count(series.totalVisits)} visits",
                style = TextStyle(color = Ink, fontSize = 8.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("■", style = TextStyle(color = Blue, fontSize = 9.sp))
                Spacer(GlanceModifier.width(3.dp))
                Text(
                    "Page views ${WidgetText.count(series.totalPageViews)}",
                    style = TextStyle(color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
                Spacer(GlanceModifier.width(10.dp))
                Text("■", style = TextStyle(color = Teal, fontSize = 9.sp))
                Spacer(GlanceModifier.width(3.dp))
                Text(
                    "Visits ${WidgetText.count(series.totalVisits)}",
                    style = TextStyle(color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
            }
            Text(
                "Cloudflare Web Analytics has no click count.",
                style = TextStyle(color = Muted, fontSize = 9.sp),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SitesPage(sites: List<Site>, nav: WidgetNav, size: CardSize) {
    if (sites.isEmpty()) {
        MessageBlock(
            title = "No sites yet",
            body = "This Cloudflare account has no Web Analytics site.",
            actionLabel = null,
            openSettings = false,
        )
        return
    }
    val compact = size == CardSize.COMPACT
    val perPage = when (size) {
        CardSize.COMPACT -> WidgetNav.ROWS_COMPACT
        CardSize.MEDIUM -> WidgetNav.ROWS_MEDIUM
        CardSize.LARGE -> WidgetNav.ROWS_LARGE
    }
    val safeNav = nav.clamped(sites.size, perPage)
    val pageCount = WidgetNav.listPageCount(sites.size, perPage)
    val visible = safeNav.visibleSites(sites, perPage)
    val hostLimit = when (size) {
        CardSize.COMPACT -> 18
        CardSize.MEDIUM -> 30
        CardSize.LARGE -> 40
    }
    Column(GlanceModifier.fillMaxSize()) {
        for (site in visible) {
            SiteRow(site, hostLimit, compact)
            Spacer(GlanceModifier.height(if (compact) 2.dp else 4.dp))
        }
        if (pageCount > 1) {
            Spacer(GlanceModifier.defaultWeight())
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "‹",
                    modifier = GlanceModifier.clickable(navAction(WidgetPage.SITES.index, safeNav.listPage - 1))
                        .padding(horizontal = 10.dp),
                    style = TextStyle(color = Amber, fontSize = if (compact) 14.sp else 15.sp, fontWeight = FontWeight.Bold),
                )
                Text(
                    "${safeNav.listPage + 1} / $pageCount",
                    style = TextStyle(color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
                Text(
                    "›",
                    modifier = GlanceModifier.clickable(navAction(WidgetPage.SITES.index, safeNav.listPage + 1))
                        .padding(horizontal = 10.dp),
                    style = TextStyle(color = Amber, fontSize = if (compact) 14.sp else 15.sp, fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

@Composable
private fun SiteRow(site: Site, hostLimit: Int, compact: Boolean) {
    val open = launchIntent(Intent(Intent.ACTION_VIEW, Uri.parse(site.url)))
    Row(
        modifier = GlanceModifier.fillMaxWidth()
            .cornerRadius(8.dp)
            .background(CardSurface)
            .clickable(open)
            .padding(horizontal = 7.dp, vertical = if (compact) 3.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            WidgetText.shortHost(site.host, hostLimit),
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(color = Ink, fontSize = if (compact) 9.sp else 10.sp, fontWeight = FontWeight.Medium),
            maxLines = 1,
        )
        Text(
            "↗",
            style = TextStyle(color = Amber, fontSize = if (compact) 10.sp else 11.sp, fontWeight = FontWeight.Bold),
        )
    }
}

@Composable
private fun MessageBlock(title: String, body: String, actionLabel: String?, openSettings: Boolean) {
    val base = GlanceModifier.fillMaxSize()
    val modifier = if (openSettings) base.clickable(launchActivity<MainActivity>()) else base
    Column(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            title,
            style = TextStyle(color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
        Spacer(GlanceModifier.height(3.dp))
        Text(
            body,
            style = TextStyle(color = Muted, fontSize = 10.sp),
            maxLines = 4,
        )
        if (actionLabel != null) {
            Spacer(GlanceModifier.height(5.dp))
            Text(
                actionLabel,
                style = TextStyle(color = Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun Footer(nav: WidgetNav, compact: Boolean) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FooterChevron("‹", nav.previous().page.index, compact)
        Row(
            modifier = GlanceModifier.defaultWeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (page in WidgetPage.entries) {
                val active = page == nav.page
                Text(
                    if (active) "●" else "○",
                    modifier = GlanceModifier.clickable(navAction(page.index, 0))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    style = TextStyle(color = if (active) Amber else Muted, fontSize = if (compact) 9.sp else 10.sp),
                )
            }
        }
        FooterChevron("›", nav.next().page.index, compact)
    }
}

@Composable
private fun FooterChevron(glyph: String, targetPage: Int, compact: Boolean) {
    Text(
        glyph,
        modifier = GlanceModifier.clickable(navAction(targetPage, 0))
            .padding(horizontal = 8.dp),
        style = TextStyle(color = Amber, fontSize = if (compact) 18.sp else 20.sp, fontWeight = FontWeight.Bold),
    )
}
