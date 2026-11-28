package com.example

import android.app.Application
import com.example.data.SurveyRepository
import com.example.data.local.AppDatabase
import com.example.data.local.EndpointPreferences
import com.example.data.remote.GoogleSheetsClient
import com.example.sync.NetworkMonitor
import com.example.util.NetworkPrinterManager

class CustomerSurveyApplication : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val endpointPreferences: EndpointPreferences by lazy { EndpointPreferences(this) }
    val networkMonitor: NetworkMonitor by lazy { NetworkMonitor(this) }
    val networkPrinterManager: NetworkPrinterManager by lazy { NetworkPrinterManager(this) }
    val surveyRepository: SurveyRepository by lazy {
        SurveyRepository(
            context = this,
            surveyDao = database.surveyDao(),
            endpointPreferences = endpointPreferences,
            apiService = GoogleSheetsClient.apiService
        )
    }
}
