package com.paulofersi.perdoc

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.firebase.auth.FirebaseAuth

class ConsultaBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val app = context.applicationContext
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return

        val consultaHelper = ConsultaDbHelper(app)
        val medicoHelper = MedicoDbHelper(app)
        try {
            val consultas = consultaHelper.listarConsultas().filter { it.pacienteId == uid }
            val medicosMap = medicoHelper.listarMedicos().associate { it.id to it.nome }
            ConsultaReminderScheduler.syncForPaciente(app, consultas) { id ->
                medicosMap[id] ?: id
            }
        } finally {
            consultaHelper.close()
            medicoHelper.close()
        }
    }
}
