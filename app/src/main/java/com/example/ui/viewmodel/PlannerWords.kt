package com.example.ui.viewmodel

import com.example.core.i18n.AppLanguage
import com.example.service.ShioriPortableBundle
import kotlinx.coroutines.flow.first

internal fun sharedCopySuffix(lang: AppLanguage): String = when (AppLanguage.resolveEffective(lang)) {
    AppLanguage.JA -> "(共有コピー)"
    AppLanguage.EN, AppLanguage.SYSTEM -> "(Shared Copy)"
    AppLanguage.ZH_CN -> "(共享副本)"
    AppLanguage.ZH_TW -> "(共享複本)"
    AppLanguage.KO -> "(공유 사본)"
    AppLanguage.ES -> "(Copia compartida)"
    AppLanguage.FR -> "(Copie partagée)"
    AppLanguage.DE -> "(Geteilte Kopie)"
    AppLanguage.PT -> "(Cópia compartilhada)"
}

internal fun hydrationGoalAlert(lang: AppLanguage): Pair<String, String> = when (AppLanguage.resolveEffective(lang)) {
    AppLanguage.JA -> "本日の水分補給目標を達成！" to "熱中症対策バッチリです。"
    AppLanguage.EN, AppLanguage.SYSTEM -> "Daily hydration goal reached!" to "Great job keeping everyone hydrated."
    AppLanguage.ZH_CN -> "已达成今日饮水目标！" to "补水防暑做得非常棒。"
    AppLanguage.ZH_TW -> "已達成今日飲水目標！" to "補水防暑做得非常棒。"
    AppLanguage.KO -> "오늘의 수분 섭취 목표 달성!" to "수분 보충을 잘 지키고 있어요."
    AppLanguage.ES -> "Objetivo diario de hidratación logrado" to "Buen trabajo cuidando la hidratación familiar."
    AppLanguage.FR -> "Objectif d'hydratation quotidien atteint" to "Bravo pour cette bonne hydratation en famille."
    AppLanguage.DE -> "Tagesziel für Flüssigkeitszufuhr erreicht" to "Gut gemacht bei der Familienhydratation."
    AppLanguage.PT -> "Meta diária de hidratação atingida" to "Ótimo trabalho mantendo a família hidratada."
}

internal fun inviteIssuedToast(code: String, lang: AppLanguage): String = when (AppLanguage.resolveEffective(lang)) {
    AppLanguage.JA -> "家族招待コード「$code」を発行しました"
    AppLanguage.EN, AppLanguage.SYSTEM -> "Issued family invite code \"$code\""
    AppLanguage.ZH_CN -> "已生成家庭邀请码「$code」"
    AppLanguage.ZH_TW -> "已產生家庭邀請碼「$code」"
    AppLanguage.KO -> "가족 초대 코드 \"$code\"가 발급되었습니다"
    AppLanguage.ES -> "Código de invitación «$code» emitido"
    AppLanguage.FR -> "Code d'invitation « $code » généré"
    AppLanguage.DE -> "Einladungscode „$code“ erstellt"
    AppLanguage.PT -> "Código de convite \"$code\" gerado"
}

internal fun inviteLocalJoinedToast(code: String, contact: String, lang: AppLanguage): String =
    when (AppLanguage.resolveEffective(lang)) {
        AppLanguage.JA -> "招待コード $code ($contact) で参加確定しました！"
        AppLanguage.EN, AppLanguage.SYSTEM -> "Confirmed invite $code ($contact)!"
        AppLanguage.ZH_CN -> "已通过邀请码 $code ($contact) 确认加入！"
        AppLanguage.ZH_TW -> "已透過邀請碼 $code ($contact) 確認加入！"
        AppLanguage.KO -> "초대 코드 $code ($contact) 참여가 확정되었습니다!"
        AppLanguage.ES -> "Invitación $code ($contact) confirmada"
        AppLanguage.FR -> "Invitation $code ($contact) confirmée"
        AppLanguage.DE -> "Einladung $code ($contact) bestätigt"
        AppLanguage.PT -> "Convite $code ($contact) confirmado"
    }

internal fun agentMemoryInputRequiredToast(lang: AppLanguage): String =
    when (AppLanguage.resolveEffective(lang)) {
        AppLanguage.JA -> "項目と内容の両方を入力してください"
        AppLanguage.EN, AppLanguage.SYSTEM -> "Enter both key and value"
        AppLanguage.ZH_CN -> "请同时输入项目名和内容"
        AppLanguage.ZH_TW -> "請同時輸入項目名與內容"
        AppLanguage.KO -> "항목과 내용을 모두 입력하세요"
        AppLanguage.ES -> "Introduce tanto la clave como el valor"
        AppLanguage.FR -> "Saisissez la clé et la valeur"
        AppLanguage.DE -> "Bitte Schlüssel und Wert eingeben"
        AppLanguage.PT -> "Informe a chave e o conteúdo"
    }

internal fun refinePromptRequiredToast(lang: AppLanguage): String =
    when (AppLanguage.resolveEffective(lang)) {
        AppLanguage.JA -> "修正内容を入力してください。"
        AppLanguage.EN, AppLanguage.SYSTEM -> "Please enter refinement instructions."
        AppLanguage.ZH_CN -> "请输入修改要求。"
        AppLanguage.ZH_TW -> "請輸入修改需求。"
        AppLanguage.KO -> "수정할 내용을 입력하세요."
        AppLanguage.ES -> "Introduce las instrucciones de mejora."
        AppLanguage.FR -> "Saisissez vos instructions d'amélioration."
        AppLanguage.DE -> "Bitte Änderungswünsche eingeben."
        AppLanguage.PT -> "Digite as instruções de ajuste."
    }

internal fun portableImportDoneToast(bundles: List<ShioriPortableBundle>, lang: AppLanguage): String =
    if (bundles.size == 1) {
        val title = bundles.first().plan.title
        when (AppLanguage.resolveEffective(lang)) {
            AppLanguage.JA -> "「$title」をインポートしました！"
            AppLanguage.EN, AppLanguage.SYSTEM -> "Imported \"$title\"!"
            AppLanguage.ZH_CN -> "已导入「$title」！"
            AppLanguage.ZH_TW -> "已匯入「$title」！"
            AppLanguage.KO -> "\"$title\" 일정을 가져왔습니다!"
            AppLanguage.ES -> "¡«$title» importado!"
            AppLanguage.FR -> "« $title » importé !"
            AppLanguage.DE -> "„$title“ importiert!"
            AppLanguage.PT -> "\"$title\" importado!"
        }
    } else {
        val count = bundles.size
        when (AppLanguage.resolveEffective(lang)) {
            AppLanguage.JA -> "${count}件の旅行プランをまとめてインポートしました！"
            AppLanguage.EN, AppLanguage.SYSTEM -> "Imported $count trip plans!"
            AppLanguage.ZH_CN -> "已批量导入 $count 份旅行计划！"
            AppLanguage.ZH_TW -> "已批次匯入 $count 份旅行計畫！"
            AppLanguage.KO -> "${count}개의 여행 일정을 모두 가져왔습니다!"
            AppLanguage.ES -> "¡$count planes de viaje importados!"
            AppLanguage.FR -> "$count programmes de voyage importés !"
            AppLanguage.DE -> "$count Reisepläne importiert!"
            AppLanguage.PT -> "$count planos de viagem importados!"
        }
    }
