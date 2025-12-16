package ua.serveo.model

data class ItemCarrinho(
    val produto: Produto,
    var quantidade: Int,
    var observacoes: String = ""
)