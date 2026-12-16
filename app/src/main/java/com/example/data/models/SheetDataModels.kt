package com.example.data.models

import androidx.annotation.Keep
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * Type-safe Kotlin data class representing a Member structure
 * matching the columns in the Google Sheet.
 */
@Keep
@JsonClass(generateAdapter = true)
data class MemberSheetModel(
    @Json(name = "memberId") val memberId: String,               // Sheet Column: "Member ID"
    @Json(name = "name") val name: String,                       // Sheet Column: "Name" (Username for login)
    @Json(name = "mobile") val mobile: String,                   // Sheet Column: "Mobile"
    @Json(name = "sponsorId") val sponsorId: String? = null,      // Sheet Column: "Sponsor ID"
    @Json(name = "joiningDate") val joiningDate: String,        // Sheet Column: "Joining Date"
    @Json(name = "passwordPin") val passwordPin: String = "12345",// Sheet Column: "Password / PIN"
    @Json(name = "status") val status: String = "Active",         // Sheet Column: "Status"
    @Json(name = "photoUri") val photoUri: String? = null        // Sheet Column: "Profile Pic"
)

/**
 * Type-safe Kotlin data class representing a Plan structure
 * matching the columns in the Google Sheet.
 */
@Keep
@JsonClass(generateAdapter = true)
data class PlanSheetModel(
    @Json(name = "planId") val planId: Long = 0,                 // Sheet Column: "Plan ID"
    @Json(name = "memberId") val memberId: String,               // Sheet Column: "Member ID"
    @Json(name = "planNumber") val planNumber: Int,              // Sheet Column: "Plan #"
    @Json(name = "monthlyAmount") val monthlyAmount: Double = 500.0, // Sheet Column: "Monthly Amount"
    @Json(name = "durationMonths") val durationMonths: Int = 24, // Sheet Column: "Duration (Months)"
    @Json(name = "startDate") val startDate: String,            // Sheet Column: "Start Date"
    @Json(name = "expectedCompletionDate") val expectedCompletionDate: String, // Sheet Column: "Expected Completion"
    @Json(name = "status") val status: String = "Active"         // Sheet Column: "Status"
)

/**
 * Type-safe Kotlin data class representing a Payment / Installment structure
 * matching the columns in the Google Sheet.
 */
@Keep
@JsonClass(generateAdapter = true)
data class PaymentSheetModel(
    @Json(name = "installmentId") val installmentId: Long = 0,   // Sheet Column: "Installment ID"
    @Json(name = "planId") val planId: Long,                    // Sheet Column: "Plan ID"
    @Json(name = "memberId") val memberId: String,                // Sheet Column: "Member ID"
    @Json(name = "monthNumber") val monthNumber: Int,            // Sheet Column: "Month #" (1 to 24)
    @Json(name = "dueDate") val dueDate: String,                 // Sheet Column: "Due Date"
    @Json(name = "amount") val amount: Double = 500.0,          // Sheet Column: "Amount Paid"
    @Json(name = "status") val status: String = "Pending",      // Sheet Column: "Status" (Paid / Pending)
    @Json(name = "paymentDate") val paymentDate: String? = null, // Sheet Column: "Payment Date"
    @Json(name = "transactionNumber") val transactionNumber: String? = null, // Sheet Column: "Txn Number"
    @Json(name = "remarks") val remarks: String? = null          // Sheet Column: "Remarks"
)

/**
 * Type-safe Kotlin data class representing a Lucky Draw Winner structure
 * matching the columns in the Google Sheet.
 */
@Keep
@JsonClass(generateAdapter = true)
data class WinnerSheetModel(
    @Json(name = "memberId") val memberId: String,               // Sheet Column: "Member ID"
    @Json(name = "name") val name: String,                       // Sheet Column: "Winner Name"
    @Json(name = "monthName") val monthName: String,             // Sheet Column: "Month / Draw"
    @Json(name = "prizeAmount") val prizeAmount: String = "₹12,000", // Sheet Column: "Prize Amount"
    @Json(name = "dateAnnounced") val dateAnnounced: String,     // Sheet Column: "Date Announced"
    @Json(name = "remarks") val remarks: String = "Committee Lucky Draw Winner", // Sheet Column: "Remarks"
    @Json(name = "isActive") val isActive: Boolean = true        // Sheet Column: "Is Active"
)

