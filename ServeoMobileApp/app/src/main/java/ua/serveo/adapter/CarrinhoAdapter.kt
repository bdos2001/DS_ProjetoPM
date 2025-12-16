package ua.serveo.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import ua.serveo.R
import ua.serveo.model.ItemCarrinho

class CarrinhoAdapter(
    private val itens: MutableList<ItemCarrinho>,
    private val onQuantidadeChanged: (ItemCarrinho, Int) -> Unit,
    private val onItemRemoved: (ItemCarrinho) -> Unit,
    private val onObservacoesClick: (ItemCarrinho) -> Unit
) : RecyclerView.Adapter<CarrinhoAdapter.CarrinhoViewHolder>() {

    class CarrinhoViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvNomeProduto: TextView = itemView.findViewById(R.id.tvCarrinhoNomeProduto)
        val tvPreco: TextView = itemView.findViewById(R.id.tvCarrinhoPreco)
        val tvQuantidade: TextView = itemView.findViewById(R.id.tvCarrinhoQuantidade)
        val tvObservacoes: TextView = itemView.findViewById(R.id.tvCarrinhoObservacoes)
        val btnMenos: Button = itemView.findViewById(R.id.btnCarrinhoMenos)
        val btnMais: Button = itemView.findViewById(R.id.btnCarrinhoMais)
        val btnRemover: Button = itemView.findViewById(R.id.btnCarrinhoRemover)
        val btnObservacoes: Button = itemView.findViewById(R.id.btnCarrinhoObservacoes)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CarrinhoViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_carrinho, parent, false)
        return CarrinhoViewHolder(view)
    }

    override fun onBindViewHolder(holder: CarrinhoViewHolder, position: Int) {
        val item = itens[position]
        holder.tvNomeProduto.text = item.produto.nome_produto
        holder.tvPreco.text = String.format("€%.2f", item.produto.preco * item.quantidade)
        holder.tvQuantidade.text = "x${item.quantidade}"

        // Mostrar observações se existirem
        if (item.observacoes.isNotEmpty()) {
            holder.tvObservacoes.visibility = View.VISIBLE
            holder.tvObservacoes.text = "📝 ${item.observacoes}"
            holder.btnObservacoes.setBackgroundColor(android.graphics.Color.parseColor("#0F62FE"))
        } else {
            holder.tvObservacoes.visibility = View.GONE
            holder.btnObservacoes.setBackgroundColor(android.graphics.Color.parseColor("#E0E0E0"))
        }

        holder.btnMais.setOnClickListener {
            onQuantidadeChanged(item, item.quantidade + 1)
        }

        holder.btnMenos.setOnClickListener {
            if (item.quantidade > 1) {
                onQuantidadeChanged(item, item.quantidade - 1)
            }
        }

        holder.btnRemover.setOnClickListener {
            onItemRemoved(item)
        }

        holder.btnObservacoes.setOnClickListener {
            onObservacoesClick(item)
        }
    }

    override fun getItemCount() = itens.size

    fun adicionarNovoItem(posicao: Int) {
        notifyItemInserted(posicao)
    }

    fun incrementarItem(posicao: Int) {
        notifyItemChanged(posicao)
    }

    fun atualizarItem(item: ItemCarrinho) {
        val index = itens.indexOf(item)
        if (index != -1) {
            notifyItemChanged(index)
        }
    }

    fun removerItem(posicao: Int) {
        notifyItemRemoved(posicao)
        notifyItemRangeChanged(posicao, itens.size)
    }

    fun limparTodos(quantidadeItens: Int) {
        notifyItemRangeRemoved(0, quantidadeItens)
    }
}