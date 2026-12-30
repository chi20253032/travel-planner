package com.example.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.data.models.TravelPlan
import java.time.LocalDate

object TaxiDispatchService {

    fun buildQuotes(
        context: Context,
        origin: String,
        destination: String,
        distanceKm: Double,
        hasChildSeat: Boolean,
        language: AppLanguage = AppLanguage.JA,
        to: Pair<Double, Double>? = null
    ): List<TaxiProviderQuote> = SharedTaxiCatalog.buildQuotes(
        origin = origin,
        destination = destination,
        distanceKm = distanceKm,
        hasChildSeat = hasChildSeat,
        language = language,
        to = to,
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
                val intent = if (quote.deepLinkUrl.isNotBlank()) Intent(Intent.ACTION_VIEW, Uri.parse(quote.deepLinkUrl))
                else checkNotNull(context.packageManager.getLaunchIntentForPackage(quote.packageName))
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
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
        days: Int,
        language: AppLanguage = AppLanguage.JA
    ): Boolean {
        val strings = AppLocalization.stringsFor(language)
        // All days of the trip. Calendars count whole days from midnight in world time.
        val first = runCatching { LocalDate.parse(com.example.domain.TripDates.kept(plan.startDateString)) }.getOrElse { LocalDate.now().plusDays(1) }
        val startMillis = first.toEpochDay() * 86_400_000L
        val endMillis = startMillis + days * 86_400_000L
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
                putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
