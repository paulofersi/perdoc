package com.paulofersi.perdoc

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.tabs.TabLayout
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.util.Calendar

class HomeAdminActivity : AppCompatActivity() {
    private lateinit var auth: FirebaseAuth
    private lateinit var medicoDbHelper: MedicoDbHelper
    private lateinit var consultaDbHelper: ConsultaDbHelper
    private lateinit var medicoAdapter: MedicoAdapter
    private lateinit var adminConsultaAdapter: AdminConsultaAdapter
    private lateinit var pacienteAdminAdapter: PacienteAdminAdapter
    private lateinit var firestore: FirebaseFirestore
    private var medicosRegistration: ListenerRegistration? = null
    private var consultasRegistration: ListenerRegistration? = null
    private var pacientesRegistration: ListenerRegistration? = null
    private lateinit var tabLayoutHomeAdmin: TabLayout
    private lateinit var layoutTabMedicosAdmin: View
    private lateinit var layoutTabConsultasAdmin: View
    private lateinit var layoutTabPacientesAdmin: View
    private lateinit var etBuscaMedicoAdmin: EditText
    private lateinit var etBuscaPacienteAdmin: EditText
    private lateinit var rvMedicos: RecyclerView
    private lateinit var rvConsultasAdmin: RecyclerView
    private lateinit var rvPacientesAdmin: RecyclerView
    private lateinit var layoutEmptyMedicos: View
    private lateinit var tvEmptyConsultasAdmin: TextView
    private lateinit var tvEmptyPacientesAdmin: TextView
    private var medicosAdmin: List<Medico> = emptyList()
    private var consultasAdmin: List<Consulta> = emptyList()
    private var pacientesAdmin: List<PacienteAdminItem> = emptyList()
    private var termoBuscaMedico: String = ""
    private var termoBuscaPaciente: String = ""
    private val medicosPorId: MutableMap<String, String> = mutableMapOf()
    private val pacientesPorId: MutableMap<String, String> = mutableMapOf()

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemePreference.applySavedTheme(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home_admin)
        EdgeToEdgeHelper.apply(this)

        auth = FirebaseAuth.getInstance()
        if (auth.currentUser == null) {
            startActivity(Intent(this, LoginAdminActivity::class.java))
            finish()
            return
        }

        AnalyticsHelper.logScreenView(this, "Home admin", "HomeAdminActivity")

        medicoDbHelper = MedicoDbHelper(this)
        consultaDbHelper = ConsultaDbHelper(this)
        firestore = FirebaseFirestore.getInstance()

        tabLayoutHomeAdmin = findViewById(R.id.tabLayoutHomeAdmin)
        layoutTabMedicosAdmin = findViewById(R.id.layoutTabMedicosAdmin)
        layoutTabConsultasAdmin = findViewById(R.id.layoutTabConsultasAdmin)
        layoutTabPacientesAdmin = findViewById(R.id.layoutTabPacientesAdmin)
        etBuscaMedicoAdmin = findViewById(R.id.etBuscaMedicoAdmin)
        etBuscaPacienteAdmin = findViewById(R.id.etBuscaPacienteAdmin)
        rvMedicos = findViewById(R.id.rvMedicos)
        rvConsultasAdmin = findViewById(R.id.rvConsultasAdmin)
        rvPacientesAdmin = findViewById(R.id.rvPacientesAdmin)
        layoutEmptyMedicos = findViewById(R.id.layoutEmptyMedicosAdmin)
        tvEmptyConsultasAdmin = findViewById(R.id.tvEmptyConsultasAdmin)
        tvEmptyPacientesAdmin = findViewById(R.id.tvEmptyPacientesAdmin)
        medicoAdapter = MedicoAdapter(mutableListOf()) { medico ->
            val intent = Intent(this, CadastroMedicoActivity::class.java).apply {
                putExtra(CadastroMedicoActivity.EXTRA_MEDICO_ID, medico.id)
                putExtra(CadastroMedicoActivity.EXTRA_MEDICO_NOME, medico.nome)
                putExtra(CadastroMedicoActivity.EXTRA_MEDICO_ESPECIALIDADE, medico.especialidade)
            }
            startActivity(intent)
        }
        adminConsultaAdapter = AdminConsultaAdapter(
            mutableListOf(),
            resolverNomeMedico = { medicoId -> medicosPorId[medicoId] ?: medicoId },
            resolverNomePaciente = { pacienteId -> pacientesPorId[pacienteId] ?: pacienteId },
            statusCancelada = getString(R.string.consulta_status_cancelada),
            onCancelarConsulta = { consulta -> cancelarConsulta(consulta) }
        )
        pacienteAdminAdapter = PacienteAdminAdapter(mutableListOf()) { paciente ->
            val intent = Intent(this, RegistroPacienteActivity::class.java).apply {
                putExtra(RegistroPacienteActivity.EXTRA_PACIENTE_ID, paciente.id)
                putExtra(RegistroPacienteActivity.EXTRA_PACIENTE_NOME, paciente.nome)
                putExtra(RegistroPacienteActivity.EXTRA_PACIENTE_EMAIL, paciente.email)
            }
            startActivity(intent)
        }

