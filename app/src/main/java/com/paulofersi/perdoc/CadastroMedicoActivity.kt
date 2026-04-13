package com.paulofersi.perdoc

import android.content.Intent
import android.app.TimePickerDialog
import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Calendar
import java.util.Locale

class CadastroMedicoActivity : AppCompatActivity() {
    private lateinit var etNomeMedico: EditText
    private lateinit var etEspecialidadeMedico: EditText
    private lateinit var etHoraInicioEscala: EditText
    private lateinit var etHoraFimEscala: EditText
    private lateinit var etDuracaoAtendimento: EditText
    private lateinit var cbDomingo: CheckBox
    private lateinit var cbSegunda: CheckBox
    private lateinit var cbTerca: CheckBox
    private lateinit var cbQuarta: CheckBox
    private lateinit var cbQuinta: CheckBox
    private lateinit var cbSexta: CheckBox
    private lateinit var cbSabado: CheckBox
    private lateinit var medicoDbHelper: MedicoDbHelper

    private lateinit var medicoId: String
    private var isEdicao = false

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemePreference.applySavedTheme(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cadastro_medico)
        EdgeToEdgeHelper.apply(this)

        medicoDbHelper = MedicoDbHelper(this)
        etNomeMedico = findViewById(R.id.etNomeMedico)
        etEspecialidadeMedico = findViewById(R.id.etEspecialidadeMedico)
        etHoraInicioEscala = findViewById(R.id.etHoraInicioEscala)
        etHoraFimEscala = findViewById(R.id.etHoraFimEscala)
        etDuracaoAtendimento = findViewById(R.id.etDuracaoAtendimento)
        cbDomingo = findViewById(R.id.cbDomingo)
        cbSegunda = findViewById(R.id.cbSegunda)
        cbTerca = findViewById(R.id.cbTerca)
        cbQuarta = findViewById(R.id.cbQuarta)
        cbQuinta = findViewById(R.id.cbQuinta)
        cbSexta = findViewById(R.id.cbSexta)
        cbSabado = findViewById(R.id.cbSabado)
        findViewById<MaterialToolbar>(R.id.toolbarCadastroMedico).setNavigationOnClickListener {
            finish()
        }
        configurarTimePickers()

        medicoId = intent.getStringExtra(EXTRA_MEDICO_ID).orEmpty()
        val medicoNome = intent.getStringExtra(EXTRA_MEDICO_NOME).orEmpty()
        val medicoEspecialidade = intent.getStringExtra(EXTRA_MEDICO_ESPECIALIDADE).orEmpty()

        isEdicao = medicoId.isNotBlank()
        if (isEdicao) {
            etNomeMedico.setText(medicoNome)
            etEspecialidadeMedico.setText(medicoEspecialidade)
            carregarEscalaDoMedico(medicoId)
        }

        val screenMedico = if (isEdicao) "Edicao medico" else "Cadastro medico"
        AnalyticsHelper.logScreenView(this, screenMedico, "CadastroMedicoActivity")

