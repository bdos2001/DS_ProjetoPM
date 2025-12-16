package ua.serveo

import android.app.Dialog
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.android.volley.Request
import com.android.volley.toolbox.StringRequest
import com.android.volley.toolbox.Volley
import com.google.android.material.button.MaterialButton
import org.json.JSONArray
import ua.serveo.adapter.CarrinhoAdapter
import ua.serveo.adapter.PedidosRealizadosAdapter
import ua.serveo.adapter.ProdutoAdapter
import ua.serveo.databinding.ActivityMainBinding
import ua.serveo.model.ItemCarrinho
import ua.serveo.model.PedidoItem
import ua.serveo.model.Produto

class MainActivity : AppCompatActivity() {
    private val binding by lazy { ActivityMainBinding.inflate(layoutInflater) }
    private var idEstabelecimento: String? = null
    private val carrinho = mutableListOf<ItemCarrinho>()
    private lateinit var carrinhoAdapter: CarrinhoAdapter

    private var ultimoClique = 0L
    private val INTERVALO_CLIQUE = 500L // 500ms entre cliques

    private var pedidosExpandidos = false
    private val pedidosRealizados = mutableListOf<PedidoItem>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        idEstabelecimento = getSharedPreferences("user_prefs", MODE_PRIVATE)
            .getString("idEstabelecimento", null)

        binding.recyclerViewProdutos.layoutManager = GridLayoutManager(this, 3)

        // Configurar RecyclerView do carrinho
        carrinhoAdapter = CarrinhoAdapter(
            carrinho,
            onQuantidadeChanged = { item, novaQuantidade ->
                alterarQuantidade(item, novaQuantidade)
            },
            onItemRemoved = { item ->
                removerItem(item)
            },
            onObservacoesClick = { item ->
                mostrarDialogObservacoes(item)
            }
        )
        binding.recyclerViewCarrinho.layoutManager = LinearLayoutManager(this)
        binding.recyclerViewCarrinho.adapter = carrinhoAdapter

        // Configurar secção de pedidos realizados
        binding.recyclerViewPedidosRealizados.layoutManager = LinearLayoutManager(this)

        // Configurar clique no header para expandir/colapsar
        binding.headerPedidosRealizados.setOnClickListener {
            pedidosExpandidos = !pedidosExpandidos

            if (pedidosExpandidos) {
                binding.contentPedidosRealizados.visibility = View.VISIBLE
                binding.ivExpandPedidos.rotation = 180f
            } else {
                binding.contentPedidosRealizados.visibility = View.GONE
                binding.ivExpandPedidos.rotation = 0f
            }
        }

        getProdutosEstabelecimento()
        atualizarCarrinho()
        carregarPedidosRealizados()

        // Botão limpar carrinho
        binding.btnLimparCarrinho.setOnClickListener {
            limparCarrinho()
        }

        // Botão fazer pedido
        binding.btnFazerPedido.setOnClickListener {
            if (carrinho.isNotEmpty()) {
                fazerPedido()
            }
        }

        // Configurar botão chamar funcionário
        binding.btnChamarFuncionario.setOnClickListener {
            try {
                chamarFuncionario()
            } catch (e: Exception) {
                Log.e("MainActivity", "Erro ao chamar funcionário", e)
                // Toast removed: error message
            }
        }

        // Configurar botão voltar às mesas
        binding.btnVoltarMesas.setOnClickListener {
            try {
                showPinVerificationDialog { voltarParaMesas() }
            } catch (e: Exception) {
                Log.e("MainActivity", "Erro ao voltar às mesas", e)
                // Toast removed: error message
            }
        }

