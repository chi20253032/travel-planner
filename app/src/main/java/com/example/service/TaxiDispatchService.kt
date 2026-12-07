package com.example.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.data.models.TravelPlan
import java.time.LocalDate
import java.time.ZoneId

object TaxiDispatchService {

    fun buildQuotes(
        context: Context,
        origin: String,
        destination: String,
        distanceKm: Double,
        hasChildSeat: Boolean,
        language: AppLanguage = AppLanguage.JA
    ): List<TaxiProviderQuote> = SharedTaxiCatalog.buildQuotes(
        origin = origin,
        destination = destination,
        distanceKm = distanceKm,
        hasChildSeat = hasChildSeat,
        language = language,
        isAppInstalled = { pkg -> isPackageInstalled(context, pkg) }
    )

    private fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        }.getOrDefault(false)
    }

    fun launchDispatch(context: Context, quote: TaxiProviderQuote): Boolean {
        val tryApp = if (quote.isAppInstalled) {
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(quote.deepLinkUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        } else {
            false
        }
        if (tryApp) return true

        return runCatching {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(quote.webFallbackUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webIntent)
            true
        }.getOrDefault(false)
    }
}

object CalendarIntegrationHelper {
    fun launchAddToGoogleCalendar(
        context: Context,
        plan: TravelPlan,
        language: AppLanguage = AppLanguage.JA
    ): Boolean {
        val strings = AppLocalization.stringsFor(language)
        val startMillis = runCatching {
            if (plan.startDateString.isNotBlank()) {
                LocalDate.parse(plan.startDateString)
                    .atTime(9, 0)
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            } else {
                System.currentTimeMillis() + 86_400_000L
            }
        }.getOrDefault(System.currentTimeMillis() + 86_400_000L)

        val endMillis = startMillis + 8 * 3_600_000L
        return runCatching {
            val intent = Intent(Intent.ACTION_INSERT).apply {
                data = CalendarContract.Events.CONTENT_URI
                putExtra(CalendarContract.Events.TITLE, plan.title)
                putExtra(CalendarContract.Events.EVENT_LOCATION, plan.destinations)
                putExtra(
                    CalendarContract.Events.DESCRIPTION,
                    "${strings.extra.printMetaTransport}: ${plan.transport}\n" +
                        "${strings.extra.printMetaLodging}: ${plan.accommodation}\n" +
                        "${strings.extra.shareMdMemo}: ${plan.memo}"
                )
                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
