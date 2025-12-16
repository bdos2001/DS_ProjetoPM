package ua.serveo.model

data class Produto(
    val idEstabelecimento: Int,
    val idProduto: Int,
    val nome_produto: String,
    val preco: Double,
    val isStock: Int
)