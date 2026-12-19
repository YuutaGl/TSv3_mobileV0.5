package com.tsv3.mobile.ui.main

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(false)

        binding.bottomNav.setOnItemSelectedListener { item ->
            currentTab = item.itemId
            switchFragment(
                when (item.itemId) {
                    R.id.nav_home -> HomeFragment()
                    R.id.nav_overdue -> OverdueFragment()
                    R.id.nav_map -> TicketsMapFragment()
                    R.id.nav_analytics -> AnalyticsFragment()
                    R.id.nav_profile -> ProfileFragment()
                    else -> TicketsListFragment()
                }
            )
            updateTitle()
            true
        }
        if (savedInstanceState == null) switchFragment(HomeFragment())
        updateTitle()

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), REQ_LOCATION
            )
        }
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
                .setMessage("ЕКЦ 109 · мобильный портал V0.5\nАдрес сервера: $url\nТема: ${app.themeStore.theme}")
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

    companion object { const val REQ_LOCATION = 41 }
}
