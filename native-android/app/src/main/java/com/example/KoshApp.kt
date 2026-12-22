package com.example

import android.app.Application
import com.example.data.db.KoshDatabase
import com.example.data.prefs.AppPreferences
import com.example.data.repository.FinanceRepository
import com.example.util.BudgetNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class KoshApp : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: KoshDatabase by lazy { KoshDatabase.getInstance(this) }
    val repository: FinanceRepository by lazy { FinanceRepository(database) }
    val preferences: AppPreferences by lazy { AppPreferences(this) }

    override fun onCreate() {
        super.onCreate()
        BudgetNotifier.ensureChannel(this)
        // Seed default categories asynchronously — never block Application.onCreate()
        applicationScope.launch {
            repository.ensureSeeded()
        }
    }
}
