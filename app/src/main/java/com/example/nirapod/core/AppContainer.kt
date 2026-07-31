package com.example.nirapod.data.repository

import android.content.Context
import android.net.Uri
import com.example.nirapod.core.DemoSession
import com.example.nirapod.data.model.AiAnalysis
import com.example.nirapod.data.model.AppUser
import com.example.nirapod.data.model.ApprovalStatus
import com.example.nirapod.data.model.AuthorityType
import com.example.nirapod.data.model.HazardReport
import com.example.nirapod.data.model.ReportStatus
import com.example.nirapod.data.model.Severity
import com.example.nirapod.data.model.SosAlert
import com.example.nirapod.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.util.UUID

class DemoAuthRepository(
    private val session: DemoSession
) : AuthRepository {

    override suspend fun login(
        email: String,
        password: String
    ): Result<AppUser> {

        if (email.isBlank() || password.isBlank()) {
            return Result.failure(
                IllegalArgumentException(
                    "Email and password are required"
                )
            )
        }

        val role = if (
            email.contains(
                "authority",
                ignoreCase = true
            )
        ) {
            UserRole.AUTHORITY
        } else {
            UserRole.CITIZEN
        }

        val user = AppUser(
            uid = "demo-${role.name.lowercase()}",
            name = if (role == UserRole.AUTHORITY) {
                "Demo Authority"
            } else {
                "Demo Citizen"
            },
            email = email,
            role = role.name,
            approvalStatus = ApprovalStatus.APPROVED.name
        )

        session.save(user)

        return Result.success(user)
    }

    override suspend fun register(
        name: String,
        email: String,
        password: String,
        role: String,
        authorityType: String
    ): Result<AppUser> {

        if (
            name.isBlank() ||
            email.isBlank() ||
            password.length < 6
        ) {
            return Result.failure(
                IllegalArgumentException(
                    "Enter a valid name, email and password"
                )
            )
        }

        val selectedRole =
            runCatching {
                UserRole.valueOf(role)
            }.getOrDefault(
                UserRole.CITIZEN
            )

        val selectedAuthorityType =
            if (selectedRole == UserRole.AUTHORITY) {
                runCatching {
                    AuthorityType.valueOf(authorityType)
                }.getOrDefault(
                    AuthorityType.NONE
                )
            } else {
                AuthorityType.NONE
            }

        val approvalStatus =
            if (selectedRole == UserRole.CITIZEN) {
                ApprovalStatus.APPROVED
            } else {
                ApprovalStatus.PENDING
            }

        val user = AppUser(
            uid = "demo-${UUID.randomUUID()}",
            name = name,
            email = email,
            role = selectedRole.name,
            authorityType = selectedAuthorityType.name,
            approvalStatus = approvalStatus.name
        )

        session.save(user)

        return Result.success(user)
    }

    override suspend fun currentUser(): AppUser? {
        return session.get()
    }

    override suspend fun saveFcmToken(
        token: String
    ) = Unit

    override fun logout() {
        session.clear()
    }

    fun loginAs(
        role: UserRole
    ): AppUser {

        val user = AppUser(
            uid = "demo-${role.name.lowercase()}",
            name = when (role) {
                UserRole.AUTHORITY -> "Demo Authority"
                UserRole.ADMIN -> "Demo Admin"
                UserRole.CITIZEN -> "Demo Citizen"
            },
            email = "${role.name.lowercase()}@demo.local",
            role = role.name,
            approvalStatus = ApprovalStatus.APPROVED.name
        )

        session.save(user)

        return user
    }
}

class DemoReportRepository : ReportRepository {

    private val reports =
        MutableStateFlow(
            listOf(
                HazardReport(
                    id = "demo-1",
                    reporterId = "demo-citizen",
                    reporterName = "Demo Citizen",
                    category = "Open Manhole",
                    description =
                        "An uncovered manhole is creating a serious risk.",
                    latitude = 23.8103,
                    longitude = 90.4125,
                    status = ReportStatus.VERIFIED.name,
                    severity = Severity.HIGH.name,
                    aiCategory = "Open Manhole",
                    aiSeverity = Severity.HIGH.name,
                    aiSummary =
                        "Urgent manhole repair is recommended.",
                    confirmations = 4
                ),
                HazardReport(
                    id = "demo-2",
                    reporterId = "demo-citizen-2",
                    reporterName = "Community Member",
                    category = "Snatching Hotspot",
                    description =
                        "Multiple snatching incidents were reported.",
                    latitude = 23.7937,
                    longitude = 90.4066,
                    status = ReportStatus.RECEIVED.name,
                    severity = Severity.HIGH.name,
                    aiCategory = "Crime Hotspot",
                    aiSeverity = Severity.HIGH.name,
                    aiSummary =
                        "Commuters should receive a warning.",
                    confirmations = 7
                )
            )
        )

