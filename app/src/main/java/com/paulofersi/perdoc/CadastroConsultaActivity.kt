package com.paulofersi.perdoc

import android.content.Intent
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Calendar
import java.util.Locale

class CadastroConsultaActivity : AppCompatActivity() {
    private lateinit var auth: FirebaseAuth
    private lateinit var consultaDbHelper: ConsultaDbHelper
    private lateinit var medicoDbHelper: MedicoDbHelper
    private lateinit var spMedicoConsulta: Spinner
    private lateinit var etDataConsulta: EditText
    private lateinit var etHoraConsulta: EditText

    private var medicosDisponiveis: List<Medico> = emptyList()
    private var medicoIdSelecionado: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemePreference.applySavedTheme(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cadastro_consulta)
        EdgeToEdgeHelper.apply(this)

        auth = FirebaseAuth.getInstance()
        if (auth.currentUser == null) {
            startActivity(Intent(this, LoginPacienteActivity::class.java))
            finish()
            return
        }

        AnalyticsHelper.logScreenView(this, "Cadastro consulta", "CadastroConsultaActivity")

        consultaDbHelper = ConsultaDbHelper(this)
        medicoDbHelper = MedicoDbHelper(this)
        spMedicoConsulta = findViewById(R.id.spMedicoConsulta)
        etDataConsulta = findViewById(R.id.etDataConsulta)
        etHoraConsulta = findViewById(R.id.etHoraConsulta)
        findViewById<MaterialToolbar>(R.id.toolbarCadastroConsulta).setNavigationOnClickListener {
            finish()
        }
        configurarDateTimePickers()

        medicoIdSelecionado = intent.getStringExtra(ListaHorariosActivity.EXTRA_MEDICO_ID).orEmpty()
        carregarMedicosNoSelect()

        findViewById<Button>(R.id.btnSalvarCadastroConsulta).setOnClickListener {
            salvarConsulta()
        }

    }

    private fun salvarConsulta() {
        val medicoSelecionado = spMedicoConsulta.selectedItemPosition
            .takeIf { it in medicosDisponiveis.indices }
            ?.let { medicosDisponiveis[it] }
        val data = etDataConsulta.text.toString().trim()
        val hora = etHoraConsulta.text.toString().trim()

        if (medicoSelecionado == null || data.isBlank() || hora.isBlank()) {
            Toast.makeText(this, getString(R.string.msg_preencha_medico_data_hora), Toast.LENGTH_SHORT).show()
            return
        }

        val pacienteId = auth.currentUser?.uid.orEmpty()
        if (pacienteId.isBlank()) {
            Toast.makeText(this, getString(R.string.msg_paciente_nao_autenticado), Toast.LENGTH_LONG).show()
            return
        }

        val consultasCollection = FirebaseFirestore.getInstance().collection("consultas")
        val consultaId = consultasCollection.document().id
        if (consultaId.isBlank()) {
            Toast.makeText(this, getString(R.string.msg_erro_gerar_id_consulta), Toast.LENGTH_LONG).show()
            return
        }

        val medicoIdFinal = if (medicoIdSelecionado.isNotBlank()) medicoIdSelecionado else medicoSelecionado.id

        val consulta = Consulta(
            id = consultaId,
            medicoId = medicoIdFinal,
            pacienteId = pacienteId,
            data = data,
            hora = hora,
            status = getString(R.string.consulta_status_confirmada)
        )

        consultasCollection.document(consultaId).set(consulta)
            .addOnSuccessListener {
                consultaDbHelper.salvarOuAtualizar(consulta)
                val todasPaciente = consultaDbHelper.listarConsultas()
                    .filter { it.pacienteId == pacienteId }
                val nomesMedicos = medicoDbHelper.listarMedicos().associate { it.id to it.nome }.toMutableMap()
                nomesMedicos[medicoIdFinal] = medicoSelecionado.nome
                ConsultaReminderScheduler.syncForPaciente(this, todasPaciente) { id ->
                    nomesMedicos[id] ?: id
                }
                Toast.makeText(this, getString(R.string.msg_consulta_confirmada_sucesso), Toast.LENGTH_SHORT).show()
                startActivity(Intent(this, HomePacienteActivity::class.java))
                finish()
            }
            .addOnFailureListener { exception ->
                Toast.makeText(
                    this,
                    exception.localizedMessage ?: getString(R.string.msg_erro_salvar_consulta),
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun carregarMedicosNoSelect() {
        val medicosCache = medicoDbHelper.listarMedicos()
        if (medicosCache.isNotEmpty()) {
            preencherSpinnerMedicos(medicosCache)
        }

        FirebaseFirestore.getInstance()
            .collection("medicos")
            .get()
            .addOnSuccessListener { snapshot ->
                val medicos = snapshot.documents.mapNotNull { document ->
                    val medico = document.toObject(Medico::class.java) ?: return@mapNotNull null
                    medico.copy(id = if (medico.id.isBlank()) document.id else medico.id)
                }

                if (medicos.isNotEmpty()) {
                    medicoDbHelper.replaceAll(medicos)
                    preencherSpinnerMedicos(medicos)
                }
            }
    }

    private fun preencherSpinnerMedicos(medicos: List<Medico>) {
        medicosDisponiveis = medicos
        val nomes = medicos.map { it.nome }
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, nomes).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spMedicoConsulta.adapter = adapter

        if (medicoIdSelecionado.isNotBlank()) {
            val index = medicos.indexOfFirst { it.id == medicoIdSelecionado }
            if (index >= 0) spMedicoConsulta.setSelection(index)
        }
    }

    private fun configurarDateTimePickers() {
        etDataConsulta.setOnClickListener { abrirDatePicker() }
        etHoraConsulta.setOnClickListener { abrirTimePicker() }
    }

    private fun abrirDatePicker() {
        val calendar = Calendar.getInstance()
        DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                etDataConsulta.setText(
                    String.format(
                        Locale.getDefault(),
                        "%02d/%02d/%04d",
                        dayOfMonth,
                        month + 1,
                        year
                    )
                )
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun abrirTimePicker() {
        val calendar = Calendar.getInstance()
        TimePickerDialog(
            this,
            { _, hourOfDay, minute ->
                etHoraConsulta.setText(
                    String.format(
                        Locale.getDefault(),
                        "%02d:%02d",
                        hourOfDay,
                        minute
                    )
                )
            },
            calendar.get(Calendar.HOUR_OF_DAY),
            calendar.get(Calendar.MINUTE),
            true
        ).show()
    }

    override fun onDestroy() {
        consultaDbHelper.close()
        medicoDbHelper.close()
        super.onDestroy()
    }
}
