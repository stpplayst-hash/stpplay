package com.stpplay.android

import com.stpplay.android.data.OfflinePolicy
import com.stpplay.android.data.OfflinePolicy.Block
import com.stpplay.android.data.UserInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class OfflinePolicyTest {

    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun info(trial: Boolean = false, status: String = "Active", expiry: Long? = now + 10 * day) =
        UserInfo(username = "u", status = status, expiryDate = "", createdAt = "", isTrial = trial, expiryTimestamp = expiry)

    @Test
    fun paidAndValid_allowed() = assertEquals(Block.NONE, OfflinePolicy.check(info(), now))

    @Test
    fun trial_neverAllowed() = assertEquals(Block.TRIAL, OfflinePolicy.check(info(trial = true), now))

    @Test
    fun expiredByDate_blocked() = assertEquals(Block.EXPIRED, OfflinePolicy.check(info(expiry = now - 1), now))

    @Test
    fun expiredByStatus_blocked() = assertEquals(Block.EXPIRED, OfflinePolicy.check(info(status = "Expired"), now))

    @Test
    fun renewed_allowedAgain() {
        val old = info(expiry = now - day)
        assertEquals(Block.EXPIRED, OfflinePolicy.check(old, now))
        // Servidor devolve a nova data depois da renovação
        assertEquals(Block.NONE, OfflinePolicy.check(old.copy(expiryTimestamp = now + 15 * day), now))
    }

    @Test
    fun noAccount_blocked() = assertEquals(Block.NO_ACCOUNT, OfflinePolicy.check(null, now))

    @Test
    fun noExpiryDate_unlimitedPaid_allowed() = assertEquals(Block.NONE, OfflinePolicy.check(info(expiry = null), now))

    @Test
    fun clockSetBack_doesNotUnlock() {
        val expiry = now + day
        val lastSeen = expiry + day        // o app já viu um horário depois do vencimento
        val tamperedClock = now            // usuário voltou a data do celular
        val effective = OfflinePolicy.effectiveNow(tamperedClock, lastSeen)
        assertEquals(Block.EXPIRED, OfflinePolicy.check(info(expiry = expiry), effective))
    }
}
