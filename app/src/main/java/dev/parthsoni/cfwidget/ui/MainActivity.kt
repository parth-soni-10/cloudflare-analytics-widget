package dev.parthsoni.cfwidget.ui

import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import dev.parthsoni.cfwidget.R
import dev.parthsoni.cfwidget.data.DateUtils
import dev.parthsoni.cfwidget.data.RefreshOutcome
import dev.parthsoni.cfwidget.data.Site
import dev.parthsoni.cfwidget.data.WidgetRepository
import dev.parthsoni.cfwidget.data.WidgetStore
import dev.parthsoni.cfwidget.widget.WidgetText
import dev.parthsoni.cfwidget.widget.WidgetUpdater
import kotlinx.coroutines.launch

/** The one settings screen: token, site on page 1, refresh and last update time. */
class MainActivity : AppCompatActivity() {
    private lateinit var store: WidgetStore
    private lateinit var tokenState: TextView
    private lateinit var tokenLayout: TextInputLayout
    private lateinit var tokenInput: TextInputEditText
    private lateinit var siteSpinner: Spinner
    private lateinit var sitesNote: TextView
    private lateinit var lastUpdated: TextView
    private lateinit var statusMessage: TextView
    private lateinit var refreshButton: MaterialButton
    private lateinit var progress: CircularProgressIndicator

    private var shownSites: List<Site> = emptyList()
    private var refreshing = false
    private var spinnerReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        store = WidgetStore(this)

        tokenState = findViewById(R.id.tokenState)
        tokenLayout = findViewById(R.id.tokenLayout)
        tokenInput = findViewById(R.id.tokenInput)
        siteSpinner = findViewById(R.id.siteSpinner)
        sitesNote = findViewById(R.id.sitesNote)
        lastUpdated = findViewById(R.id.lastUpdated)
        statusMessage = findViewById(R.id.statusMessage)
        refreshButton = findViewById(R.id.refreshNow)
        progress = findViewById(R.id.refreshProgress)

        findViewById<MaterialButton>(R.id.saveToken).setOnClickListener { saveToken() }
        findViewById<MaterialButton>(R.id.clearToken).setOnClickListener { clearToken() }
        refreshButton.setOnClickListener { startRefresh(null) }

        siteSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (!spinnerReady) return
                val site = shownSites.getOrNull(position) ?: return
                if (store.selectedTag != site.siteTag) {
                    store.selectedTag = site.siteTag
                    lifecycleScope.launch { WidgetUpdater.updateAll(this@MainActivity) }
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        val hasToken = store.token.isNotBlank()
        tokenState.text = getString(if (hasToken) R.string.token_state_set else R.string.token_state_not_set)

        val snapshot = store.loadSnapshot()
        shownSites = snapshot?.sites ?: emptyList()
        lastUpdated.text = if (snapshot != null) {
            getString(R.string.last_updated, DateUtils.formatLocal(snapshot.fetchedAtMillis))
        } else {
            getString(R.string.last_updated_never)
        }

        val error = store.lastError
        statusMessage.text = when {
            refreshing -> getString(R.string.status_refreshing)
            hasToken && error != null -> getString(R.string.status_failed, error)
            snapshot != null -> getString(R.string.status_updated)
            else -> getString(R.string.status_idle)
        }
        renderSites()
    }

    private fun renderSites() {
        spinnerReady = false
        if (shownSites.isEmpty()) {
            val empty = ArrayAdapter(this, android.R.layout.simple_spinner_item, listOf(getString(R.string.sites_note_empty)))
            empty.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            siteSpinner.adapter = empty
            siteSpinner.isEnabled = false
            sitesNote.text = getString(R.string.sites_note_empty)
            spinnerReady = true
            return
        }
        val labels = shownSites.map { "${WidgetText.shortHost(it.host, 34)}  ·  ${it.host}" }
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, labels)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        siteSpinner.adapter = adapter
        siteSpinner.isEnabled = true
        val selectedTag = store.selectedTag ?: shownSites.first().siteTag
        val index = shownSites.indexOfFirst { it.siteTag == selectedTag }.coerceAtLeast(0)
        siteSpinner.setSelection(index, false)
        sitesNote.text = getString(R.string.sites_note_loaded)
        // Ignore the callback from setting the adapter; enable taps after layout.
        siteSpinner.post { spinnerReady = true }
    }

    private fun saveToken() {
        val value = tokenInput.text?.toString()?.trim().orEmpty()
        if (value.isEmpty()) {
            Toast.makeText(this, R.string.toast_enter_token, Toast.LENGTH_SHORT).show()
            return
        }
        if (store.token != value) {
            // A new token may belong to another account: drop cached data and the old site pick.
            store.clearEverything()
            store.token = value
        }
        tokenInput.setText("")
        tokenLayout.error = null
        render()
        startRefresh(getString(R.string.toast_token_saved))
    }

    private fun clearToken() {
        if (refreshing) return
        store.clearEverything()
        tokenInput.setText("")
        render()
        statusMessage.text = getString(R.string.status_no_token)
        Toast.makeText(this, R.string.toast_token_cleared, Toast.LENGTH_SHORT).show()
        lifecycleScope.launch { WidgetUpdater.updateAll(this@MainActivity) }
    }

    private fun startRefresh(toast: String?) {
        if (refreshing) return
        refreshing = true
        refreshButton.isEnabled = false
        progress.visibility = View.VISIBLE
        statusMessage.text = getString(R.string.status_refreshing)
        if (toast != null) Toast.makeText(this, toast, Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            val outcome = WidgetRepository.refresh(this@MainActivity)
            refreshing = false
            refreshButton.isEnabled = true
            progress.visibility = View.GONE
            render()
            statusMessage.text = when (outcome) {
                is RefreshOutcome.Success -> getString(R.string.status_updated)
                is RefreshOutcome.NoToken -> getString(R.string.status_no_token)
                is RefreshOutcome.Failure -> getString(R.string.status_failed, outcome.message)
            }
        }
    }
}
