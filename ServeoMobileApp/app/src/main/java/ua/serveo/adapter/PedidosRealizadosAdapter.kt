package ua.serveo.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import ua.serveo.R
import ua.serveo.model.PedidoItem

class PedidosRealizadosAdapter(
    private val items: List<PedidoItem>
) : RecyclerView.Adapter<PedidosRealizadosAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvNome: TextView = view.findViewById(R.id.tvPedidoNome)
        val tvQuantidade: TextView = view.findViewById(R.id.tvPedidoQuantidade)
        val tvPreco: TextView = view.findViewById(R.id.tvPedidoPreco)
        val tvSubtotal: TextView = view.findViewById(R.id.tvPedidoSubtotal)
        val tvObs: TextView = view.findViewById(R.id.tvPedidoObs)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_pedido_realizado, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]

        holder.tvNome.text = item.nome
        holder.tvQuantidade.text = "${item.quantidade}x"
        holder.tvPreco.text = String.format("€%.2f", item.preco)
        holder.tvSubtotal.text = String.format("€%.2f", item.subtotal)

        if (item.obs.isNotEmpty()) {
            holder.tvObs.visibility = View.VISIBLE
            holder.tvObs.text = "📝 ${item.obs}"
        } else {
            holder.tvObs.visibility = View.GONE
        }
    }

    override fun getItemCount() = items.size
}

