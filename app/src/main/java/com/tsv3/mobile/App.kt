package com.tsv3.mobile

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.tsv3.mobile.data.config.ServerConfigStore
import com.tsv3.mobile.data.config.ThemeStore
import com.tsv3.mobile.data.network.ApiClient
import com.tsv3.mobile.data.network.PersistentCookieJar
import com.tsv3.mobile.data.repository.AuthRepository
import com.tsv3.mobile.data.repository.TicketsRepository
import org.osmdroid.config.Configuration

class App : Application() {
    lateinit var serverConfig: ServerConfigStore
        private set
    lateinit var themeStore: ThemeStore
        private set
    lateinit var cookies: PersistentCookieJar
        private set
    lateinit var api: ApiClient
        private set
    lateinit var auth: AuthRepository
        private set
    lateinit var tickets: TicketsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        Configuration.getInstance().userAgentValue = "TSv3Mobile/V0.5 (android)"
        serverConfig = ServerConfigStore(this)
        themeStore = ThemeStore(this)
        applyTheme()
        cookies = PersistentCookieJar(this)
        api = ApiClient({ serverConfig.baseUrl }, cookies) { auth.csrf }
        auth = AuthRepository(api, cookies) { }
        tickets = TicketsRepository(api)
    }

    fun applyTheme() {
        val mode = when (themeStore.theme) {
            ThemeStore.THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            else -> AppCompatDelegate.MODE_NIGHT_YES
        }
        AppCompatDelegate.setDefaultNightMode(mode)
    }
}
