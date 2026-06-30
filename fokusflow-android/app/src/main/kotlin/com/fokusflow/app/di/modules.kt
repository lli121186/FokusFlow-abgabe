package com.fokusflow.app.di

import org.koin.dsl.module
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.fokusflow.app.data.local.AuthTokenManager
import com.fokusflow.app.data.local.AuthInterceptor
import com.fokusflow.app.data.remote.*
import com.fokusflow.app.data.repository.*
import com.fokusflow.app.ui.viewmodels.TodayOverviewViewModel
import com.fokusflow.app.BuildConfig
import com.fokusflow.app.notifications.NotificationManager as FFNotificationManager
import com.fokusflow.app.ui.viewmodels.AuthViewModel

private val BASE_URL: String = BuildConfig.BASE_URL

val appModule = module {
    single { AuthTokenManager(androidContext()) }
    
    single<Gson> {
        GsonBuilder()
            .serializeNulls()
            .create()
    }

    // App notification manager wrapper
    single { FFNotificationManager(androidContext()) }
}

val networkModule = module {
    single {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BODY
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
        
        val authInterceptor = AuthInterceptor(get(), BASE_URL, get())
        
        OkHttpClient.Builder()
            .addInterceptor(logging)
            .addInterceptor(authInterceptor)
            .build()
    }
    
    single {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(get())
            .addConverterFactory(GsonConverterFactory.create(get()))
            .build()
    }
    
    
    single { get<Retrofit>().create(AuthService::class.java) }
    single { get<Retrofit>().create(FocusService::class.java) }
    single { get<Retrofit>().create(GoalsService::class.java) }
    single { get<Retrofit>().create(ReflectionsService::class.java) }
    single { get<Retrofit>().create(PreferencesService::class.java) }
    single { get<Retrofit>().create(NotificationService::class.java) }
}

val repositoryModule = module {
    single { AuthRepository(get(), get()) }
    single { FocusRepository(get()) }
    single { GoalsRepository(get()) }
    single { ReflectionsRepository(get()) }
    single { PreferencesRepository(get()) }
    single { NotificationsRepository(get()) }
}

val viewModelModule = module {
    viewModel { TodayOverviewViewModel() }
    viewModel { AuthViewModel() }
}
