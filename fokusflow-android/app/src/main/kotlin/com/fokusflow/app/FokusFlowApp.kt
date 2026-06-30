package com.fokusflow.app

import android.app.Application
import com.google.firebase.FirebaseApp
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import com.fokusflow.app.di.appModule
import com.fokusflow.app.di.networkModule
import com.fokusflow.app.di.repositoryModule

class FokusFlowApp : Application() {
    override fun onCreate() {
        super.onCreate()
        
        // Initialize Firebase
        FirebaseApp.initializeApp(this)
        
        // Initialize Koin
        startKoin {
            androidLogger()
            androidContext(this@FokusFlowApp)
            modules(appModule, networkModule, repositoryModule)
        }
    }
}
