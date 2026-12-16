package com.stpplay.android.data

/**
 * Erros que o ViewModel mostra ao usuário. O texto fica nas telas (strings.xml), no idioma
 * escolhido no app — o ViewModel só diz *qual* erro aconteceu.
 */
sealed interface AppError {
    data object FillCredentials : AppError
    data object FillM3u : AppError
    data object InvalidM3u : AppError
    data class M3uRetrying(val attempt: Int, val max: Int) : AppError
    data object M3uFailed : AppError
    data object WrongCredentials : AppError
    /** O servidor conectou mas não respondeu ao login: quase sempre usuário/senha errados. */
    data object WrongCredentialsOrServerDown : AppError
    data object NoConnection : AppError
    data object SubscriptionExpired : AppError
    data class NotRenewedYet(val expiryDate: String) : AppError
    data object ServerUnreachable : AppError
    data object VerifyFailed : AppError

    /** Assinatura vencida: a tela oferece "Já renovei, atualizar". */
    val canRefreshSubscription: Boolean get() = this is SubscriptionExpired || this is NotRenewedYet
}
