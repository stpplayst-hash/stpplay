package com.stpplay.android.data

/**
 * Regra de acesso aos downloads (assistir offline).
 *
 * - Assinatura de teste: nunca.
 * - Assinatura paga (quinzenal, mensal...): só enquanto não vencer. O servidor não informa o tipo
 *   de plano, só a data de vencimento, então a regra vale para qualquer plano pago.
 * - Vencida: os downloads ficam guardados, mas bloqueados; voltam a abrir quando a assinatura
 *   é renovada (o app recebe a nova data de vencimento do servidor).
 */
object OfflinePolicy {

    enum class Block { NONE, NO_ACCOUNT, TRIAL, EXPIRED }

    fun check(info: UserInfo?, now: Long): Block {
        if (info == null) return Block.NO_ACCOUNT
        if (info.isTrial) return Block.TRIAL
        val status = info.status.lowercase()
        if (status.contains("expir") || status.contains("inativ") || status.contains("disabl") || status.contains("banned")) {
            return Block.EXPIRED
        }
        // Sem data de vencimento = assinatura sem prazo
        val expiry = info.expiryTimestamp ?: return Block.NONE
        return if (now < expiry) Block.NONE else Block.EXPIRED
    }

    /**
     * "Agora" à prova de relógio atrasado: nunca anterior ao último horário já visto pelo app.
     * Sem isso, bastaria voltar a data do celular para continuar assistindo depois de vencer.
     */
    fun effectiveNow(deviceNow: Long, lastSeen: Long): Long = maxOf(deviceNow, lastSeen)
}
