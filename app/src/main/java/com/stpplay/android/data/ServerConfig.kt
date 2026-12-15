package com.stpplay.android.data

/**
 * Servidores Xtream (DNS) do STP PLAY. Único lugar para trocar a DNS do app.
 *
 * O app tenta primeiro o último servidor que funcionou (salvo pelo AuthManager) e depois
 * os desta lista, na ordem. Instalações antigas que tenham outro servidor salvo continuam
 * nele enquanto funcionar; se falhar, passam para os servidores desta lista.
 */
object ServerConfig {
    val XTREAM_SERVERS: List<String> = listOf(
        "http://stpsafu.com"
    )

    val DEFAULT_SERVER: String = XTREAM_SERVERS.first()

    /** Servidor salvo (se houver) seguido dos oficiais, sem repetir. */
    fun serversToTry(savedUrl: String?): List<String> =
        (listOfNotNull(savedUrl) + XTREAM_SERVERS).distinct()
}