    override fun observeReports():
            Flow<List<HazardReport>> {
        return reports
    }

    override fun observeMyReports(
        userId: String
    ): Flow<List<HazardReport>> {

        return reports.map { reportList ->
            reportList.filter {
                it.reporterId == userId
            }
        }
    }

    override suspend fun getReport(
        reportId: String
    ): Result<HazardReport> {

        val report =
            reports.value.firstOrNull {
                it.id == reportId
            }

        return if (report != null) {
            Result.success(report)
        } else {
            Result.failure(
                NoSuchElementException(
                    "Report not found"
                )
            )
        }
    }

    override suspend fun submitReport(
        report: HazardReport,
        imageUri: Uri?
    ): Result<String> {

        val reportId =
            UUID.randomUUID().toString()

        val savedReport =
            report.copy(
                id = reportId,
                imageUrl =
                    imageUri?.toString().orEmpty(),
                createdAt =
                    System.currentTimeMillis(),
                updatedAt =
                    System.currentTimeMillis()
            )

        reports.value =
            listOf(savedReport) + reports.value

        return Result.success(reportId)
    }

    override suspend fun updateStatus(
        reportId: String,
        status: String,
        authorityId: String
    ): Result<Unit> {

        reports.value =
            reports.value.map { report ->

                if (report.id == reportId) {
                    report.copy(
                        status = status,
                        assignedAuthority =
                            authorityId,
                        updatedAt =
                            System.currentTimeMillis()
                    )
                } else {
                    report
                }
            }

        return Result.success(Unit)
    }

    override suspend fun confirmReport(
        reportId: String,
        userId: String
    ): Result<Unit> {

        reports.value =
            reports.value.map { report ->

                if (report.id == reportId) {
                    report.copy(
                        confirmations =
                            report.confirmations + 1
                    )
                } else {
                    report
                }
            }

        return Result.success(Unit)
    }
}

class DemoSosRepository : SosRepository {

    private val alerts =
        MutableStateFlow<List<SosAlert>>(
            emptyList()
        )

    override fun observeActiveSos():
            Flow<List<SosAlert>> {

        return alerts
    }

    override suspend fun sendSos(
        alert: SosAlert
    ): Result<String> {

        val alertId =
            UUID.randomUUID().toString()

        alerts.value =
            listOf(
                alert.copy(id = alertId)
            ) + alerts.value

        return Result.success(alertId)
    }

    override suspend fun resolveSos(
        id: String
    ): Result<Unit> {

        alerts.value =
            alerts.value.filterNot {
                it.id == id
            }

        return Result.success(Unit)
    }
}

class LocalImageStorageRepository(
    private val context: Context
) : ImageStorageRepository {

    override suspend fun uploadImage(
        uri: Uri,
        ownerId: String
    ): Result<String> {

        return Result.success(
            uri.toString()
        )
    }
}

class DemoAiRepository : AiRepository {

    override suspend fun analyze(
        imageUri: Uri?,
        description: String
    ): Result<AiAnalysis> {

        val text =
            description.lowercase()

        val category =
            when {
                "manhole" in text ||
                        "ঢাকনা" in text ->
                    "Open Manhole"

                "pothole" in text ||
                        "গর্ত" in text ->
                    "Damaged Road"

                "drain" in text ||
                        "ড্রেন" in text ->
                    "Broken Drain"

                "water" in text ||
                        "জলাবদ্ধ" in text ->
                    "Waterlogging"

                "snatch" in text ||
                        "ছিনতাই" in text ->
                    "Crime Hotspot"

                "electric" in text ||
                        "বিদ্যুৎ" in text ->
                    "Electrical Hazard"

                else ->
                    "Other Hazard"
            }

        val severity =
            if (
                listOf(
                    "death",
                    "critical",
                    "huge",
                    "dangerous",
                    "বিপজ্জনক"
                ).any {
                    it in text
                }
            ) {
                Severity.HIGH.name
            } else {
                Severity.MEDIUM.name
            }

        val authority =
            when (category) {
                "Crime Hotspot" ->
                    "Police"

                "Waterlogging" ->
                    "Disaster Management Board"

                else ->
                    "City Corporation"
            }

        return Result.success(
            AiAnalysis(
                category = category,
                severity = severity,
                summary =
                    "AI demo analysis: $description"
                        .take(240),
                risk =
                    "Possible risk to commuters and pedestrians",
                suggestedAuthority =
                    authority
            )
        )
    }
}