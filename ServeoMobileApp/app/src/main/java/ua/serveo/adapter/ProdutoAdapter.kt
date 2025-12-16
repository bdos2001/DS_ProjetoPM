package ua.serveo.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import ua.serveo.R
import ua.serveo.model.Produto

class ProdutoAdapter(
    private val produtos: List<Produto>,
    private val onProdutoClick: (Produto) -> Unit
) : RecyclerView.Adapter<ProdutoAdapter.ProdutoViewHolder>() {

    class ProdutoViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvNomeProduto: TextView = itemView.findViewById(R.id.tvNomeProduto)
        val tvPrecoProduto: TextView = itemView.findViewById(R.id.tvPrecoProduto)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProdutoViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_produto, parent, false)
        return ProdutoViewHolder(view)
    }

    override fun onBindViewHolder(holder: ProdutoViewHolder, position: Int) {
        val produto = produtos[position]
        holder.tvNomeProduto.text = produto.nome_produto
        holder.tvPrecoProduto.text = String.format("€%.2f", produto.preco)

        // Remove listeners antigos antes de adicionar novo
        holder.itemView.setOnClickListener(null)

        holder.itemView.setOnClickListener {
            android.util.Log.d("PRODUTO_CLICK", "Clicou no produto: ${produto.nome_produto} (ID: ${produto.idProduto})")
            onProdutoClick(produto)
        }
    }

    override fun getItemCount() = produtos.size
}