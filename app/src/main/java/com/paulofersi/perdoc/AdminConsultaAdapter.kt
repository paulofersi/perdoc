package com.paulofersi.perdoc

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.PopupMenu
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class AdminConsultaAdapter(
    private val items: MutableList<ItemConsultaAdmin>,
    private val resolverNomeMedico: (String) -> String,
    private val resolverNomePaciente: (String) -> String,
    private val statusCancelada: String,
    private val onCancelarConsulta: (Consulta) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    override fun getItemViewType(position: Int): Int {
        return when (items[position]) {
            is ItemConsultaAdmin.CabecalhoData -> VIEW_TYPE_HEADER
            is ItemConsultaAdmin.ConsultaItem -> VIEW_TYPE_CONSULTA
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_TYPE_HEADER) {
            val view = inflater.inflate(R.layout.item_admin_consulta_header, parent, false)
            HeaderViewHolder(view)
        } else {
            val view = inflater.inflate(R.layout.item_admin_consulta, parent, false)
            ConsultaViewHolder(view)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = items[position]) {
            is ItemConsultaAdmin.CabecalhoData -> (holder as HeaderViewHolder).bind(item)
            is ItemConsultaAdmin.ConsultaItem -> (holder as ConsultaViewHolder).bind(
                item.consulta,
                resolverNomeMedico,
                resolverNomePaciente,
                statusCancelada,
                onCancelarConsulta
            )
        }
    }

    override fun getItemCount(): Int = items.size

    fun submitList(novaLista: List<ItemConsultaAdmin>) {
        items.clear()
        items.addAll(novaLista)
        notifyDataSetChanged()
    }

    class HeaderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvHeaderData = itemView.findViewById<TextView>(R.id.tvConsultaHeaderData)

        fun bind(item: ItemConsultaAdmin.CabecalhoData) {
            tvHeaderData.text = item.data
        }
    }

    class ConsultaViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvMedico = itemView.findViewById<TextView>(R.id.tvAdminConsultaMedico)
        private val tvHorario = itemView.findViewById<TextView>(R.id.tvAdminConsultaHorario)
        private val tvPaciente = itemView.findViewById<TextView>(R.id.tvAdminConsultaPaciente)
        private val tvStatus = itemView.findViewById<TextView>(R.id.tvAdminConsultaStatus)
        private val btnActions = itemView.findViewById<ImageButton>(R.id.btnAdminConsultaActions)

        fun bind(
            consulta: Consulta,
            resolverNomeMedico: (String) -> String,
            resolverNomePaciente: (String) -> String,
            statusCancelada: String,
            onCancelarConsulta: (Consulta) -> Unit
        ) {
            val context = itemView.context
            tvMedico.text = resolverNomeMedico(consulta.medicoId)
            tvHorario.text = context.getString(R.string.label_horario_consulta_admin, consulta.hora)
            tvPaciente.text = context.getString(
                R.string.label_paciente_nome_admin,
                resolverNomePaciente(consulta.pacienteId)
            )
            tvStatus.text = context.getString(
                R.string.label_status_consulta,
                consulta.status.replaceFirstChar { char ->
                    if (char.isLowerCase()) char.titlecase() else char.toString()
                }
            )

            btnActions.setOnClickListener { anchor ->
                val popupMenu = PopupMenu(context, anchor)
                popupMenu.menuInflater.inflate(R.menu.menu_admin_consulta_actions, popupMenu.menu)

                val cancelarItem = popupMenu.menu.findItem(R.id.actionCancelarConsulta)
                cancelarItem.isEnabled = !consulta.status.equals(statusCancelada, ignoreCase = true)

                popupMenu.setOnMenuItemClickListener { menuItem ->
                    if (menuItem.itemId == R.id.actionCancelarConsulta) {
                        onCancelarConsulta(consulta)
                        true
                    } else {
                        false
                    }
                }
                popupMenu.show()
            }
        }
    }

    companion object {
        private const val VIEW_TYPE_HEADER = 0
        private const val VIEW_TYPE_CONSULTA = 1
    }
}

sealed class ItemConsultaAdmin {
    data class CabecalhoData(val data: String) : ItemConsultaAdmin()
    data class ConsultaItem(val consulta: Consulta) : ItemConsultaAdmin()
}
