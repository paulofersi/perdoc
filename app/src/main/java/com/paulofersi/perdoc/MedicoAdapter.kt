package com.paulofersi.perdoc

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class MedicoAdapter(
    private val medicos: MutableList<Medico>,
    private val onClick: (Medico) -> Unit
) : RecyclerView.Adapter<MedicoAdapter.MedicoViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MedicoViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_medico, parent, false)
        return MedicoViewHolder(view)
    }

    override fun onBindViewHolder(holder: MedicoViewHolder, position: Int) {
        val medico = medicos[position]
        holder.bind(medico)
        holder.itemView.setOnClickListener { onClick(medico) }
    }

    override fun getItemCount(): Int = medicos.size

    fun submitList(novaLista: List<Medico>) {
        medicos.clear()
        medicos.addAll(novaLista)
        notifyDataSetChanged()
    }

    class MedicoViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvNome = itemView.findViewById<TextView>(R.id.tvNomeMedico)
        private val tvEspecialidade = itemView.findViewById<TextView>(R.id.tvEspecialidadeMedico)

        fun bind(medico: Medico) {
            tvNome.text = medico.nome
            tvEspecialidade.text = medico.especialidade
        }
    }
}
