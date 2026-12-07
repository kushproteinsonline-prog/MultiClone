package com.multiclone.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.prefsStore by preferencesDataStore("multiclone_prefs")

/** Recently opened package names, kept in DataStore. */
@Singleton
class RecentsStore @Inject constructor(@ApplicationContext private val ctx: Context) {
    private val key = stringPreferencesKey("recent_packages")

    val recents: Flow<List<String>> = ctx.prefsStore.data.map { p ->
        p[key].orEmpty().split(",").filter { it.isNotBlank() }
    }

    suspend fun push(pkg: String) {
        ctx.prefsStore.edit { p ->
            val current = p[key].orEmpty().split(",").filter { it.isNotBlank() && it != pkg }
            p[key] = (listOf(pkg) + current).take(8).joinToString(",")
        }
    }
}
