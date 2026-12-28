package com.example.di

import android.content.Context
import com.example.ai.GeminiAiService
import com.example.data.cloud.FirestoreSyncService
import com.example.data.local.WardrobeDatabase
import com.example.data.media.MediaStorageService
import com.example.data.repository.WardrobeRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: WardrobeDatabase = WardrobeDatabase.getInstance(appContext)
    val mediaStorageService: MediaStorageService = MediaStorageService(appContext)
    private val metaPrefs = appContext.getSharedPreferences("wardrobe_os_meta", Context.MODE_PRIVATE)
    val repository: WardrobeRepository = WardrobeRepository(
        database = database,
        dao = database.wardrobeDao(),
        mediaService = mediaStorageService,
        metaPrefs = metaPrefs,
    )
    val geminiAiService: GeminiAiService = GeminiAiService()
    val firestoreSyncService: FirestoreSyncService = FirestoreSyncService(
        context = appContext,
        dao = database.wardrobeDao(),
    )
}