/**
 * Type-safe Kotlin data class representing an Announcement / Popup Notice structure
 * matching the columns in the Google Sheet.
 */
@Keep
@JsonClass(generateAdapter = true)
data class AnnouncementSheetModel(
    @Json(name = "id") val id: String,                           // Sheet Column: "Announcement ID"
    @Json(name = "title") val title: String,                     // Sheet Column: "Title"
    @Json(name = "message") val message: String,                 // Sheet Column: "Message"
    @Json(name = "datePosted") val datePosted: String,           // Sheet Column: "Date Posted"
    @Json(name = "category") val category: String = "Notice",    // Sheet Column: "Category"
    @Json(name = "isActive") val isActive: Boolean = true,       // Sheet Column: "Is Active"
    @Json(name = "mustAcknowledgeOnLogin") val mustAcknowledgeOnLogin: Boolean = true, // Sheet Column: "Popup On Login"
    @Json(name = "author") val author: String = "Qurratulain Committee" // Sheet Column: "Author"
)

/**
 * Type-safe Kotlin data class representing an Asset structure
 * matching the columns in the Google Sheet.
 */
@Keep
@JsonClass(generateAdapter = true)
data class AssetSheetModel(
    @Json(name = "assetId") val assetId: String,
    @Json(name = "assetName") val assetName: String,
    @Json(name = "category") val category: String = "General",
    @Json(name = "livePrice") val livePrice: Double = 0.0,
    @Json(name = "googleFinanceFormula") val googleFinanceFormula: String = "",
    @Json(name = "tickerSymbol") val tickerSymbol: String = "",
    @Json(name = "lastUpdated") val lastUpdated: String = ""
)

/**
 * Type-safe Kotlin data class representing a SIP Transaction structure
 * matching the columns in the Google Sheet.
 */
@Keep
@JsonClass(generateAdapter = true)
data class SipTransactionSheetModel(
    @Json(name = "transactionId") val transactionId: String,
    @Json(name = "memberId") val memberId: String,
    @Json(name = "assetId") val assetId: String,
    @Json(name = "type") val type: String = "BUY",
    @Json(name = "amount") val amount: Double = 0.0,
    @Json(name = "units") val units: Double = 0.0,
    @Json(name = "date") val date: String,
    @Json(name = "remarks") val remarks: String = ""
)

/**
 * Container payload model for syncing all entities to/from Google Sheets API.
 */
@Keep
@JsonClass(generateAdapter = true)
data class SheetSyncPayload(
    @Json(name = "action") val action: String = "SYNC_ALL",
    @Json(name = "app") val app: String = "Quantum Investment",
    @Json(name = "members") val members: List<MemberSheetModel> = emptyList(),
    @Json(name = "plans") val plans: List<PlanSheetModel> = emptyList(),
    @Json(name = "installments") val installments: List<PaymentSheetModel> = emptyList(),
    @Json(name = "winners") val winners: List<WinnerSheetModel> = emptyList(),
    @Json(name = "announcements") val announcements: List<AnnouncementSheetModel> = emptyList(),
    @Json(name = "assets") val assets: List<AssetSheetModel> = emptyList(),
    @Json(name = "sip_transactions") val sip_transactions: List<SipTransactionSheetModel> = emptyList()
)

/**
 * Response model received from Google Apps Script Web App execution.
 */
@Keep
@JsonClass(generateAdapter = true)
data class SheetSyncResponse(
    @Json(name = "status") val status: String,
    @Json(name = "message") val message: String? = null,
    @Json(name = "members") val members: List<MemberSheetModel>? = null,
    @Json(name = "plans") val plans: List<PlanSheetModel>? = null,
    @Json(name = "installments") val installments: List<PaymentSheetModel>? = null,
    @Json(name = "winners") val winners: List<WinnerSheetModel>? = null,
    @Json(name = "announcements") val announcements: List<AnnouncementSheetModel>? = null,
    @Json(name = "assets") val assets: List<AssetSheetModel>? = null,
    @Json(name = "sip_transactions") val sip_transactions: List<SipTransactionSheetModel>? = null
)

