package ua.serveo

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import ua.serveo.databinding.ActivitySetPinBinding

class SetPinActivity : AppCompatActivity() {
    private val binding by lazy { ActivitySetPinBinding.inflate(layoutInflater) }
    private var pin = ""
    private var confirmPin = ""
    private var isConfirming = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        setContentView(binding.root)

        binding.tvPinTitle.text = "Defina um PIN de 4 dígitos"
        updatePinDisplay()

        setupNumberButtons()

        binding.btnClearPin.setOnClickListener {
            clearPin()
        }

        binding.btnDeletePin.setOnClickListener {
            deleteLastDigit()
        }
    }

    private fun setupNumberButtons() {
        binding.btn0.setOnClickListener { addDigit("0") }
        binding.btn1.setOnClickListener { addDigit("1") }
        binding.btn2.setOnClickListener { addDigit("2") }
        binding.btn3.setOnClickListener { addDigit("3") }
        binding.btn4.setOnClickListener { addDigit("4") }
        binding.btn5.setOnClickListener { addDigit("5") }
        binding.btn6.setOnClickListener { addDigit("6") }
        binding.btn7.setOnClickListener { addDigit("7") }
        binding.btn8.setOnClickListener { addDigit("8") }
        binding.btn9.setOnClickListener { addDigit("9") }
    }

    private fun addDigit(digit: String) {
        if (isConfirming) {
            if (confirmPin.length < 4) {
                confirmPin += digit
                updatePinDisplay()

                if (confirmPin.length == 4) {
                    verifyPins()
                }
            }
        } else {
            if (pin.length < 4) {
                pin += digit
                updatePinDisplay()

                if (pin.length == 4) {
                    isConfirming = true
                    binding.tvPinTitle.text = "Confirme o PIN"
                    updatePinDisplay()
                }
            }
        }
    }

    private fun verifyPins() {
        if (pin == confirmPin) {
            val sharedPrefs = getSharedPreferences("user_prefs", MODE_PRIVATE)
            sharedPrefs.edit().putString("userPin", pin).apply()

            val intent = Intent(this, selectMesaActivity::class.java)
            startActivity(intent)
            finish()
        } else {
            pin = ""
            confirmPin = ""
            isConfirming = false
            binding.tvPinTitle.text = "Defina um PIN de 4 dígitos"
            updatePinDisplay()
        }
    }

    private fun updatePinDisplay() {
        val currentPin = if (isConfirming) confirmPin else pin
        binding.tvPinDisplay.text = "●".repeat(currentPin.length) + "○".repeat(4 - currentPin.length)
    }

    private fun clearPin() {
        if (isConfirming) {
            confirmPin = ""
        } else {
            pin = ""
        }
        updatePinDisplay()
    }

    private fun deleteLastDigit() {
        if (isConfirming) {
            if (confirmPin.isNotEmpty()) {
                confirmPin = confirmPin.dropLast(1)
            }
        } else {
            if (pin.isNotEmpty()) {
                pin = pin.dropLast(1)
            }
        }
        updatePinDisplay()
    }
}
