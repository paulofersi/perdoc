package com.paulofersi.perdoc

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.tabs.TabLayout
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class HomePacienteActivity : AppCompatActivity() {
    private lateinit var auth: FirebaseAuth
    private lateinit var medicoDbHelper: MedicoDbHelper
    private lateinit var consultaDbHelper: ConsultaDbHelper
    private lateinit var medicoAdapter: MedicoAdapter
    private lateinit var consultaHistoricoAdapter: ConsultaHistoricoAdapter
    private lateinit var firestore: FirebaseFirestore
    private var medicosRegistration: ListenerRegistration? = null
    private var consultasRegistration: ListenerRegistration? = null
    private lateinit var tabLayoutHomePaciente: TabLayout
    private lateinit var layoutTabHomePaciente: View
    private lateinit var layoutTabHistoricoPaciente: View
    private lateinit var layoutTabConsultasPaciente: View
    private lateinit var toolbarHomePaciente: MaterialToolbar
    private lateinit var rvMedicos: RecyclerView
    private lateinit var rvHistoricoConsultas: RecyclerView
    private lateinit var layoutEmptyMedicos: View
    private lateinit var tvHistoricoVazioPaciente: TextView
    private lateinit var tvSemProximaConsulta: TextView
    private lateinit var tvProximaConsultaMedico: TextView
    private lateinit var tvProximaConsultaDataHora: TextView
    private lateinit var tvProximaConsultaStatus: TextView
    private lateinit var adViewHomePaciente: AdView
    private var consultasPaciente: List<Consulta> = emptyList()
    private val medicosPorId: MutableMap<String, String> = mutableMapOf()

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemePreference.applySavedTheme(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home_paciente)
        EdgeToEdgeHelper.apply(this)

        auth = FirebaseAuth.getInstance()
        if (auth.currentUser == null) {
            startActivity(Intent(this, LoginPacienteActivity::class.java))
            finish()
            return
        }

        AnalyticsHelper.logScreenView(this, "Home paciente", "HomePacienteActivity")

        medicoDbHelper = MedicoDbHelper(this)
        consultaDbHelper = ConsultaDbHelper(this)
        firestore = FirebaseFirestore.getInstance()

        tabLayoutHomePaciente = findViewById(R.id.tabLayoutHomePaciente)
        layoutTabHomePaciente = findViewById(R.id.layoutTabHomePaciente)
        layoutTabHistoricoPaciente = findViewById(R.id.layoutTabHistoricoPaciente)
        layoutTabConsultasPaciente = findViewById(R.id.layoutTabConsultasPaciente)
        toolbarHomePaciente = findViewById(R.id.toolbarHomePaciente)
        rvMedicos = findViewById(R.id.rvMedicosPaciente)
        rvHistoricoConsultas = findViewById(R.id.rvHistoricoConsultasPaciente)
        layoutEmptyMedicos = findViewById(R.id.layoutEmptyMedicosPaciente)
        tvHistoricoVazioPaciente = findViewById(R.id.tvHistoricoVazioPaciente)
        tvSemProximaConsulta = findViewById(R.id.tvSemProximaConsulta)
        tvProximaConsultaMedico = findViewById(R.id.tvProximaConsultaMedico)
        tvProximaConsultaDataHora = findViewById(R.id.tvProximaConsultaDataHora)
        tvProximaConsultaStatus = findViewById(R.id.tvProximaConsultaStatus)

        MobileAds.initialize(this) {}
        adViewHomePaciente = findViewById(R.id.adViewHomePaciente)
        adViewHomePaciente.loadAd(AdRequest.Builder().build())

        medicoAdapter = MedicoAdapter(mutableListOf()) { medico ->
            val intent = Intent(this, ListaHorariosActivity::class.java).apply {
                putExtra(ListaHorariosActivity.EXTRA_MEDICO_ID, medico.id)
                putExtra(ListaHorariosActivity.EXTRA_MEDICO_NOME, medico.nome)
                putExtra(ListaHorariosActivity.EXTRA_MEDICO_ESPECIALIDADE, medico.especialidade)
            }
            startActivity(intent)
        }
        consultaHistoricoAdapter = ConsultaHistoricoAdapter(mutableListOf()) { medicoId ->
            medicosPorId[medicoId] ?: medicoId
        }

        val isDarkMode = ThemePreference.isDarkMode(this)
        toolbarHomePaciente.menu.findItem(R.id.actionToggleTheme)?.apply {
            icon = getDrawable(if (isDarkMode) R.drawable.ic_sun else R.drawable.ic_moon)
            title = getString(if (isDarkMode) R.string.action_tema_claro else R.string.action_tema_escuro)
        }
        toolbarHomePaciente.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.actionToggleTheme -> {
                    ThemePreference.toggleTheme(this)
                    true
                }
                R.id.actionLogout -> {
                    fazerLogout()
                    true
                }
                else -> false
            }
        }

        configurarTabs()
        rvMedicos.layoutManager = LinearLayoutManager(this)
        rvMedicos.adapter = medicoAdapter
        rvHistoricoConsultas.layoutManager = LinearLayoutManager(this)
        rvHistoricoConsultas.adapter = consultaHistoricoAdapter
        configurarTituloPaciente()

        carregarMedicosDoCache()
        carregarConsultasDoCache()
        observarMedicosNoFirestore()
        observarConsultasNoFirestore()
    }

    private fun fazerLogout() {
        ConsultaReminderScheduler.cancelAllTracked(this)
        auth.signOut()
        val intent = Intent(this, TelaInicialActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
    }

    private fun configurarTabs() {
        tabLayoutHomePaciente.addTab(tabLayoutHomePaciente.newTab().setText(R.string.tab_home))
        tabLayoutHomePaciente.addTab(tabLayoutHomePaciente.newTab().setText(R.string.tab_historico))
        tabLayoutHomePaciente.addTab(tabLayoutHomePaciente.newTab().setText(R.string.tab_consultas))
        exibirTab(0)

        tabLayoutHomePaciente.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                exibirTab(tab.position)
            }

            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })
    }

    private fun exibirTab(index: Int) {
        layoutTabHomePaciente.visibility = if (index == 0) View.VISIBLE else View.GONE
        layoutTabHistoricoPaciente.visibility = if (index == 1) View.VISIBLE else View.GONE
        layoutTabConsultasPaciente.visibility = if (index == 2) View.VISIBLE else View.GONE
        val abaId = when (index) {
            0 -> "home"
            1 -> "historico"
            else -> "consultas_medicos"
        }
        AnalyticsHelper.logSelectContent(this, "aba_home_paciente", abaId)
    }

    private fun configurarTituloPaciente() {
        val user = auth.currentUser ?: return
        val nomeFallback = user.displayName
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: user.email
                ?.substringBefore("@")
                ?.trim()
                ?.takeIf { it.isNotBlank() }
            ?: "paciente"

        toolbarHomePaciente.title = getString(R.string.label_ola_paciente, nomeFallback)

        firestore.collection("pacientes")
            .document(user.uid)
            .get()
            .addOnSuccessListener { document ->
                val nomePaciente = document.getString("nome")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: return@addOnSuccessListener

                toolbarHomePaciente.title = getString(R.string.label_ola_paciente, nomePaciente)
            }
    }

    private fun carregarMedicosDoCache() {
        val medicosLocais = medicoDbHelper.listarMedicos()
        atualizarMapaMedicos(medicosLocais)
        medicoAdapter.submitList(medicosLocais)
        atualizarEstadoVazio(medicosLocais)
        atualizarResumoConsultas()
    }

    private fun carregarConsultasDoCache() {
        val pacienteId = auth.currentUser?.uid.orEmpty()
        consultasPaciente = consultaDbHelper.listarConsultas()
            .filter { it.pacienteId == pacienteId }
        atualizarResumoConsultas()
        ConsultaReminderScheduler.syncForPaciente(this, consultasPaciente) { id ->
            medicosPorId[id] ?: id
        }
    }

    private fun observarMedicosNoFirestore() {
        medicosRegistration = firestore.collection("medicos")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Toast.makeText(
                        this@HomePacienteActivity,
                        getString(R.string.msg_erro_carregar_medicos),
                        Toast.LENGTH_LONG
                    ).show()
                    carregarMedicosDoCache()
                    return@addSnapshotListener
                }

                if (snapshot == null) return@addSnapshotListener

                val medicos = mutableListOf<Medico>()
                snapshot.documents.forEach { document ->
                    val medico = document.toObject(Medico::class.java)
                    if (medico != null) {
                        medicos.add(
                            medico.copy(
                                id = if (medico.id.isBlank()) document.id else medico.id
                            )
                        )
                    }
                }

                atualizarMapaMedicos(medicos)
                medicoAdapter.submitList(medicos)
                medicoDbHelper.replaceAll(medicos)
                atualizarEstadoVazio(medicos)
                atualizarResumoConsultas()
            }
    }

    private fun atualizarEstadoVazio(medicos: List<Medico>) {
        if (medicos.isEmpty()) {
            layoutEmptyMedicos.visibility = View.VISIBLE
            rvMedicos.visibility = View.GONE
        } else {
            layoutEmptyMedicos.visibility = View.GONE
            rvMedicos.visibility = View.VISIBLE
        }
    }

    private fun atualizarMapaMedicos(medicos: List<Medico>) {
        medicosPorId.clear()
        medicos.forEach { medico ->
            if (medico.id.isNotBlank()) {
                medicosPorId[medico.id] = medico.nome
            }
        }
    }

    private fun observarConsultasNoFirestore() {
        val pacienteId = auth.currentUser?.uid.orEmpty()
        consultasRegistration = firestore.collection("consultas")
            .whereEqualTo("pacienteId", pacienteId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Toast.makeText(
                        this@HomePacienteActivity,
                        getString(R.string.msg_erro_sync_consultas_cache),
                        Toast.LENGTH_SHORT
                    ).show()
                    return@addSnapshotListener
                }

                if (snapshot == null) return@addSnapshotListener

                val consultas = mutableListOf<Consulta>()
                snapshot.documents.forEach { document ->
                    val consulta = document.toObject(Consulta::class.java)
                    if (consulta != null) {
                        consultas.add(
                            consulta.copy(
                                id = if (consulta.id.isBlank()) document.id else consulta.id
                            )
                        )
                    }
                }

                consultasPaciente = consultas
                consultaDbHelper.replaceAll(consultas)
                atualizarResumoConsultas()
                ConsultaReminderScheduler.syncForPaciente(
                    this@HomePacienteActivity,
                    consultasPaciente
                ) { id -> medicosPorId[id] ?: id }
            }
    }

    private fun atualizarResumoConsultas() {
        val consultasDesc = consultasPaciente.sortedByDescending { consultaTimestamp(it) ?: Long.MIN_VALUE }
        consultaHistoricoAdapter.submitList(consultasDesc)

        val historicoVazio = consultasDesc.isEmpty()
        tvHistoricoVazioPaciente.visibility = if (historicoVazio) View.VISIBLE else View.GONE
        rvHistoricoConsultas.visibility = if (historicoVazio) View.GONE else View.VISIBLE

        val agora = System.currentTimeMillis()
        val statusCancelada = getString(R.string.consulta_status_cancelada)
        val proximaConsulta = consultasPaciente
            .mapNotNull { consulta ->
                val timestamp = consultaTimestamp(consulta) ?: return@mapNotNull null
                Pair(consulta, timestamp)
            }
            .filter { (consulta, _) -> !consulta.status.equals(statusCancelada, ignoreCase = true) }
            .filter { (_, timestamp) -> timestamp >= agora }
            .minByOrNull { (_, timestamp) -> timestamp }
            ?.first

        if (proximaConsulta == null) {
            tvSemProximaConsulta.visibility = View.VISIBLE
            tvProximaConsultaMedico.visibility = View.GONE
            tvProximaConsultaDataHora.visibility = View.GONE
            tvProximaConsultaStatus.visibility = View.GONE
            return
        }

        tvSemProximaConsulta.visibility = View.GONE
        tvProximaConsultaMedico.visibility = View.VISIBLE
        tvProximaConsultaDataHora.visibility = View.VISIBLE
        tvProximaConsultaStatus.visibility = View.VISIBLE

        tvProximaConsultaMedico.text = medicosPorId[proximaConsulta.medicoId] ?: proximaConsulta.medicoId
        tvProximaConsultaDataHora.text = getString(
            R.string.label_proxima_consulta_data_hora,
            proximaConsulta.data,
            proximaConsulta.hora
        )
        tvProximaConsultaStatus.text = getString(
            R.string.label_status_consulta,
            proximaConsulta.status.replaceFirstChar { char ->
                if (char.isLowerCase()) char.titlecase() else char.toString()
            }
        )
    }

    private fun consultaTimestamp(consulta: Consulta): Long? = consulta.toStartEpochMillis()

    override fun onPause() {
        if (::adViewHomePaciente.isInitialized) {
            adViewHomePaciente.pause()
        }
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        if (::adViewHomePaciente.isInitialized) {
            adViewHomePaciente.resume()
        }
    }

    override fun onDestroy() {
        medicosRegistration?.remove()
        consultasRegistration?.remove()
        if (::medicoDbHelper.isInitialized) {
            medicoDbHelper.close()
        }
        if (::consultaDbHelper.isInitialized) {
            consultaDbHelper.close()
        }
        if (::adViewHomePaciente.isInitialized) {
            adViewHomePaciente.destroy()
        }
        super.onDestroy()
    }
}
