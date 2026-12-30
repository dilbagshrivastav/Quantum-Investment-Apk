package com.example.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import java.net.URLEncoder
import java.util.Calendar

object ReminderNotificationHelper {

    private const val CHANNEL_ID = "quantum_installment_reminder_channel"
    private const val CHANNEL_NAME = "₹500 Installment Reminders"
    private const val NOTIFICATION_ID = 5005

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, importance).apply {
                description = "Monthly ₹500 installment payment reminders before 5th of every month"
                enableVibration(true)
            }
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun showLocalInstallmentAlert(
        context: Context,
        memberName: String,
        isOverdue: Boolean,
        daysLeft: Int,
        isHindi: Boolean = false
    ) {
        createNotificationChannel(context)

        val title = when {
            isOverdue -> if (isHindi) "🚨 किश्त ओवरड्यू (Late) - ₹500" else "🚨 Overdue Alert - ₹500 Installment"
            daysLeft == 0 -> if (isHindi) "⚠️ अंतिम दिन: ₹500 किश्त आज 5 तारीख को देय है" else "⚠️ Last Day: ₹500 Installment Due Today!"
            daysLeft == 1 -> if (isHindi) "⏳ 1 दिन शेष: ₹500 किश्त 5 तारीख तक जमा करें" else "⏳ 1 Day Left: ₹500 Installment Due Tomorrow"
            else -> if (isHindi) "📅 ₹500 मासिक किश्त देय (5 तारीख तक जमा करें)" else "📅 ₹500 Monthly Installment Due by 5th"
        }

        val message = when {
            isOverdue -> if (isHindi) "नमस्ते $memberName जी, 5 तारीख बीत चुकी है। कृपया अपनी ₹500 किश्त तुरंत जमा करें।" 
                         else "Hello $memberName, 5th has passed. Please pay your ₹500 installment promptly."
            daysLeft == 0 -> if (isHindi) "नमस्ते $memberName जी, आज 5 तारीख अंतिम दिन है। ऐप में UPI द्वारा किश्त जमा करें।"
                            else "Hello $memberName, today is the 5th (Last day). Please pay via UPI in the app."
            else -> if (isHindi) "नमस्ते $memberName जी, इस माह की ₹500 किश्त 5 तारीख तक देय है। समय पर भुगतान करें।"
                    else "Hello $memberName, your ₹500 monthly installment is due by 5th. Tap to view payment details."
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        try {
            val notificationManager = NotificationManagerCompat.from(context)
            notificationManager.notify(NOTIFICATION_ID, builder.build())
        } catch (e: SecurityException) {
            // Android 13+ POST_NOTIFICATIONS runtime permission catch
        }
    }

    /**
     * Generates a prefilled WhatsApp link to remind a specific member
     */
    fun openWhatsAppReminder(
        context: Context,
        mobileNumber: String,
        memberName: String,
        monthName: String,
        isOverdue: Boolean,
        isHindi: Boolean = true
    ) {
        val cleanMobile = mobileNumber.replace(Regex("[^0-9]"), "").let {
            if (it.length == 10) "91$it" else it
        }

        val textHindi = if (isOverdue) {
            """
            *QUANTUM INVESTMENT - जरूरी सूचना* 🚨
            
            नमस्ते *$memberName* जी,
            आपकी *$monthName* माह की *₹500* की किश्त 5 तारीख तक देय थी जो कि अभी लंबित (Pending) है।
            
            कृपया असुविधा से बचने के लिए अपनी ₹500 की किश्त तुरंत जमा करें।
            UPI / QR कोड ऐप में उपलब्ध है।
            
            धन्यवाद!
            *क्वांटम इन्वेस्टमेंट कमेटी*
            """.trimIndent()
        } else {
            """
            *QUANTUM INVESTMENT - मासिक किश्त रिमाइंडर* 🔔
            
            नमस्ते *$memberName* जी,
            आपकी *$monthName* माह की *₹500* की मासिक किश्त 5 तारीख तक देय है।
            
            कृपया समय पर (5 तारीख तक) अपनी किश्त जमा करके कमेटी को सुचारू रखने में सहयोग करें।
            UPI / QR कोड ऐप में उपलब्ध है।
            
            धन्यवाद!
            *क्वांटम इन्वेस्टमेंट कमेटी*
            """.trimIndent()
        }

        val textEnglish = if (isOverdue) {
            """
            *QUANTUM INVESTMENT - URGENT OVERDUE NOTICE* 🚨
            
            Hello *$memberName*,
            Your monthly installment of *₹500* for *$monthName* was due on the 5th and is currently *OVERDUE*.
            
            Please clear your payment of ₹500 immediately via the app to avoid penalty or disruption.
            
            Thank you,
            *Quantum Investment Committee*
            """.trimIndent()
        } else {
            """
            *QUANTUM INVESTMENT - Monthly Reminder* 🔔
            
            Hello *$memberName*,
            A gentle reminder that your *₹500* installment for *$monthName* is due by the *5th*.
            
            Please complete your payment before the 5th. UPI / QR details are available in the app.
            
            Thank you,
            *Quantum Investment Committee*
            """.trimIndent()
        }

        val message = if (isHindi) textHindi else textEnglish
        val encodedMessage = URLEncoder.encode(message, "UTF-8")

        val uri = if (cleanMobile.isNotBlank()) {
            Uri.parse("https://api.whatsapp.com/send?phone=$cleanMobile&text=$encodedMessage")
        } else {
            Uri.parse("https://api.whatsapp.com/send?text=$encodedMessage")
        }

        val intent = Intent(Intent.ACTION_VIEW, uri)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            android.widget.Toast.makeText(context, "WhatsApp not installed or error opening", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Calculates current day of month and status for ₹500 installment due on 5th
     */
    fun getDueStatus(): InstallmentDueInfo {
        val calendar = Calendar.getInstance()
        val currentDay = calendar.get(Calendar.DAY_OF_MONTH)
        val monthNames = arrayOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )
        val monthNamesHi = arrayOf(
            "जनवरी", "फरवरी", "मार्च", "अप्रैल", "मई", "जून",
            "जुलाई", "अगस्त", "सितंबर", "अक्टूबर", "नवंबर", "दिसंबर"
        )
        val monthIdx = calendar.get(Calendar.MONTH)
        val monthName = monthNames[monthIdx]
        val monthNameHi = monthNamesHi[monthIdx]

        return when {
            currentDay in 1..4 -> {
                InstallmentDueInfo(
                    currentDay = currentDay,
                    daysLeft = 5 - currentDay,
                    isOverdue = false,
                    isDueToday = false,
                    isUpcoming = true,
                    monthName = monthName,
                    monthNameHi = monthNameHi
                )
            }
            currentDay == 5 -> {
                InstallmentDueInfo(
                    currentDay = currentDay,
                    daysLeft = 0,
                    isOverdue = false,
                    isDueToday = true,
                    isUpcoming = false,
                    monthName = monthName,
                    monthNameHi = monthNameHi
                )
            }
            else -> {
                InstallmentDueInfo(
                    currentDay = currentDay,
                    daysLeft = 0,
                    isOverdue = true,
                    isDueToday = false,
                    isUpcoming = false,
                    monthName = monthName,
                    monthNameHi = monthNameHi
                )
            }
        }
    }
}

data class InstallmentDueInfo(
    val currentDay: Int,
    val daysLeft: Int,
    val isOverdue: Boolean,
    val isDueToday: Boolean,
    val isUpcoming: Boolean,
    val monthName: String,
    val monthNameHi: String
)
