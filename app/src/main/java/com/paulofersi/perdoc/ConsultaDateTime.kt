package com.paulofersi.perdoc

import java.util.Calendar

fun Consulta.toStartEpochMillis(): Long? {
    val dataPartes = data.split("/")
    val horaPartes = hora.split(":")
    if (dataPartes.size != 3 || horaPartes.size != 2) return null

    val dia = dataPartes[0].toIntOrNull() ?: return null
    val mes = dataPartes[1].toIntOrNull() ?: return null
    val ano = dataPartes[2].toIntOrNull() ?: return null
    val horaVal = horaPartes[0].toIntOrNull() ?: return null
    val minuto = horaPartes[1].toIntOrNull() ?: return null

    return try {
        Calendar.getInstance().apply {
            isLenient = false
            set(Calendar.YEAR, ano)
            set(Calendar.MONTH, mes - 1)
            set(Calendar.DAY_OF_MONTH, dia)
            set(Calendar.HOUR_OF_DAY, horaVal)
            set(Calendar.MINUTE, minuto)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    } catch (_: IllegalArgumentException) {
        null
    }
}
