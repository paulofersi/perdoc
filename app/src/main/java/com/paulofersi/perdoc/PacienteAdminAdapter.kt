package com.paulofersi.perdoc

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class PacienteAdminAdapter(
    private val pacientes: MutableList<PacienteAdminItem>,
    private val onClick: (PacienteAdminItem) -> Unit
) : RecyclerView.Adapter<PacienteAdminAdapter.PacienteViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PacienteViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_admin_paciente, parent, false)
        return PacienteViewHolder(view)
    }

    override fun onBindViewHolder(holder: PacienteViewHolder, position: Int) {
        val paciente = pacientes[position]
        holder.bind(paciente)
        holder.itemView.setOnClickListener { onClick(paciente) }
    }

    override fun getItemCount(): Int = pacientes.size

    fun submitList(novaLista: List<PacienteAdminItem>) {
        pacientes.clear()
        pacientes.addAll(novaLista)
        notifyDataSetChanged()
    }

    class PacienteViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvNome = itemView.findViewById<TextView>(R.id.tvAdminPacienteNome)
        private val tvEmail = itemView.findViewById<TextView>(R.id.tvAdminPacienteEmail)

        fun bind(item: PacienteAdminItem) {
            val context = itemView.context
            tvNome.text = item.nome
            tvEmail.text = context.getString(R.string.label_email_admin, item.email)
        }
    }
}

data class PacienteAdminItem(
    val id: String,
    val nome: String,
    val email: String
)