        findViewById<Button>(R.id.btnSalvarCadastroMedico).setOnClickListener {
            salvarMedico()
        }

    }

    private fun salvarMedico() {
        val nome = etNomeMedico.text.toString().trim()
        val especialidade = etEspecialidadeMedico.text.toString().trim()
        val horaInicio = etHoraInicioEscala.text.toString().trim()
        val horaFim = etHoraFimEscala.text.toString().trim()
        val duracaoAtendimento = etDuracaoAtendimento.text.toString().toIntOrNull()
        val diasSelecionados = obterDiasSelecionados()

        if (nome.isBlank() || especialidade.isBlank()) {
            Toast.makeText(this, getString(R.string.msg_preencha_nome_especialidade), Toast.LENGTH_SHORT).show()
            return
        }

        if (diasSelecionados.isEmpty()) {
            Toast.makeText(this, getString(R.string.msg_preencha_dias_escala), Toast.LENGTH_SHORT).show()
            return
        }

        if (horaInicio.isBlank() || horaFim.isBlank() || duracaoAtendimento == null || duracaoAtendimento <= 0) {
            Toast.makeText(this, getString(R.string.msg_preencha_escala_completa), Toast.LENGTH_SHORT).show()
            return
        }

        if (!horaFimPosterior(horaInicio, horaFim)) {
            Toast.makeText(this, getString(R.string.msg_hora_fim_invalida), Toast.LENGTH_SHORT).show()
            return
        }

        val firestore = FirebaseFirestore.getInstance()
        val medicosCollection = firestore.collection("medicos")
        val idFinal = if (isEdicao) {
            medicoId
        } else {
            medicosCollection.document().id
        }

        if (idFinal.isBlank()) {
            Toast.makeText(this, getString(R.string.msg_falha_gerar_id_medico), Toast.LENGTH_LONG).show()
            return
        }

        val medico = Medico(
            id = idFinal,
            nome = nome,
            especialidade = especialidade
        )
        val escala = EscalaMedico(
            medicoId = idFinal,
            diasSemana = diasSelecionados,
            horaInicio = horaInicio,
            horaFim = horaFim,
            duracaoMinutos = duracaoAtendimento
        )

        medicosCollection.document(idFinal).set(medico)
            .addOnSuccessListener {
                firestore.collection("escalas_medicos")
                    .document(idFinal)
                    .set(escala)
                    .addOnSuccessListener {
                        medicoDbHelper.salvarOuAtualizar(medico)
                        Toast.makeText(
                            this,
                            if (isEdicao) {
                                getString(R.string.msg_medico_atualizado_sucesso)
                            } else {
                                getString(R.string.msg_medico_cadastrado_sucesso)
                            },
                            Toast.LENGTH_SHORT
                        ).show()
                        startActivity(Intent(this, HomeAdminActivity::class.java))
                        finish()
                    }
                    .addOnFailureListener { exception ->
                        Toast.makeText(
                            this,
                            exception.localizedMessage ?: getString(R.string.msg_erro_salvar_escala),
                            Toast.LENGTH_LONG
                        ).show()
                    }
            }
            .addOnFailureListener { exception ->
                Toast.makeText(
                    this,
                    exception.localizedMessage ?: getString(R.string.msg_erro_salvar_medico),
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun carregarEscalaDoMedico(idMedico: String) {
        FirebaseFirestore.getInstance()
            .collection("escalas_medicos")
            .document(idMedico)
            .get()
            .addOnSuccessListener { document ->
                val escala = document.toObject(EscalaMedico::class.java) ?: return@addOnSuccessListener
                val diasNorm = EscalaMedico.diasSemanaDoCampoFirestore(
                    document.get("diasSemana"),
                    escala.diasSemana
                )
                etHoraInicioEscala.setText(escala.horaInicio)
                etHoraFimEscala.setText(escala.horaFim)
                etDuracaoAtendimento.setText(escala.duracaoMinutos.toString())
                aplicarDiasSelecionados(diasNorm)
            }
    }

    private fun obterDiasSelecionados(): List<Int> {
        val dias = mutableListOf<Int>()
        if (cbDomingo.isChecked) dias.add(Calendar.SUNDAY)
        if (cbSegunda.isChecked) dias.add(Calendar.MONDAY)
        if (cbTerca.isChecked) dias.add(Calendar.TUESDAY)
        if (cbQuarta.isChecked) dias.add(Calendar.WEDNESDAY)
        if (cbQuinta.isChecked) dias.add(Calendar.THURSDAY)
        if (cbSexta.isChecked) dias.add(Calendar.FRIDAY)
        if (cbSabado.isChecked) dias.add(Calendar.SATURDAY)
        return dias
    }

    private fun aplicarDiasSelecionados(dias: List<Int>) {
        cbDomingo.isChecked = dias.contains(Calendar.SUNDAY)
        cbSegunda.isChecked = dias.contains(Calendar.MONDAY)
        cbTerca.isChecked = dias.contains(Calendar.TUESDAY)
        cbQuarta.isChecked = dias.contains(Calendar.WEDNESDAY)
        cbQuinta.isChecked = dias.contains(Calendar.THURSDAY)
        cbSexta.isChecked = dias.contains(Calendar.FRIDAY)
        cbSabado.isChecked = dias.contains(Calendar.SATURDAY)
    }

    private fun configurarTimePickers() {
        etHoraInicioEscala.setOnClickListener { abrirTimePicker(etHoraInicioEscala) }
        etHoraFimEscala.setOnClickListener { abrirTimePicker(etHoraFimEscala) }
    }

    private fun abrirTimePicker(target: EditText) {
        val calendar = Calendar.getInstance()
        TimePickerDialog(
            this,
            { _, hourOfDay, minute ->
                target.setText(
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

    private fun horaFimPosterior(inicio: String, fim: String): Boolean {
        val inicioPartes = inicio.split(":")
        val fimPartes = fim.split(":")
        if (inicioPartes.size != 2 || fimPartes.size != 2) return false

        val inicioMin = inicioPartes[0].toIntOrNull()?.times(60)?.plus(inicioPartes[1].toIntOrNull() ?: return false)
            ?: return false
        val fimMin = fimPartes[0].toIntOrNull()?.times(60)?.plus(fimPartes[1].toIntOrNull() ?: return false)
            ?: return false
        return fimMin > inicioMin
    }

    override fun onDestroy() {
        medicoDbHelper.close()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_MEDICO_ID = "extra_medico_id"
        const val EXTRA_MEDICO_NOME = "extra_medico_nome"
        const val EXTRA_MEDICO_ESPECIALIDADE = "extra_medico_especialidade"
    }
}
