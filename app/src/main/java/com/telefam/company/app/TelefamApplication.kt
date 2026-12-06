package com.telefam.company.app

import android.app.Application
import com.telefam.company.app.auth.TelefamAuthRepository
import com.telefam.company.app.sync.ProfileSyncWorker

class TelefamApplication : Application() {
    val authRepository: TelefamAuthRepository by lazy {
        TelefamAuthRepository(applicationContext)
    }

    override fun onCreate() {
        super.onCreate()
        ProfileSyncWorker.schedule(applicationContext)
    }
}
