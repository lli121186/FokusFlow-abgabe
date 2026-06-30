package com.fokusflow.app

import android.app.Application
import com.fokusflow.app.di.appModule
import com.fokusflow.app.di.networkModule
import com.fokusflow.app.di.repositoryModule
import com.fokusflow.app.di.viewModelModule
import org.koin.android.ext.koin.androidContext
import com.google.firebase.FirebaseApp
import org.koin.core.context.startKoin

class FokusFlowApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        
        // Initialize Firebase (ensures FCM is ready)
        try { FirebaseApp.initializeApp(this) } catch (_: Exception) {}

        // Initialize Koin
        startKoin {
            androidContext(this@FokusFlowApplication)
            modules(appModule, networkModule, repositoryModule, viewModelModule)
        }
    }
}
