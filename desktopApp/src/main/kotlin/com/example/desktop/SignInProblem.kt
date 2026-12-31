package com.example.desktop

/** What Google answers to a sign-in that failed, in words for the family. Anything unknown stays as it came. */
internal fun signInProblem(answer: String): String = PROBLEMS.firstOrNull { (signs, _) -> signs.any { it in answer } }?.second
    ?: answer.ifBlank { "サインインできませんでした。もう一度試してください" }

private val PROBLEMS = listOf(
    listOf("INVALID_LOGIN_CREDENTIALS", "INVALID_PASSWORD", "EMAIL_NOT_FOUND") to "メールアドレスかパスワードがちがいます",
    listOf("INVALID_EMAIL", "Invalid email") to "メールアドレスの形がちがいます",
    listOf("EMAIL_EXISTS") to "このメールアドレスはもう使われています。「サインイン」のほうを選んでください",
    listOf("WEAK_PASSWORD", "Password must") to "パスワードは6文字以上にしてください",
    listOf("OPERATION_NOT_ALLOWED", "PASSWORD_LOGIN_DISABLED") to "このアプリでは、メールでのサインインは使えません。「スマホで」のほうを使ってください",
    listOf("TOO_MANY_ATTEMPTS") to "何度もまちがえたため、少しの間止まっています。しばらくしてからもう一度試してください",
    listOf("USER_DISABLED") to "このアカウントは止められています",
    listOf("INVALID_IDP_RESPONSE", "ID token", "stale to sign-in") to "Googleの証明が使えませんでした。もう一度最初から試してください",
    listOf("access_denied") to "Googleの画面で取りやめました",
    listOf("redirect_uri", "invalid_client", "unauthorized_client", "client_secret", "OAuth") to "このクライアントIDでは、ブラウザーからサインインできません。「スマホで」のほうを使ってください",
    listOf("System browser") to "ブラウザーを開けませんでした"
)