        configurarTabs()
        rvMedicos.layoutManager = LinearLayoutManager(this)
        rvMedicos.adapter = medicoAdapter
        rvConsultasAdmin.layoutManager = LinearLayoutManager(this)
        rvConsultasAdmin.adapter = adminConsultaAdapter
        rvPacientesAdmin.layoutManager = LinearLayoutManager(this)
        rvPacientesAdmin.adapter = pacienteAdminAdapter
        configurarBuscas()

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbarHomeAdmin)
        val isDarkMode = ThemePreference.isDarkMode(this)
        toolbar.menu.findItem(R.id.actionToggleTheme)?.apply {
            icon = getDrawable(if (isDarkMode) R.drawable.ic_sun else R.drawable.ic_moon)
            title = getString(if (isDarkMode) R.string.action_tema_claro else R.string.action_tema_escuro)
        }
        toolbar.setOnMenuItemClickListener { item ->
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

        carregarMedicosDoCache()
        carregarConsultasDoCache()
        observarMedicosNoFirestore()
        observarConsultasNoFirestore()
        observarPacientesNoFirestore()

        findViewById<Button>(R.id.btnIrCadastroMedico).setOnClickListener {
            startActivity(Intent(this, CadastroMedicoActivity::class.java))
        }

        // findViewById<Button>(R.id.btnTesteCrashlyticsAdmin).setOnClickListener {
        //     val crashlytics = FirebaseCrashlytics.getInstance()
        //     crashlytics.log("teste_crash_fatal_admin_home")
        //     crashlytics.setCustomKey("origem_teste", "HomeAdminActivity.btnTesteCrashlyticsAdmin")
        //     throw RuntimeException("Teste Crashlytics — falha intencional (admin)")
        // }

    }

    private fun configurarTabs() {
        tabLayoutHomeAdmin.addTab(tabLayoutHomeAdmin.newTab().setText(R.string.tab_medicos))
        tabLayoutHomeAdmin.addTab(tabLayoutHomeAdmin.newTab().setText(R.string.tab_consultas))
        tabLayoutHomeAdmin.addTab(tabLayoutHomeAdmin.newTab().setText(R.string.tab_pacientes))
        exibirTab(0)

        tabLayoutHomeAdmin.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                exibirTab(tab.position)
            }

            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })
    }

    private fun exibirTab(index: Int) {
        layoutTabMedicosAdmin.visibility = if (index == 0) View.VISIBLE else View.GONE
        layoutTabConsultasAdmin.visibility = if (index == 1) View.VISIBLE else View.GONE
        layoutTabPacientesAdmin.visibility = if (index == 2) View.VISIBLE else View.GONE
        val abaId = when (index) {
            0 -> "medicos"
            1 -> "consultas"
            else -> "pacientes"
        }
        AnalyticsHelper.logSelectContent(this, "aba_home_admin", abaId)
    }

    private fun fazerLogout() {
        auth.signOut()
        val intent = Intent(this, TelaInicialActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
    }

    private fun configurarBuscas() {
        etBuscaMedicoAdmin.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                termoBuscaMedico = s?.toString().orEmpty().trim()
                atualizarListaMedicosAdmin()
            }
        })

        etBuscaPacienteAdmin.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                termoBuscaPaciente = s?.toString().orEmpty().trim()
                atualizarListaPacientesAdmin()
            }
        })
    }

    private fun carregarMedicosDoCache() {
        medicosAdmin = medicoDbHelper.listarMedicos()
        atualizarMapaMedicos(medicosAdmin)
        atualizarListaMedicosAdmin()
        atualizarListaConsultasAdmin()
    }

    private fun carregarConsultasDoCache() {
        consultasAdmin = consultaDbHelper.listarConsultas()
        atualizarListaConsultasAdmin()
    }

    private fun observarMedicosNoFirestore() {
        medicosRegistration = firestore.collection("medicos")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Toast.makeText(
                        this@HomeAdminActivity,
                        getString(R.string.msg_erro_carregar_medicos_firebase_cache),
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
                medicosAdmin = medicos
                atualizarMapaMedicos(medicosAdmin)
                medicoDbHelper.replaceAll(medicosAdmin)
                atualizarListaMedicosAdmin()
                atualizarListaConsultasAdmin()
            }
    }

    private fun atualizarEstadoVazioMedicos(medicos: List<Medico>) {
        if (medicos.isEmpty()) {
            layoutEmptyMedicos.visibility = View.VISIBLE
            rvMedicos.visibility = View.GONE
        } else {
            layoutEmptyMedicos.visibility = View.GONE
            rvMedicos.visibility = View.VISIBLE
        }
    }

    private fun atualizarListaMedicosAdmin() {
        val medicosFiltrados = medicosAdmin.filter { medico ->
            termoBuscaMedico.isBlank() || medico.nome.contains(termoBuscaMedico, ignoreCase = true)
        }
        medicoAdapter.submitList(medicosFiltrados)
        atualizarEstadoVazioMedicos(medicosFiltrados)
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
        consultasRegistration = firestore.collection("consultas")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Toast.makeText(
                        this@HomeAdminActivity,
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
                consultasAdmin = consultas
                consultaDbHelper.replaceAll(consultas)
                atualizarListaConsultasAdmin()
            }
    }

    private fun observarPacientesNoFirestore() {
        pacientesRegistration = firestore.collection("pacientes")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                pacientesPorId.clear()
                snapshot.documents.forEach { document ->
                    val nome = document.getString("nome")
                        ?.trim()
                        ?.takeIf { it.isNotBlank() }
                        ?: return@forEach
                    pacientesPorId[document.id] = nome
                }
                pacientesAdmin = snapshot.documents.map { document ->
                    PacienteAdminItem(
                        id = document.id,
                        nome = pacientesPorId[document.id] ?: document.id,
                        email = document.getString("email").orEmpty()
                    )
                }.sortedBy { it.nome.lowercase() }

                atualizarListaConsultasAdmin()
                atualizarListaPacientesAdmin()
            }
    }

    private fun atualizarListaConsultasAdmin() {
        val consultasOrdenadas = consultasAdmin.sortedByDescending { consultaTimestamp(it) ?: Long.MIN_VALUE }
        val itens = mutableListOf<ItemConsultaAdmin>()
        var dataAtual: String? = null

        consultasOrdenadas.forEach { consulta ->
            if (consulta.data != dataAtual) {
                dataAtual = consulta.data
                itens.add(ItemConsultaAdmin.CabecalhoData(dataAtual))
            }
            itens.add(ItemConsultaAdmin.ConsultaItem(consulta))
        }

        adminConsultaAdapter.submitList(itens)
        val semConsultas = itens.isEmpty()
        rvConsultasAdmin.visibility = if (semConsultas) View.GONE else View.VISIBLE
        tvEmptyConsultasAdmin.visibility = if (semConsultas) View.VISIBLE else View.GONE
    }

    private fun atualizarListaPacientesAdmin() {
        val pacientesFiltrados = pacientesAdmin.filter { paciente ->
            termoBuscaPaciente.isBlank() || paciente.nome.contains(termoBuscaPaciente, ignoreCase = true)
        }
        pacienteAdminAdapter.submitList(pacientesFiltrados)
        val semPacientes = pacientesFiltrados.isEmpty()
        rvPacientesAdmin.visibility = if (semPacientes) View.GONE else View.VISIBLE
        tvEmptyPacientesAdmin.visibility = if (semPacientes) View.VISIBLE else View.GONE
    }

    private fun cancelarConsulta(consulta: Consulta) {
        val statusCancelada = getString(R.string.consulta_status_cancelada)
        if (consulta.status.equals(statusCancelada, ignoreCase = true)) {
            Toast.makeText(this, getString(R.string.msg_consulta_ja_cancelada), Toast.LENGTH_SHORT).show()
            return
        }

        if (consulta.id.isBlank()) {
            Toast.makeText(this, getString(R.string.msg_erro_cancelar_consulta), Toast.LENGTH_SHORT).show()
            return
        }

        firestore.collection("consultas")
            .document(consulta.id)
            .update("status", statusCancelada)
            .addOnSuccessListener {
                val consultaAtualizada = consulta.copy(status = statusCancelada)
                consultasAdmin = consultasAdmin.map { current ->
                    if (current.id == consultaAtualizada.id) consultaAtualizada else current
                }
                consultaDbHelper.salvarOuAtualizar(consultaAtualizada)
                atualizarListaConsultasAdmin()
                Toast.makeText(this, getString(R.string.msg_consulta_cancelada_sucesso), Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener {
                Toast.makeText(this, getString(R.string.msg_erro_cancelar_consulta), Toast.LENGTH_SHORT).show()
            }
    }

    private fun consultaTimestamp(consulta: Consulta): Long? {
        val dataPartes = consulta.data.split("/")
        val horaPartes = consulta.hora.split(":")
        if (dataPartes.size != 3 || horaPartes.size != 2) return null

        val dia = dataPartes[0].toIntOrNull() ?: return null
        val mes = dataPartes[1].toIntOrNull() ?: return null
        val ano = dataPartes[2].toIntOrNull() ?: return null
        val hora = horaPartes[0].toIntOrNull() ?: return null
        val minuto = horaPartes[1].toIntOrNull() ?: return null

        return try {
            Calendar.getInstance().apply {
                isLenient = false
                set(Calendar.YEAR, ano)
                set(Calendar.MONTH, mes - 1)
                set(Calendar.DAY_OF_MONTH, dia)
                set(Calendar.HOUR_OF_DAY, hora)
                set(Calendar.MINUTE, minuto)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    override fun onDestroy() {
        medicosRegistration?.remove()
        consultasRegistration?.remove()
        pacientesRegistration?.remove()
        if (::medicoDbHelper.isInitialized) {
            medicoDbHelper.close()
        }
        if (::consultaDbHelper.isInitialized) {
            consultaDbHelper.close()
        }
        super.onDestroy()
    }
}
