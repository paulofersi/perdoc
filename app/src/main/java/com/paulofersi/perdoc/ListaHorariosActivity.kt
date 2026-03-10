package com.paulofersi.perdoc

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CalendarView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.Calendar
import java.util.Locale

class ListaHorariosActivity : AppCompatActivity() {
    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private lateinit var consultaDbHelper: ConsultaDbHelper
    private lateinit var calendarEscala: CalendarView
    private lateinit var spHorariosDisponiveis: Spinner
    private lateinit var tvDataSelecionada: TextView
    private lateinit var tvInfoHorarios: TextView

    private var medicoId: String = ""
    private var escalaAtual: EscalaMedico? = null
    private var dataSelecionada: String = ""
    private var horariosDisponiveis: List<String> = emptyList()
    private var atualizandoCalendarioProgramaticamente = false

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemePreference.applySavedTheme(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_lista_horarios)
        EdgeToEdgeHelper.apply(this)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()
        consultaDbHelper = ConsultaDbHelper(this)

        medicoId = intent.getStringExtra(EXTRA_MEDICO_ID).orEmpty()
        val nomeMedico = intent.getStringExtra(EXTRA_MEDICO_NOME).orEmpty()
        val especialidade = intent.getStringExtra(EXTRA_MEDICO_ESPECIALIDADE).orEmpty()

