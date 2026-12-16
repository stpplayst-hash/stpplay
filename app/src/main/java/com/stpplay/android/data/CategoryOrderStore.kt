package com.stpplay.android.data

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ordem das categorias como o servidor (painel Xtream) as entrega.
 * Gravada a cada atualização da lista; as telas usam para mostrar as categorias na mesma ordem do painel.
 */
@Singleton
class CategoryOrderStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences("category_order_prefs", Context.MODE_PRIVATE)

    private val _orders = MutableStateFlow(load())
    val orders: StateFlow<Map<ContentType, List<String>>> = _orders.asStateFlow()

    private fun load(): Map<ContentType, List<String>> =
        ContentType.entries.associateWith { type ->
            prefs.getString(type.name, null)?.split(SEP)?.filter { it.isNotEmpty() }.orEmpty()
        }

    fun save(type: ContentType, names: List<String>) {
        val clean = names.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (clean.isEmpty()) return // falha no servidor: mantém a ordem anterior
        prefs.edit { putString(type.name, clean.joinToString(SEP)) }
        _orders.value = _orders.value + (type to clean)
    }

    fun clear() {
        prefs.edit { clear() }
        _orders.value = load()
    }

    private companion object {
        const val SEP = "\n"
    }
}
