package com.example.proyectofinal

import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import com.example.proyectofinal.databinding.ActivityConfiguracionBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.concurrent.Executors

class ConfiguracionActivity : AppCompatActivity() {
    private lateinit var binding: ActivityConfiguracionBinding
    private val db by lazy { Almacen(applicationContext) }
    private val worker = Executors.newSingleThreadExecutor()
    private val prefs by lazy { getSharedPreferences("prefs", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityConfiguracionBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val bordes = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(bordes.left, bordes.top, bordes.right, bordes.bottom)
            insets
        }

        binding.toolbarConfig.setNavigationOnClickListener { finish() }
        ViewCompat.setOnApplyWindowInsetsListener(binding.toolbarConfig) { view, insets ->
            val statusBar = insets.getInsets(WindowInsetsCompat.Type.statusBars())
            view.setPadding(view.paddingLeft, statusBar.top, view.paddingRight, view.paddingBottom)
            val params = view.layoutParams
            params.height = (56 * resources.displayMetrics.density).toInt() + statusBar.top
            view.layoutParams = params
            insets
        }
        ViewCompat.requestApplyInsets(binding.toolbarConfig)

        val cuenta = intent.getStringExtra("cuenta") ?: "empleado"
        val admin = cuenta == "admin"

        binding.layoutAdminConfig.isVisible = admin

        val esOscuro = prefs.getBoolean("modo_oscuro", false)
        binding.switchTema.isChecked = esOscuro

        binding.switchTema.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("modo_oscuro", isChecked).apply()
            val modo = if (isChecked) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            AppCompatDelegate.setDefaultNightMode(modo)
            recreate()
        }

        binding.btnCambiarClaveEmpleado.setOnClickListener {
            if (admin) {
                mostrarDialogoAutorizacionAdmin()
            }
        }
    }

    private fun mostrarDialogoAutorizacionAdmin() {
        val etAdminPass = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            hint = "Contraseña de administrador"
        }
        val etNuevaPass = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            hint = "Nueva contraseña de empleado (mín. 8)"
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (16 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad)
            addView(etAdminPass)
            addView(etNuevaPass, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = (12 * resources.displayMetrics.density).toInt()
            })
        }

        MaterialAlertDialogBuilder(this)
            .setTitle("Autorización requerida")
            .setView(layout)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Autorizar y cambiar") { _, _ ->
                val passAdmin = etAdminPass.text.toString()
                val nuevaEmpleado = etNuevaPass.text.toString()

                if (nuevaEmpleado.length < 8) {
                    Toast.makeText(this, "La nueva contraseña debe tener al menos 8 caracteres.", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                worker.execute {
                    val autorizado = db.autenticar("admin", passAdmin)
                    runOnUiThread {
                        if (autorizado) {
                            worker.execute {
                                db.actualizarPasswordEmpleado(nuevaEmpleado)
                                runOnUiThread {
                                    Toast.makeText(this, "Contraseña de empleado actualizada con éxito.", Toast.LENGTH_LONG).show()
                                }
                            }
                        } else {
                            Toast.makeText(this, "Contraseña de administrador incorrecta.", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }.show()
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