        // Configurar botão logout
        binding.btnLogout.setOnClickListener {
            try {
                showPinVerificationDialog { logout() }
            } catch (e: Exception) {
                Log.e("MainActivity", "Erro ao fazer logout", e)
                // Toast removed: error message
            }
        }
    }

    private fun getProdutosEstabelecimento() {
        val queue = Volley.newRequestQueue(this)
        val url = "https://esan-tesp-ds-paw.web.ua.pt/tesp-ds-g3/projeto/api/estabelecimento_produto/selectAll.php"

        val postRequest = object : StringRequest(
            Request.Method.POST, url,
            { response ->
                try {
                    val jsonArray = JSONArray(response)
                    val produtos = (0 until jsonArray.length()).map { i ->
                        jsonArray.getJSONObject(i).let { json ->
                            Produto(
                                idEstabelecimento = json.getInt("idEstabelecimento"),
                                idProduto = json.getInt("idProduto"),
                                nome_produto = json.getString("nome_produto"),
                                preco = json.getDouble("preco"),
                                isStock = json.getInt("isStock")
                            )
                        }
                    }

                    binding.recyclerViewProdutos.adapter = ProdutoAdapter(produtos) { produto ->
                        adicionarAoCarrinho(produto)
                    }

                } catch (e: Exception) {
                    Log.e("MainActivity", "Erro ao processar dados: ${e.message}", e)
                }
            },
            { error ->
                Log.e("MainActivity", "Erro na requisição: ${error.message}", error)
            }
        ) {
            override fun getParams() = hashMapOf("idEstabelecimento" to (idEstabelecimento ?: ""))
        }
        queue.add(postRequest)
    }

    private fun adicionarAoCarrinho(produto: Produto) {
        // Proteção contra cliques duplos
        val agora = System.currentTimeMillis()
        if (agora - ultimoClique < INTERVALO_CLIQUE) {
            android.util.Log.d("CARRINHO", "Clique ignorado (muito rápido)")
            return
        }
        ultimoClique = agora

        android.util.Log.d("CARRINHO", "Adicionando produto: ${produto.nome_produto} (ID: ${produto.idProduto})")
        android.util.Log.d("CARRINHO", "Carrinho antes: ${carrinho.size} itens")

        val index = carrinho.indexOfFirst { it.produto.idProduto == produto.idProduto }
        android.util.Log.d("CARRINHO", "Index encontrado: $index")

        if (index != -1) {
            // Produto já existe, apenas incrementar quantidade
            android.util.Log.d("CARRINHO", "Produto já existe. Quantidade anterior: ${carrinho[index].quantidade}")
            carrinho[index].quantidade++
            android.util.Log.d("CARRINHO", "Nova quantidade: ${carrinho[index].quantidade}")
            carrinhoAdapter.incrementarItem(index)
        } else {
            // Produto novo, adicionar ao carrinho
            android.util.Log.d("CARRINHO", "Produto novo, adicionando...")
            val novoItem = ItemCarrinho(produto, 1)
            carrinho.add(novoItem)
            val novaPosicao = carrinho.size - 1
            android.util.Log.d("CARRINHO", "Produto adicionado na posição: $novaPosicao. Carrinho agora tem: ${carrinho.size} itens")
            carrinhoAdapter.adicionarNovoItem(novaPosicao)
        }

        android.util.Log.d("CARRINHO", "Carrinho depois: ${carrinho.size} itens")
        atualizarTotais()
    }

    private fun alterarQuantidade(item: ItemCarrinho, novaQuantidade: Int) {
        item.quantidade = novaQuantidade
        carrinhoAdapter.atualizarItem(item)
        atualizarTotais()
    }

    private fun removerItem(item: ItemCarrinho) {
        val index = carrinho.indexOf(item)
        if (index != -1) {
            carrinho.removeAt(index)
            carrinhoAdapter.removerItem(index)
            atualizarTotais()
            // Toast removed: confirmation of removed item
        }
    }

    private fun limparCarrinho() {
        if (carrinho.isEmpty()) {
            return
        }

        val tamanho = carrinho.size
        carrinho.clear()
        carrinhoAdapter.limparTodos(tamanho)
        atualizarTotais()
    }

    private fun atualizarTotais() {
        // Atualizar total
        val total = carrinho.sumOf { it.produto.preco * it.quantidade }
        binding.tvCarrinhoTotal.text = String.format("Total: €%.2f", total)

        // Atualizar contador de itens
        val totalItens = carrinho.sumOf { it.quantidade }
        binding.tvCarrinhoItens.text = "$totalItens ${if (totalItens == 1) "item" else "itens"}"
    }

    private fun atualizarCarrinho() {
        atualizarTotais()
    }

    private fun carregarPedidosRealizados() {
        val sharedPrefs = getSharedPreferences("user_prefs", MODE_PRIVATE)
        val idPedido = sharedPrefs.getInt("idPedido", -1)
        val idEstabelecimento = sharedPrefs.getString("idEstabelecimento", null)

        if (idPedido == -1 || idEstabelecimento.isNullOrEmpty()) {
            Log.w("MainActivity", "idPedido ou idEstabelecimento não encontrados")
            mostrarSemPedidos()
            return
        }

        val queue = Volley.newRequestQueue(this)
        val url = "https://esan-tesp-ds-paw.web.ua.pt/tesp-ds-g3/projeto/api/pedido/getProdutosPedido.php"

        val postRequest = object : StringRequest(
            Request.Method.POST, url,
            { response ->
                try {
                    Log.d("MainActivity", "Resposta pedidos realizados: $response")
                    val jsonArray = JSONArray(response)

                    pedidosRealizados.clear()

                    for (i in 0 until jsonArray.length()) {
                        val json = jsonArray.getJSONObject(i)
                        val item = PedidoItem(
                            nome = json.getString("nome"),
                            quantidade = json.getInt("quantidade"),
                            obs = json.optString("obs", ""),
                            preco = json.getString("preco").toDoubleOrNull() ?: 0.0,
                            subtotal = json.getString("subtotal").toDoubleOrNull() ?: 0.0
                        )
                        pedidosRealizados.add(item)
                    }

                    atualizarUIpedidosRealizados()

                } catch (e: Exception) {
                    Log.e("MainActivity", "Erro ao processar pedidos realizados: ${e.message}", e)
                    mostrarSemPedidos()
                }
            },
            { error ->
                Log.e("MainActivity", "Erro ao carregar pedidos realizados: ${error.message}", error)
                mostrarSemPedidos()
            }
        ) {
            override fun getParams(): Map<String, String> {
                return hashMapOf(
                    "idPedido" to idPedido.toString(),
                    "idEstabelecimento" to idEstabelecimento
                )
            }
        }

        queue.add(postRequest)
    }

    private fun atualizarUIpedidosRealizados() {
        if (pedidosRealizados.isEmpty()) {
            mostrarSemPedidos()
            return
        }

        // Esconder mensagem de sem pedidos
        binding.tvSemPedidos.visibility = View.GONE
        binding.recyclerViewPedidosRealizados.visibility = View.VISIBLE
        binding.layoutResumoPedidos.visibility = View.VISIBLE

        // Atualizar adapter
        binding.recyclerViewPedidosRealizados.adapter = PedidosRealizadosAdapter(pedidosRealizados)

        // Calcular totais
        val totalItens = pedidosRealizados.sumOf { it.quantidade }
        val totalGeral = pedidosRealizados.sumOf { it.subtotal }

        // Atualizar textos
        binding.tvQuantidadeItensPedidos.text = "$totalItens ${if (totalItens == 1) "item pedido" else "itens pedidos"}"
        binding.tvTotalGeralPedidos.text = String.format("€%.2f", totalGeral)
        binding.tvTotalPedidosRealizados.text = String.format("€%.2f", totalGeral)
    }

    private fun mostrarSemPedidos() {
        binding.tvSemPedidos.visibility = View.VISIBLE
        binding.recyclerViewPedidosRealizados.visibility = View.GONE
        binding.layoutResumoPedidos.visibility = View.GONE
        binding.tvTotalPedidosRealizados.text = "€0.00"
    }

    private fun chamarFuncionario() {
        try {
            val sharedPrefs = getSharedPreferences("user_prefs", MODE_PRIVATE)
            val idPedido = sharedPrefs.getInt("idPedido", -1)

            Log.d("MainActivity", "idPedido obtido: $idPedido")

            if (idPedido == -1) {
                Log.w("MainActivity", "idPedido não existe ou é inválido")
                return
            }

            val queue = Volley.newRequestQueue(this)
            val url = "https://esan-tesp-ds-paw.web.ua.pt/tesp-ds-g3/projeto/api/pedidos_produto/chamarFuncionario.php"

            Log.d("MainActivity", "Fazendo POST para: $url com idPedido: $idPedido")

            val postRequest = object : StringRequest(
                Request.Method.POST, url,
                { response ->
                    Log.d("MainActivity", "Resposta da API: $response")
                    runOnUiThread {
                        // Toast removed: success message
                    }
                },
                { error ->
                    Log.e("MainActivity", "Erro na requisição: ${error.message}", error)
                    runOnUiThread {
                        val errorMsg = error.networkResponse?.let {
                            "Código: ${it.statusCode}, Dados: ${String(it.data)}"
                        } ?: error.message ?: "Erro desconhecido"
                        Log.e("MainActivity", "Erro ao chamar funcionário: $errorMsg")
                    }
                }
            ) {
                override fun getParams(): Map<String, String> {
                    return hashMapOf("idPedido" to idPedido.toString())
                }
            }

            queue.add(postRequest)

        } catch (e: Exception) {
            Log.e("MainActivity", "Exceção em chamarFuncionario", e)
        }
    }

    private fun voltarParaMesas() {
        val sharedPrefs = getSharedPreferences("user_prefs", MODE_PRIVATE)
        val idMesa = sharedPrefs.getString("idMesa", null)

        if (idMesa.isNullOrEmpty()) {
            Log.w("MainActivity", "idMesa não existe ou é inválido")
            return
        }

        val queue = Volley.newRequestQueue(this)
        val url = "https://esan-tesp-ds-paw.web.ua.pt/tesp-ds-g3/projeto/api/mesa/voltarSelecaoMesa.php"

        Log.d("MainActivity", "Chamando API voltarSelecaoMesa com idMesa: $idMesa")

        val postRequest = object : StringRequest(
            Request.Method.POST, url,
            { response ->
                Log.d("MainActivity", "Resposta da API voltarSelecaoMesa: $response")

                // Limpar APENAS as SharedPreferences relacionadas com mesa e pedido
                sharedPrefs.edit().apply {
                    remove("idMesa")
                    remove("numMesa")
                    remove("idPedido")
                    apply()
                }

                Log.d("MainActivity", "SharedPreferences de mesa e pedido limpas")

                // Voltar para a seleção de mesas
                val intent = Intent(this, selectMesaActivity::class.java)
                startActivity(intent)
                finish()
            },
            { error ->
                Log.e("MainActivity", "Erro na API voltarSelecaoMesa: ${error.message}", error)
            }
        ) {
            override fun getParams(): Map<String, String> {
                return hashMapOf("idMesa" to idMesa)
            }
        }

        queue.add(postRequest)
    }

    private fun logout() {
        val sharedPrefs = getSharedPreferences("user_prefs", MODE_PRIVATE)
        val idMesa = sharedPrefs.getString("idMesa", null)

        if (idMesa.isNullOrEmpty()) {
            // Se não houver mesa selecionada, faz logout diretamente
            Log.w("MainActivity", "Nenhuma mesa selecionada, fazendo logout direto")
            efetuarLogout()
            return
        }

        val queue = Volley.newRequestQueue(this)
        val url = "https://esan-tesp-ds-paw.web.ua.pt/tesp-ds-g3/projeto/api/mesa/voltarSelecaoMesa.php"

        Log.d("MainActivity", "Chamando API voltarSelecaoMesa no logout com idMesa: $idMesa")

        val postRequest = object : StringRequest(
            Request.Method.POST, url,
            { response ->
                Log.d("MainActivity", "Resposta da API voltarSelecaoMesa no logout: $response")
                // Após liberar a mesa, efetua o logout
                efetuarLogout()
            },
            { error ->
                Log.e("MainActivity", "Erro na API voltarSelecaoMesa no logout: ${error.message}", error)
                efetuarLogout()
            }
        ) {
            override fun getParams(): Map<String, String> {
                return hashMapOf("idMesa" to idMesa)
            }
        }

        queue.add(postRequest)
    }

    private fun efetuarLogout() {
        deleteSharedPreferences("user_prefs")
        val intent = Intent(this, LoginActivity::class.java)
        startActivity(intent)
        finish()

    }

    private fun showPinVerificationDialog(onSuccess: () -> Unit) {
        val dialog = Dialog(this)
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_verify_pin, null)
        dialog.setContentView(dialogView)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        val tvDisplay = dialogView.findViewById<TextView>(R.id.tvVerifyPinDisplay)
        val btnCancel = dialogView.findViewById<Button>(R.id.btnCancelVerify)
        var enteredPin = ""

        val updateDisplay = {
            tvDisplay.text = "●".repeat(enteredPin.length) + "○".repeat(4 - enteredPin.length)
        }

        val addDigit: (String) -> Unit = { digit ->
            if (enteredPin.length < 4) {
                enteredPin += digit
                updateDisplay()

                if (enteredPin.length == 4) {
                    val sharedPrefs = getSharedPreferences("user_prefs", MODE_PRIVATE)
                    val savedPin = sharedPrefs.getString("userPin", "")

                    if (enteredPin == savedPin) {
                        dialog.dismiss()
                        onSuccess()
                    } else {
                        enteredPin = ""
                        updateDisplay()
                    }
                }
            }
        }

        dialogView.findViewById<MaterialButton>(R.id.btnVerify0).setOnClickListener { addDigit("0") }
        dialogView.findViewById<MaterialButton>(R.id.btnVerify1).setOnClickListener { addDigit("1") }
        dialogView.findViewById<MaterialButton>(R.id.btnVerify2).setOnClickListener { addDigit("2") }
        dialogView.findViewById<MaterialButton>(R.id.btnVerify3).setOnClickListener { addDigit("3") }
        dialogView.findViewById<MaterialButton>(R.id.btnVerify4).setOnClickListener { addDigit("4") }
        dialogView.findViewById<MaterialButton>(R.id.btnVerify5).setOnClickListener { addDigit("5") }
        dialogView.findViewById<MaterialButton>(R.id.btnVerify6).setOnClickListener { addDigit("6") }
        dialogView.findViewById<MaterialButton>(R.id.btnVerify7).setOnClickListener { addDigit("7") }
        dialogView.findViewById<MaterialButton>(R.id.btnVerify8).setOnClickListener { addDigit("8") }
        dialogView.findViewById<MaterialButton>(R.id.btnVerify9).setOnClickListener { addDigit("9") }

        dialogView.findViewById<MaterialButton>(R.id.btnVerifyClear).setOnClickListener {
            enteredPin = ""
            updateDisplay()
        }

        dialogView.findViewById<MaterialButton>(R.id.btnVerifyDelete).setOnClickListener {
            if (enteredPin.isNotEmpty()) {
                enteredPin = enteredPin.dropLast(1)
                updateDisplay()
            }
        }

        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun mostrarDialogObservacoes(item: ItemCarrinho) {
        val dialog = Dialog(this)
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_observacoes, null)
        dialog.setContentView(dialogView)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        val etObservacoes = dialogView.findViewById<android.widget.EditText>(R.id.etObservacoes)
        val btnSalvar = dialogView.findViewById<Button>(R.id.btnSalvarObservacoes)
        val btnCancelar = dialogView.findViewById<Button>(R.id.btnCancelarObservacoes)
        val btnLimpar = dialogView.findViewById<Button>(R.id.btnLimparObservacoes)
        val tvTitulo = dialogView.findViewById<TextView>(R.id.tvObservacoesTitle)

        tvTitulo.text = "Observações - ${item.produto.nome_produto}"
        etObservacoes.setText(item.observacoes)
        etObservacoes.requestFocus()

        btnSalvar.setOnClickListener {
            val novasObservacoes = etObservacoes.text.toString().trim()
            item.observacoes = novasObservacoes
            carrinhoAdapter.atualizarItem(item)
            dialog.dismiss()

            if (novasObservacoes.isNotEmpty()) {
            }
        }

        btnLimpar.setOnClickListener {
            etObservacoes.text.clear()
        }

        btnCancelar.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun fazerPedido() {
        val sharedPrefs = getSharedPreferences("user_prefs", MODE_PRIVATE)
        val idPedido = sharedPrefs.getInt("idPedido", -1)

        if (idPedido == -1) {
            Log.e("MainActivity", "idPedido não encontrado")
            return
        }

        // Agrupar itens do carrinho: produtos iguais com observações iguais
        val itensAgrupados = mutableMapOf<Pair<Int, String>, ItemCarrinho>()

        carrinho.forEach { item ->
            val chave = Pair(item.produto.idProduto, item.observacoes)

            if (itensAgrupados.containsKey(chave)) {
                // Produto com mesmas observações já existe, somar quantidade
                itensAgrupados[chave]!!.quantidade += item.quantidade
            } else {
                // Novo produto ou produto com observações diferentes
                itensAgrupados[chave] = ItemCarrinho(
                    produto = item.produto,
                    quantidade = item.quantidade,
                    observacoes = item.observacoes
                )
            }
        }

        Log.d("MainActivity", "Total de itens agrupados: ${itensAgrupados.size}")

        val queue = Volley.newRequestQueue(this)
        val url = "https://esan-tesp-ds-paw.web.ua.pt/tesp-ds-g3/projeto/api/pedidos_produto/submitPedido.php"

        var pedidosEnviados = 0
        val totalPedidos = itensAgrupados.size

        itensAgrupados.values.forEach { item ->
            val postRequest = object : StringRequest(
                Request.Method.POST, url,
                { response ->
                    pedidosEnviados++
                    Log.d("MainActivity", "Produto enviado: ${item.produto.nome_produto}, Resposta: $response")

                    // Quando todos os pedidos forem enviados, limpar o carrinho e recarregar pedidos
                    if (pedidosEnviados == totalPedidos) {
                        Log.d("MainActivity", "Todos os produtos enviados com sucesso")
                        runOnUiThread {
                            limparCarrinho()
                            // Recarregar a lista de pedidos realizados
                            carregarPedidosRealizados()
                        }
                    }
                },
                { error ->
                    pedidosEnviados++
                    Log.e("MainActivity", "Erro ao enviar produto ${item.produto.nome_produto}: ${error.message}", error)

                    // Mesmo com erro, verificar se todos foram processados
                    if (pedidosEnviados == totalPedidos) {
                        Log.d("MainActivity", "Processamento concluído (com alguns erros)")
                        runOnUiThread {
                            limparCarrinho()
                            // Recarregar a lista de pedidos realizados mesmo com erros
                            carregarPedidosRealizados()
                        }
                    }
                }
            ) {
                override fun getParams(): Map<String, String> {
                    return hashMapOf(
                        "idProduto" to item.produto.idProduto.toString(),
                        "idPedido" to idPedido.toString(),
                        "qtd" to item.quantidade.toString(),
                        "obs" to item.observacoes
                    )
                }
            }

            queue.add(postRequest)
        }
    }
}