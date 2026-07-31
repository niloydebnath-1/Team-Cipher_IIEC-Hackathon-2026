package com.example.nirapod.core

import android.content.Context
import com.example.nirapod.data.repository.AiRepository
import com.example.nirapod.data.repository.AuthRepository
import com.example.nirapod.data.repository.DemoRepositories
import com.example.nirapod.data.repository.DemoAuthRepository
import com.example.nirapod.data.repository.DemoReportRepository
import com.example.nirapod.data.repository.DemoSosRepository
import com.example.nirapod.data.repository.FirebaseAiRepository
import com.example.nirapod.data.repository.FirebaseAuthRepository
import com.example.nirapod.data.repository.FirestoreReportRepository
import com.example.nirapod.data.repository.FirestoreSosRepository
import com.example.nirapod.data.repository.ImageStorageRepository
import com.example.nirapod.data.repository.LocalImageStorageRepository
import com.example.nirapod.data.repository.ReportRepository
import com.example.nirapod.data.repository.SosRepository
import com.example.nirapod.data.repository.SupabaseImageStorageRepository
import com.example.nirapod.util.LocationClient
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val demoSession: DemoSession =
        DemoSession(appContext)

    val locationClient: LocationClient =
        LocationClient(appContext)

    val authRepository: AuthRepository
    val reportRepository: ReportRepository
    val sosRepository: SosRepository
    val aiRepository: AiRepository

    init {
        if (AppConfig.firebaseConfigured) {

            val firebaseAuth =
                FirebaseAuth.getInstance()

            val firestore =
                FirebaseFirestore.getInstance()

            val imageStorageRepository:
                    ImageStorageRepository =
                if (AppConfig.supabaseConfigured) {
                    SupabaseImageStorageRepository(appContext)
                } else {
                    LocalImageStorageRepository(appContext)
                }

            authRepository =
                FirebaseAuthRepository(
                    firebaseAuth,
                    firestore
                )

            reportRepository =
                FirestoreReportRepository(
                    firestore,
                    imageStorageRepository
                )

            sosRepository =
                FirestoreSosRepository(
                    firestore
                )

            aiRepository =
                FirebaseAiRepository(
                    appContext
                )

        } else {

            authRepository =
                DemoAuthRepository(
                    demoSession
                )

            reportRepository =
                DemoReportRepository()

            sosRepository =
                DemoSosRepository()

            aiRepository =
                DemoRepositories()
        }
    }
}