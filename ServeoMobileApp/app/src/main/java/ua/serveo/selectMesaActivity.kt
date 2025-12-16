package ua.serveo

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.GridLayout
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.android.volley.Request
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.StringRequest
import com.android.volley.toolbox.Volley
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import ua.serveo.databinding.ActivitySelectMesaBinding

class selectMesaActivity : AppCompatActivity() {
    private val binding by lazy {
        ActivitySelectMesaBinding.inflate(layoutInflater)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(binding.root)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }


        val sharedPreferences = getSharedPreferences("user_prefs", MODE_PRIVATE)

        val nomeEstabelecimento = sharedPreferences.getString("nomeEstabelecimento", "Nome do Bar")
        val idEstabelecimento = sharedPreferences.getString("idEstabelecimento", null)

        binding.barNameTextview.text = nomeEstabelecimento

        val queue = Volley.newRequestQueue(this)
        val url = "https://esan-tesp-ds-paw.web.ua.pt/tesp-ds-g3/projeto/api/mesa/selectAllNaoAssociadas.php"

        if (idEstabelecimento != null) {
            val stringRequest = object : StringRequest(
                Method.POST, url,
                { response ->
                    android.util.Log.d("API_SUCCESS", "Resposta: $response")
                    try {
                        val mesasContainer = binding.mesasContainer
                        mesasContainer.removeAllViews()

                        val jsonArray = JSONArray(response)

                        for (i in 0 until jsonArray.length()) {
                            val mesaObject = jsonArray.getJSONObject(i)
                            val numMesa = mesaObject.getString("numMesa")
                            val idMesa = mesaObject.getString("id")

                            // Corrigido: Usar AppCompatButton em vez de SquareButton
                            val button = AppCompatButton(this)
                            button.text = numMesa
                            button.setTextColor(Color.parseColor("#0F62FE"))
                            button.textSize = 18f
                            button.isAllCaps = false

                            // --- Início da Estilização do Botão ---
                            val cornerRadius = 24f
                            val strokeWidth = 4
                            val strokeColor = Color.parseColor("#0F62FE")
                            val fillColor = Color.parseColor("#F4F4F4")
                            val rippleColor = Color.parseColor("#A6C8FF")

                            val buttonShape = GradientDrawable().apply {
                                shape = GradientDrawable.RECTANGLE
                                cornerRadii = floatArrayOf(cornerRadius, cornerRadius, cornerRadius, cornerRadius, cornerRadius, cornerRadius, cornerRadius, cornerRadius)
                                setColor(fillColor)
                                setStroke(strokeWidth, strokeColor)
                            }

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                                button.background = RippleDrawable(ColorStateList.valueOf(rippleColor), buttonShape, null)
                            } else {
                                button.background = buttonShape
                            }
                            // --- Fim da Estilização do Botão ---

                            val layoutParams = GridLayout.LayoutParams().apply {
                                setMargins(16, 16, 16, 16)
                                width = 0
                                // A altura será ajustada para que o botão seja visível
                                height = GridLayout.LayoutParams.WRAP_CONTENT
                                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                                // A linha 'rowSpec' foi removida para corrigir o problema de visibilidade
                            }
                            button.layoutParams = layoutParams
                            button.elevation = 8f
                            // Definir uma altura mínima para garantir que o botão tenha um bom tamanho
                            button.minHeight = 200

                            button.setOnClickListener {
                                val editor = sharedPreferences.edit()
                                editor.putString("idMesa", idMesa)
                                editor.putString("numMesa", numMesa)
                                editor.apply()

                                // Chamar a função para criar o pedido
                                createPedido(idMesa)
                            }

                            mesasContainer.addView(button)
                        }

                    } catch (e: JSONException) {
                        android.util.Log.e("JSON_ERROR", "Erro ao analisar JSON: ${e.message}")
                    }
                },
                { error ->
                    android.util.Log.e("API_ERROR", "Erro: ${error.message}")
                }) {

                override fun getParams(): MutableMap<String, String> {
                    val params = HashMap<String, String>()
                    params["idEstabelecimento"] = idEstabelecimento
                    return params
                }
            }
            queue.add(stringRequest)
        } else {
            android.util.Log.e("API_CALL", "idEstabelecimento é nulo. A chamada à API não foi feita.")
        }
    }

    private fun createPedido(idMesa: String) {
        val sharedPreferences = getSharedPreferences("user_prefs", MODE_PRIVATE)
        val queue = Volley.newRequestQueue(this)
        val url = "https://esan-tesp-ds-paw.web.ua.pt/tesp-ds-g3/projeto/api/pedido/createPedido.php"

        val stringRequest = object : StringRequest(Request.Method.POST, url,
            { response ->
                try {
                    // 2. Convertemos a string de resposta num JSONObject
                    val jsonResponse = JSONObject(response)

                    android.util.Log.d("API_RESPONSE", "Resposta da API: $response")

                    val status = jsonResponse.getString("status")

                    if (status == "ok") {
                        val idPedido = jsonResponse.getInt("id")
                        val editor = sharedPreferences.edit()
                        editor.putInt("idPedido", idPedido)
                        editor.apply()

                        // Avançar para a MainActivity
                        val intent = Intent(this, MainActivity::class.java)
                        startActivity(intent)
                        finish()
                    } else {
                        android.util.Log.e("API_RESPONSE", "Status não é 'ok'. Permanecendo na atividade.")
                    }
                } catch (e: JSONException) {
                    android.util.Log.e("JSON_ERROR", "Erro ao analisar JSON: ${e.message}")
                }
            },
            { error ->
                android.util.Log.e("API_ERROR", "Erro na chamada à API: ${error.message}")
            }

        )
        {
            // O getParams() funciona de forma nativa e fiável com o StringRequest.
            override fun getParams(): MutableMap<String, String> {
                val params: MutableMap<String, String> = HashMap()
                params["idMesa"] =  idMesa
                return params
            }
        }
        queue.add(stringRequest)
    }
}
