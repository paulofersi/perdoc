package com.paulofersi.perdoc

data class EscalaMedico(
    val medicoId: String = "",
    val diasSemana: List<Int> = emptyList(),
    val horaInicio: String = "",
    val horaFim: String = "",
    val duracaoMinutos: Int = 0
) {
    companion object {
        fun diasSemanaDoCampoFirestore(raw: Any?, fallback: List<Int>): List<Int> {
            val parsed = (raw as? List<*>)?.mapNotNull { (it as? Number)?.toInt() }.orEmpty()
            return parsed.ifEmpty { fallback }
        }
    }

    fun contemDiaAtendimento(dayOfWeek: Int): Boolean =
        diasSemana.any { it == dayOfWeek }
}
