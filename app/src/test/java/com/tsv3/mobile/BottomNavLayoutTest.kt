package com.tsv3.mobile

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Регресс-тест на краш V0.5: BottomNavigationView (лимит 5 пунктов) с 6 разделами. */
class BottomNavLayoutTest {

    private fun resFile(rel: String): File {
        val candidates = listOf(File(rel), File("app/$rel"))
        return candidates.firstOrNull { it.exists() }
            ?: error("Не найден $rel (cwd=${File("").absolutePath})")
    }

    @Test
    fun bottomNavHasSixSectionsWithoutMaterialLimit() {
        val layout = resFile("src/main/res/layout/activity_main.xml").readText()
        assertFalse(
            "activity_main.xml снова использует BottomNavigationView — при 6 пунктах это краш",
            layout.contains("BottomNavigationView")
        )
        assertTrue("Нет контейнера @+id/bottomNav", layout.contains("@+id/bottomNav"))

        val ids = resFile("src/main/res/values/ids.xml").readText()
        val required = listOf(
            "nav_home", "nav_tickets", "nav_overdue",
            "nav_map", "nav_analytics", "nav_profile"
        )
        required.forEach { id ->
            assertTrue("В ids.xml нет $id", ids.contains("\"$id\""))
        }

        val item = resFile("src/main/res/layout/item_bottom_nav.xml").readText()
        assertTrue(item.contains("@+id/navIcon"))
        assertTrue(item.contains("@+id/navLabel"))
    }

    @Test
    fun versionBumpedPastV05() {
        val gradle = listOf(File("build.gradle.kts"), File("app/build.gradle.kts"))
            .first { it.exists() }.readText()
        assertFalse(gradle.contains("versionCode = 4"))
        assertFalse(gradle.contains("versionName = \"V0.5\""))
        assertTrue(gradle.contains("versionCode = 5"))
        assertTrue(gradle.contains("versionName = \"V0.6\""))
    }
}
