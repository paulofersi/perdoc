package com.paulofersi.perdoc

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ConsultaHistoricoAdapter(
    private val consultas: MutableList<Consulta>,
    private val resolverNomeMedico: (String) -> String
) : RecyclerView.Adapter<ConsultaHistoricoAdapter.ConsultaViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ConsultaViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_consulta_historico, parent, false)
        return ConsultaViewHolder(view)
    }

    override fun onBindViewHolder(holder: ConsultaViewHolder, position: Int) {
        holder.bind(consultas[position], resolverNomeMedico)
    }

    override fun getItemCount(): Int = consultas.size

    fun submitList(novaLista: List<Consulta>) {
        consultas.clear()
        consultas.addAll(novaLista)
        notifyDataSetChanged()
    }

    class ConsultaViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvNomeMedico = itemView.findViewById<TextView>(R.id.tvHistoricoNomeMedico)
        private val tvDataHora = itemView.findViewById<TextView>(R.id.tvHistoricoDataHora)
        private val tvStatus = itemView.findViewById<TextView>(R.id.tvHistoricoStatus)

        fun bind(consulta: Consulta, resolverNomeMedico: (String) -> String) {
            tvNomeMedico.text = resolverNomeMedico(consulta.medicoId)
            tvDataHora.text = "${consulta.data} - ${consulta.hora}"
            tvStatus.text = consulta.status.replaceFirstChar { char ->
                if (char.isLowerCase()) char.titlecase() else char.toString()
            }
        }
    }
}
