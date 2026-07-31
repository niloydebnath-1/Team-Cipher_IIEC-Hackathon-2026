package com.example.nirapod.data.repository

import android.net.Uri
import com.example.nirapod.data.model.AiAnalysis
import com.example.nirapod.data.model.AppUser
import com.example.nirapod.data.model.HazardReport
import com.example.nirapod.data.model.SosAlert
import kotlinx.coroutines.flow.Flow
import com.example.nirapod.data.model.Severity

interface AuthRepository {
    suspend fun login(email: String, password: String): Result<AppUser>
    suspend fun register(
        name: String,
        email: String,
        password: String,
        role: String,
        authorityType: String
    ): Result<AppUser>
    suspend fun currentUser(): AppUser?
    suspend fun saveFcmToken(token: String)
    fun logout()
}

interface ReportRepository {
    fun observeReports(): Flow<List<HazardReport>>
    fun observeMyReports(userId: String): Flow<List<HazardReport>>
    suspend fun getReport(reportId: String): Result<HazardReport>
    suspend fun submitReport(report: HazardReport, imageUri: Uri?): Result<String>
    suspend fun updateStatus(reportId: String, status: String, authorityId: String): Result<Unit>
    suspend fun confirmReport(reportId: String, userId: String): Result<Unit>
}

interface SosRepository {
    fun observeActiveSos(): Flow<List<SosAlert>>
    suspend fun sendSos(alert: SosAlert): Result<String>
    suspend fun resolveSos(id: String): Result<Unit>
}

interface ImageStorageRepository {
    suspend fun uploadImage(uri: Uri, ownerId: String): Result<String>
}

interface AiRepository {
    suspend fun analyze(imageUri: Uri?, description: String): Result<AiAnalysis>
}
class DemoRepositories : AiRepository {

    override suspend fun analyze(
        imageUri: Uri?,
        description: String
    ): Result<AiAnalysis> {

        val text = description.lowercase()

        val category = when {
            "manhole" in text || "ঢাকনা" in text ->
                "Open Manhole"

            "pothole" in text || "গর্ত" in text ->
                "Damaged Road"

            "drain" in text || "ড্রেন" in text ->
                "Broken Drain"

            "water" in text || "জলাবদ্ধ" in text ->
                "Waterlogging"

            "snatch" in text || "ছিনতাই" in text ->
                "Crime Hotspot"

            "electric" in text || "বিদ্যুৎ" in text ->
                "Electrical Hazard"

            else ->
                "Other Hazard"
        }

        val severity = if (
            listOf(
                "death",
                "critical",
                "huge",
                "dangerous",
                "বিপজ্জনক"
            ).any { it in text }
        ) {
            Severity.HIGH.name
        } else {
            Severity.MEDIUM.name
        }

        val authority = when (category) {
            "Crime Hotspot" -> "Police"
            "Waterlogging" -> "Disaster Management Board"
            else -> "City Corporation"
        }

        return Result.success(
            AiAnalysis(
                category = category,
                severity = severity,
                summary = "AI demo analysis: $description".take(240),
                risk = "Possible risk to commuters and pedestrians",
                suggestedAuthority = authority
            )
        )
    }
}