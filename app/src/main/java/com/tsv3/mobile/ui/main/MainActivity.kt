package com.tsv3.mobile.ui.main

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.MutableLiveData
import com.tsv3.mobile.App
import com.tsv3.mobile.R
import com.tsv3.mobile.data.repository.TicketFilters
import com.tsv3.mobile.databinding.ActivityMainBinding
import com.tsv3.mobile.data.network.UnauthorizedException
import com.tsv3.mobile.ui.login.LoginActivity
import com.tsv3.mobile.ui.server.ServerSetupActivity

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    val filters = MutableLiveData(TicketFilters())
    val refreshTick = MutableLiveData(0L)
    private var currentTab = R.id.nav_home

    private data class NavItem(val id: Int, val labelRes: Int, val iconRes: Int)

    private val navItems = listOf(
        NavItem(R.id.nav_home, R.string.tab_home, R.drawable.ic_home),
        NavItem(R.id.nav_tickets, R.string.tab_tickets, R.drawable.ic_tickets),
        NavItem(R.id.nav_map, R.string.tab_map, R.drawable.ic_map),
        NavItem(R.id.nav_overdue, R.string.tab_overdue, R.drawable.ic_overdue),
        NavItem(R.id.nav_analytics, R.string.tab_analytics, R.drawable.ic_analytics),
        NavItem(R.id.nav_profile, R.string.tab_profile, R.drawable.ic_profile)
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(false)

        if (savedInstanceState != null) {
            currentTab = savedInstanceState.getInt(KEY_TAB, R.id.nav_home)
        }
        buildBottomNav()
        if (savedInstanceState == null) switchFragment(fragmentFor(currentTab))
        updateNavSelection()
        updateTitle()

        requestLocationPermissionIfNeeded()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_TAB, currentTab)
    }

    private fun buildBottomNav() {
        val colors = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf()),
            intArrayOf(
                ContextCompat.getColor(this, R.color.accent),
                ContextCompat.getColor(this, R.color.muted)
            )
        )
        binding.bottomNav.removeAllViews()
        navItems.forEach { item ->
            val view = layoutInflater.inflate(R.layout.item_bottom_nav, binding.bottomNav, false)
            val icon = view.findViewById<ImageView>(R.id.navIcon)
            val label = view.findViewById<TextView>(R.id.navLabel)
            icon.setImageResource(item.iconRes)
            ImageViewCompat.setImageTintList(icon, colors)
            label.setText(item.labelRes)
            label.setTextColor(colors)
            view.tag = item.id
            view.contentDescription = getString(item.labelRes)
            view.setOnClickListener { selectTab(item.id) }
            binding.bottomNav.addView(view)
        }
    }

    private fun updateNavSelection() {
        for (i in 0 until binding.bottomNav.childCount) {
            val child = binding.bottomNav.getChildAt(i)
            child.isSelected = child.tag == currentTab
        }
    }

    private fun fragmentFor(id: Int): Fragment = when (id) {
        R.id.nav_home -> HomeFragment()
        R.id.nav_overdue -> OverdueFragment()
        R.id.nav_map -> TicketsMapFragment()
        R.id.nav_analytics -> AnalyticsFragment()
        R.id.nav_profile -> ProfileFragment()
        else -> TicketsListFragment()
    }

    private fun selectTab(id: Int) {
        if (currentTab == id && supportFragmentManager.findFragmentById(R.id.content) != null) {
            updateNavSelection()
            return
        }
        currentTab = id
        switchFragment(fragmentFor(id))
        updateNavSelection()
        updateTitle()
    }

    private fun switchFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction().replace(R.id.content, fragment).commit()
    }

    private fun updateTitle() {
        supportActionBar?.title = getString(R.string.app_name)
        supportActionBar?.subtitle = when (currentTab) {
            R.id.nav_home -> getString(R.string.tab_home)
            R.id.nav_overdue -> getString(R.string.tab_overdue)
            R.id.nav_map -> getString(R.string.tab_map)
            R.id.nav_analytics -> getString(R.string.tab_analytics)
            R.id.nav_profile -> getString(R.string.tab_profile)
            else -> getString(R.string.tab_tickets)
        }
    }

    private fun requestLocationPermissionIfNeeded() {
        if (hasLocationPermission()) return
        ActivityCompat.requestPermissions(
            this,
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ),
            REQ_LOCATION
        )
    }

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_LOCATION && hasLocationPermission()) {
            (supportFragmentManager.findFragmentById(R.id.content) as? TicketsMapFragment)
                ?.enableLocationOverlay()
        }
    }

    fun applyFilters(f: TicketFilters) { filters.value = f }
    fun requestRefresh() { refreshTick.value = (refreshTick.value ?: 0L) + 1 }

    fun handleError(error: Throwable) {
        if (error is UnauthorizedException) {
            Toast.makeText(this, R.string.session_expired, Toast.LENGTH_LONG).show()
            (application as App).auth.logout()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        } else {
            Toast.makeText(this, error.message ?: getString(R.string.error_generic), Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.action_about -> {
            val app = application as App
            val url = app.serverConfig.baseUrl ?: "не настроен"
            AlertDialog.Builder(this)
                .setTitle(R.string.tab_about)
                .setMessage("ЕКЦ 109 · мобильный портал V0.6\nАдрес сервера: $url\nТема: ${app.themeStore.theme}")
                .setPositiveButton(android.R.string.ok, null)
                .show()
            true
        }
        R.id.action_server -> {
            startActivity(Intent(this, ServerSetupActivity::class.java))
            true
        }
        R.id.action_logout -> {
            (application as App).auth.logout()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            true
        }
        else -> super.onOptionsItemSelected(item)
    }

    companion object {
        const val REQ_LOCATION = 41
        private const val KEY_TAB = "current_tab"
    }
}
