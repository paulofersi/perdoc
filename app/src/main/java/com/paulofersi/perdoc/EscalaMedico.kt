package com.paulofersi.perdoc

data class EscalaMedico(
    val medicoId: String = "",
    val diasSemana: List<Int> = emptyList(),
    val horaInicio: String = "",
    val horaFim: String = "",
    val duracaoMinutos: Int = 0
)
