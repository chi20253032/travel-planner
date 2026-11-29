package com.example.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import com.example.data.models.TravelPlan
import java.net.URLEncoder
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

data class TaxiProviderQuote(
    val providerId: String,
    val displayName: String,
    val vehicleType: String,
    val estimatedFareJpy: Long,
    val estimatedMinutes: Int,
    val areaNote: String,
    val packageName: String,
    val isAppInstalled: Boolean,
    val deepLinkUrl: String,
    val webFallbackUrl: String
)

object TaxiDispatchService {

    fun buildQuotes(
        context: Context,
        origin: String,
        destination: String,
        distanceKm: Double,
        hasChildSeat: Boolean
    ): List<TaxiProviderQuote> {
        val safeKm = distanceKm.coerceIn(1.0, 120.0)
        val encOrigin = URLEncoder.encode(origin, "UTF-8")
        val encDest = URLEncoder.encode(destination, "UTF-8")
        val childSeatExtra = if (hasChildSeat) 500L else 0L

        val baseGo = (500 + (safeKm * 410).roundToInt() + childSeatExtra).toLong()
        val baseUber = (550 + (safeKm * 430).roundToInt() + childSeatExtra).toLong()
        val baseDidi = (480 + (safeKm * 395).roundToInt() + childSeatExtra).toLong()
        val baseWaymo = (600 + (safeKm * 440).roundToInt()).toLong()

        val etaMin = (safeKm / 26.0 * 60.0).roundToInt().coerceIn(5, 180)

        return listOf(
            TaxiProviderQuote(
                providerId = "GO",
                displayName = "GO タクシー",
                vehicleType = "JPN TAXI (スライドドア・ベビーカー積載◯)",
                estimatedFareJpy = baseGo,
                estimatedMinutes = etaMin,
                areaNote = "日本全国46都道府県対応・優先配車対応",
                packageName = "com.dena.automotive.taxibell",
                isAppInstalled = isPackageInstalled(context, "com.dena.automotive.taxibell"),
                deepLinkUrl = "taxibell://",
                webFallbackUrl = "https://go.goinc.jp/"
            ),
            TaxiProviderQuote(
                providerId = "Uber",
                displayName = "Uber Taxi",
                vehicleType = "スタンダード / プレミアムミニバン",
                estimatedFareJpy = baseUber,
                estimatedMinutes = etaMin + 2,
                areaNote = "主要都市・観光地・空港送迎に対応",
                packageName = "com.ubercab",
                isAppInstalled = isPackageInstalled(context, "com.ubercab"),
                deepLinkUrl = "uber://?action=setPickup&pickup=my_location&dropoff[nickname]=$encDest",
                webFallbackUrl = "https://m.uber.com/ul/?action=setPickup&dropoff[nickname]=$encDest"
            ),
            TaxiProviderQuote(
                providerId = "DiDi",
                displayName = "DiDi モビリティ",
                vehicleType = "エコノミー / チャイルド対応タクシー",
                estimatedFareJpy = baseDidi,
                estimatedMinutes = etaMin + 1,
                areaNote = "大阪・京都・東京・福岡エリアで配車充実",
                packageName = "com.didiglobal.passenger",
                isAppInstalled = isPackageInstalled(context, "com.didiglobal.passenger"),
                deepLinkUrl = "didipas://",
                webFallbackUrl = "https://didimobility.co.jp/"
            ),
            TaxiProviderQuote(
                providerId = "Waymo",
                displayName = "Waymo One (海外・都市実証)",
                vehicleType = "Waymo 自動運転EV (Jaguar I-PACE)",
                estimatedFareJpy = baseWaymo,
                estimatedMinutes = etaMin + 3,
                areaNote = "対象エリア（米国主要都市・東京実証確認）のみ運行",
                packageName = "com.waymo.carapp",
                isAppInstalled = isPackageInstalled(context, "com.waymo.carapp"),
                deepLinkUrl = "https://waymo.com/waymo-one/",
                webFallbackUrl = "https://waymo.com/waymo-one/?origin=$encOrigin"
            )
        )
    }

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
    fun launchAddToGoogleCalendar(context: Context, plan: TravelPlan): Boolean {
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
                    "交通: ${plan.transport}\n宿泊: ${plan.accommodation}\nメモ: ${plan.memo}"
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