        if (medicoId.isBlank()) {
            Toast.makeText(this, getString(R.string.msg_medico_invalido), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        calendarEscala = findViewById(R.id.calendarEscalaMedico)
        calendarEscala.minDate = inicioDoDia(Calendar.getInstance()).timeInMillis
        spHorariosDisponiveis = findViewById(R.id.spHorariosDisponiveis)
        tvDataSelecionada = findViewById(R.id.tvDataSelecionada)
        tvInfoHorarios = findViewById(R.id.tvInfoHorarios)
        findViewById<MaterialToolbar>(R.id.toolbarListaHorarios).setNavigationOnClickListener {
            finish()
        }

        val titulo = if (nomeMedico.isBlank()) {
            getString(R.string.title_lista_horarios_default)
        } else {
            getString(R.string.title_lista_horarios_with_name, nomeMedico)
        }

        findViewById<TextView>(R.id.tvTituloListaHorarios).text = titulo
        findViewById<TextView>(R.id.tvSubtituloListaHorarios).text = especialidade

        atualizarDataSelecionada(calendarEscala.date)
        configurarListenerCalendario()
        carregarEscalaMedico()

        findViewById<Button>(R.id.btnConfirmarConsultaListaHorarios).setOnClickListener {
            confirmarConsulta()
        }

    }

    private fun configurarListenerCalendario() {
        calendarEscala.setOnDateChangeListener { _, year, month, dayOfMonth ->
            if (atualizandoCalendarioProgramaticamente) {
                return@setOnDateChangeListener
            }

            val calendar = Calendar.getInstance().apply {
                set(year, month, dayOfMonth, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }

            val escala = escalaAtual
            if (escala != null && !escala.diasSemana.contains(calendar.get(Calendar.DAY_OF_WEEK))) {
                Toast.makeText(this, getString(R.string.msg_dia_sem_atendimento), Toast.LENGTH_SHORT).show()
                val proximaDataValida = encontrarProximaDataAtendimento(calendar, escala.diasSemana)
                    ?: return@setOnDateChangeListener

                selecionarDataNoCalendario(proximaDataValida)
                carregarHorariosDisponiveis()
                return@setOnDateChangeListener
            }

            atualizarDataSelecionada(calendar.timeInMillis)
            carregarHorariosDisponiveis()
        }
    }

    private fun carregarEscalaMedico() {
        firestore.collection("escalas_medicos")
            .document(medicoId)
            .get()
            .addOnSuccessListener { document ->
                escalaAtual = document.toObject(EscalaMedico::class.java)
                if (escalaAtual == null) {
                    tvInfoHorarios.text = getString(R.string.msg_medico_sem_escala)
                    atualizarSpinnerHorarios(emptyList())
                    return@addOnSuccessListener
                }

                alinharDataAtualComEscala()
                carregarHorariosDisponiveis()
            }
            .addOnFailureListener {
                tvInfoHorarios.text = getString(R.string.msg_medico_sem_escala)
                atualizarSpinnerHorarios(emptyList())
            }
    }

    private fun alinharDataAtualComEscala() {
        val escala = escalaAtual ?: return
        val hoje = inicioDoDia(Calendar.getInstance())
        val dataAtualCalendario = inicioDoDia(
            Calendar.getInstance().apply { timeInMillis = calendarEscala.date }
        )
        val dataBase = if (dataAtualCalendario.before(hoje)) hoje else dataAtualCalendario

        if (escala.diasSemana.contains(dataBase.get(Calendar.DAY_OF_WEEK))) {
            selecionarDataNoCalendario(dataBase)
            return
        }

        val proximaDataValida = encontrarProximaDataAtendimento(dataBase, escala.diasSemana) ?: return
        selecionarDataNoCalendario(proximaDataValida)
    }

    private fun carregarHorariosDisponiveis() {
        val escala = escalaAtual ?: return
        val dataCalendar = parseDataSelecionada(dataSelecionada) ?: return
        val diaSemanaSelecionado = dataCalendar.get(Calendar.DAY_OF_WEEK)

        if (!escala.diasSemana.contains(diaSemanaSelecionado)) {
            tvInfoHorarios.text = getString(R.string.msg_dia_sem_atendimento)
            atualizarSpinnerHorarios(emptyList())
            return
        }

        val horariosBase = gerarHorarios(escala.horaInicio, escala.horaFim, escala.duracaoMinutos)
        if (horariosBase.isEmpty()) {
            tvInfoHorarios.text = getString(R.string.msg_sem_horarios_disponiveis)
            atualizarSpinnerHorarios(emptyList())
            return
        }

        firestore.collection("consultas")
            .whereEqualTo("medicoId", medicoId)
            .whereEqualTo("data", dataSelecionada)
            .whereEqualTo("status", getString(R.string.consulta_status_confirmada))
            .get()
            .addOnSuccessListener { snapshot ->
                val horariosOcupados = snapshot.documents.mapNotNull { it.getString("hora") }.toSet()
                val horariosLivres = horariosBase.filterNot { horariosOcupados.contains(it) }
                tvInfoHorarios.text = if (horariosLivres.isEmpty()) {
                    getString(R.string.msg_sem_horarios_disponiveis)
                } else {
                    ""
                }
                atualizarSpinnerHorarios(horariosLivres)
            }
            .addOnFailureListener {
                atualizarSpinnerHorarios(horariosBase)
            }
    }

    private fun confirmarConsulta() {
        val pacienteId = auth.currentUser?.uid.orEmpty()
        if (pacienteId.isBlank()) {
            Toast.makeText(this, getString(R.string.msg_paciente_nao_autenticado), Toast.LENGTH_SHORT).show()
            return
        }

        if (horariosDisponiveis.isEmpty()) {
            Toast.makeText(this, getString(R.string.msg_selecione_horario_valido), Toast.LENGTH_SHORT).show()
            return
        }

        val horarioSelecionado = spHorariosDisponiveis.selectedItemPosition
            .takeIf { it in horariosDisponiveis.indices }
            ?.let { horariosDisponiveis[it] }
            ?: run {
                Toast.makeText(this, getString(R.string.msg_selecione_horario_valido), Toast.LENGTH_SHORT).show()
                return
            }

        val slotId = "${medicoId}_${dataSelecionada.replace("/", "-")}_${horarioSelecionado.replace(":", "-")}"
        val consulta = Consulta(
            id = slotId,
            medicoId = medicoId,
            pacienteId = pacienteId,
            data = dataSelecionada,
            hora = horarioSelecionado,
            status = getString(R.string.consulta_status_confirmada)
        )

        val consultaRef = firestore.collection("consultas").document(slotId)
        firestore.runTransaction { transaction ->
            val snapshot = transaction.get(consultaRef)
            if (snapshot.exists()) {
                throw FirebaseFirestoreException(
                    "Horario ja ocupado",
                    FirebaseFirestoreException.Code.ALREADY_EXISTS
                )
            }
            transaction.set(consultaRef, consulta)
            null
        }.addOnSuccessListener {
                consultaDbHelper.salvarOuAtualizar(consulta)
                Toast.makeText(this, getString(R.string.msg_consulta_confirmada_sucesso), Toast.LENGTH_SHORT).show()
                carregarHorariosDisponiveis()
            }
            .addOnFailureListener {
                Toast.makeText(this, getString(R.string.msg_horario_ja_ocupado), Toast.LENGTH_SHORT).show()
                carregarHorariosDisponiveis()
            }
    }

    private fun atualizarDataSelecionada(selectedTimeInMillis: Long) {
        val calendar = Calendar.getInstance().apply { timeInMillis = selectedTimeInMillis }
        dataSelecionada = String.format(
            Locale.getDefault(),
            "%02d/%02d/%04d",
            calendar.get(Calendar.DAY_OF_MONTH),
            calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.YEAR)
        )
        tvDataSelecionada.text = getString(R.string.label_data_selecionada, dataSelecionada)
    }

    private fun parseDataSelecionada(data: String): Calendar? {
        val partes = data.split("/")
        if (partes.size != 3) return null
        val dia = partes[0].toIntOrNull() ?: return null
        val mes = partes[1].toIntOrNull() ?: return null
        val ano = partes[2].toIntOrNull() ?: return null
        return Calendar.getInstance().apply { set(ano, mes - 1, dia) }
    }

    private fun gerarHorarios(horaInicio: String, horaFim: String, duracaoMinutos: Int): List<String> {
        if (duracaoMinutos <= 0) return emptyList()
        val inicio = horaParaMinutos(horaInicio) ?: return emptyList()
        val fim = horaParaMinutos(horaFim) ?: return emptyList()
        if (fim <= inicio) return emptyList()

        val horarios = mutableListOf<String>()
        var atual = inicio
        while (atual + duracaoMinutos <= fim) {
            horarios.add(minutosParaHora(atual))
            atual += duracaoMinutos
        }
        return horarios
    }

    private fun horaParaMinutos(hora: String): Int? {
        val partes = hora.split(":")
        if (partes.size != 2) return null
        val h = partes[0].toIntOrNull() ?: return null
        val m = partes[1].toIntOrNull() ?: return null
        return h * 60 + m
    }

    private fun minutosParaHora(totalMinutos: Int): String {
        val hora = totalMinutos / 60
        val minutos = totalMinutos % 60
        return String.format(Locale.getDefault(), "%02d:%02d", hora, minutos)
    }

    private fun atualizarSpinnerHorarios(horarios: List<String>) {
        horariosDisponiveis = horarios
        val itens = if (horarios.isEmpty()) {
            listOf(getString(R.string.msg_sem_horarios_disponiveis))
        } else {
            horarios
        }

        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, itens).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spHorariosDisponiveis.adapter = adapter
        spHorariosDisponiveis.isEnabled = horarios.isNotEmpty()
    }

    private fun selecionarDataNoCalendario(calendar: Calendar) {
        atualizandoCalendarioProgramaticamente = true
        calendarEscala.setDate(calendar.timeInMillis, false, true)
        calendarEscala.post { atualizandoCalendarioProgramaticamente = false }
        atualizarDataSelecionada(calendar.timeInMillis)
    }

    private fun encontrarProximaDataAtendimento(dataBase: Calendar, diasAtendimento: List<Int>): Calendar? {
        if (diasAtendimento.isEmpty()) return null

        val busca = inicioDoDia(dataBase)
        repeat(370) {
            if (diasAtendimento.contains(busca.get(Calendar.DAY_OF_WEEK))) {
                return busca
            }
            busca.add(Calendar.DAY_OF_YEAR, 1)
        }
        return null
    }

    private fun inicioDoDia(calendar: Calendar): Calendar {
        return (calendar.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    override fun onDestroy() {
        consultaDbHelper.close()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_MEDICO_ID = "extra_medico_id"
        const val EXTRA_MEDICO_NOME = "extra_medico_nome"
        const val EXTRA_MEDICO_ESPECIALIDADE = "extra_medico_especialidade"
    }
}
