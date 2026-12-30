package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.db.InstallmentEntity
import com.example.data.db.MemberEntity
import com.example.ui.viewmodel.AnnouncementModel
import java.net.URLEncoder

object WhatsAppHelper {

    fun sendPaymentReceipt(
        context: Context,
        member: MemberEntity,
        installment: InstallmentEntity,
        totalPaidMonths: Int = 0,
        totalPaidAmount: Int = 0,
        remainingAmount: Int = 0,
        isHindi: Boolean = true
    ) {
        val cleanPhone = member.mobile.filter { it.isDigit() }
        val phoneWithCountry = when {
            cleanPhone.length == 10 -> "91$cleanPhone"
            cleanPhone.startsWith("91") && cleanPhone.length == 12 -> cleanPhone
            else -> cleanPhone
        }

        val txnId = installment.transactionNumber?.takeIf { it.isNotBlank() }
            ?: "REC-${System.currentTimeMillis().toString().takeLast(6)}"
        val payDate = installment.paymentDate?.takeIf { it.isNotBlank() } ?: "आज"
        val method = installment.remarks?.takeIf { it.isNotBlank() } ?: "Online / Cash"

        // Exact pure Hindi receipt format requested by user
        val message = """
            🧾 *QUANTUM INVESTMENT*
            ━━━━━━━━━━━━━━━━━━━━
            प्रिय *${member.name}*,
            आपकी किश्त का भुगतान सफलतापूर्वक प्राप्त हो गया है।

            📌 *भुगतान विवरण:*
            • सदस्य आईडी (Member ID): *${member.memberId}*
            • किश्त माह (Month): *महीना ${installment.monthNumber}*
            • जमा राशि (Amount Paid): *₹${installment.amount.toInt()}*
            • भुगतान तिथि (Date): *${payDate}*

            📊 *खाता स्थिति:*
            • अब तक कुल जमा: *${totalPaidMonths} महीने (₹${totalPaidAmount})*
            • शेष राशि: *₹${remainingAmount}*
            • कुल योजना राशि: *₹12,000*

            🙏 धन्यवाद!
            *QUANTUM INVESTMENT*
            _managing your assets_
        """.trimIndent()

        openWhatsApp(context, phoneWithCountry, message)
    }

    fun sendAnnouncementToWhatsApp(
        context: Context,
        phone: String,
        announcement: AnnouncementModel,
        isHindi: Boolean = true
    ) {
        val cleanPhone = phone.filter { it.isDigit() }
        val phoneWithCountry = if (cleanPhone.length == 10) "91$cleanPhone" else cleanPhone

        val message = """
            *📢 कुर्रतुल ऐन कमेटी - महत्वपूर्ण घोषणा*
            ━━━━━━━━━━━━━━━━━━━━
            *${announcement.title}*
            _दिनांक: ${announcement.datePosted}_

            ${announcement.message}

            ━━━━━━━━━━━━━━━━━━━━
            _Qurratulain Committee Management_
        """.trimIndent()

        openWhatsApp(context, phoneWithCountry, message)
    }

    private fun openWhatsApp(context: Context, phone: String, message: String) {
        try {
            val encodedMessage = URLEncoder.encode(message, "UTF-8")
            val url = if (phone.isNotBlank()) {
                "https://api.whatsapp.com/send?phone=$phone&text=$encodedMessage"
            } else {
                "https://api.whatsapp.com/send?text=$encodedMessage"
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse(url)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            // Fallback to standard share intent if WhatsApp direct URL fails
            try {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share Receipt via"))
            } catch (ex: Exception) {
                Toast.makeText(context, "WhatsApp open karne me samasya: ${ex.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }
}
