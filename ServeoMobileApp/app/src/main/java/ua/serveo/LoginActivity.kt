package ua.serveo

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley
import org.json.JSONObject
import com.android.volley.toolbox.StringRequest
import ua.serveo.databinding.ActivityLoginBinding
import kotlin.jvm.java

class LoginActivity : AppCompatActivity() {
    val binding by lazy {
        ActivityLoginBinding.inflate(layoutInflater)

    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Check saved login / mesa/pedido and redirect early
        val sharedPref = getSharedPreferences("user_prefs", MODE_PRIVATE)
        val idEstabelecimento = sharedPref.getString("idEstabelecimento", null)
        if (!idEstabelecimento.isNullOrEmpty()) {
            val idMesa = sharedPref.getString("idMesa", null)
            val idPedido = sharedPref.getInt("idPedido", -1)

            val targetActivity = if (!idMesa.isNullOrEmpty() && idPedido != -1) {
                // If there's a mesa and pedido, go directly to MainActivity
                MainActivity::class.java
            } else {
                // If logged in but no mesa/pedido, go to mesa selection
                selectMesaActivity::class.java
            }

            startActivity(Intent(this, targetActivity).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
            finish()
            return
        }

        enableEdgeToEdge()
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
    }


    fun doLogin(view: View) {
        val queue = Volley.newRequestQueue(this)
        val url = "https://esan-tesp-ds-paw.web.ua.pt/tesp-ds-g3/projeto/api/login/checkLoginMobile.php"

        val stringRequest = object : StringRequest(
            Method.POST, url,
            { response ->
                try {
                    val jsonResponse = JSONObject(response)
                    val estado = jsonResponse.getString("estado")

                    if (estado == "OK") {
                        // SUCESSO
                        val sharedPref = getSharedPreferences("user_prefs", MODE_PRIVATE)
                        with(sharedPref.edit()) {
                            val idEstabelecimento = jsonResponse.getString("idEstabelecimento")
                            putString("idEstabelecimento", idEstabelecimento)
                            val nomeEstabelecimento = jsonResponse.getString("nome")
                            putString("nomeEstabelecimento", nomeEstabelecimento)
                            apply()
                        }

                        if (binding.checkBox.isChecked) {
                            with(sharedPref.edit()) {
                                putString("username", binding.editTextUsername.text.toString())
                                apply()
                            }
                        }

                        // Redirecionar para SetPinActivity
                        val intent = Intent(this, SetPinActivity::class.java)
                        startActivity(intent)
                        finish()
                    } else {
                        val mensagem = jsonResponse.optString("mensagem", "Credenciais inválidas.")
                        // Log the error message instead of showing a Toast
                        Log.w("LoginActivity", "Login falhou: $mensagem")
                    }

                } catch (e: Exception) {
                    // Log the exception instead of showing a Toast
                    Log.e("LoginActivity", "Erro ao processar a resposta do servidor", e)
                }
            },
            { error ->
                val networkResponse = error.networkResponse
                var errorMessage = "Credenciais inválidas ou erro de conexão."

                if (networkResponse?.data != null) {
                    try {
                        val responseBody = String(networkResponse.data, Charsets.UTF_8)
                        val errorJson = JSONObject(responseBody)
                        errorMessage = errorJson.optString("mensagem", "Credenciais inválidas.")
                    } catch (e: Exception) {
                        errorMessage = "Credenciais inválidas."
                    }
                }
                // Log the error message instead of showing a Toast
                Log.e("LoginActivity", "Erro no login: $errorMessage")
            }
        ) {
            override fun getParams(): MutableMap<String, String> {
                val params: MutableMap<String, String> = HashMap()
                params["username"] = binding.editTextUsername.text.toString()
                params["password"] = binding.editTextPassword.text.toString()
                return params
            }
        }

        queue.add(stringRequest)
    }
}