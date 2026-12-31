package com.samfoundsus.splitbuddy

import android.app.Application
import com.samfoundsus.splitbuddy.data.AppPreferences
import com.samfoundsus.splitbuddy.data.SplitBuddyDatabase
import com.samfoundsus.splitbuddy.data.SplitBuddyRepository

class SplitBuddyApp : Application() {

    val database: SplitBuddyDatabase by lazy {
        SplitBuddyDatabase.getInstance(this)
    }

    val repository: SplitBuddyRepository by lazy {
        SplitBuddyRepository(database.splitBuddyDao())
    }

    val preferences: AppPreferences by lazy {
        AppPreferences(this)
    }
}
