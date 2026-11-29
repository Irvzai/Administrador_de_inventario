package com.example.proyectofinal

import android.content.Intent
import android.database.sqlite.SQLiteConstraintException
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import coil.load
import com.example.proyectofinal.databinding.*
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import java.math.BigDecimal
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    private val db by lazy { Almacen(applicationContext) }
    private val worker = Executors.newSingleThreadExecutor()
    private var cuenta: String? = null
    private var lista: ActivityInventarioBinding? = null
    private var form: ActivityProductoFormBinding? = null
    private var editId = 0L
    private var foto: String? = null
    private var consulta = ""
    private val admin get() = cuenta == "admin"

    private val escaner = registerForActivityResult(ScanContract()) { resultado ->
        resultado.contents?.let { codigo ->
            form?.etCodigo?.setText(codigo) ?: lista?.etBuscar?.setText(codigo)
        }
    }
    private val imagen = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null && form != null && admin) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                foto = uri.toString()
                form?.ivProductoForm?.load(uri)
            } catch (e: SecurityException) {
                aviso("Elige una imagen disponible en este dispositivo.")
            }
        }
    }
    private val camara = registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap != null && form != null && admin) {
            try {
                val archivo = java.io.File(cacheDir, "producto_${System.currentTimeMillis()}.jpg")
                archivo.outputStream().use { out ->
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out)
                }
                val uri = Uri.fromFile(archivo)
                foto = uri.toString()
                form?.ivProductoForm?.load(uri)
            } catch (e: Exception) {
                aviso("No se pudo guardar la foto de la cámara.")
            }
        }
    }
    private val pedirPermisoCamara = registerForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        if (concedido) {
            camara.launch(null)
        } else {
            aviso("Se requiere permiso de cámara para tomar fotos.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val prefs = getSharedPreferences("prefs", MODE_PRIVATE)
        val esOscuro = prefs.getBoolean("modo_oscuro", false)
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(
            if (esOscuro) androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES 
            else androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
        )

        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        cuenta = savedInstanceState?.getString("cuenta")
        consulta = savedInstanceState?.getString("consulta").orEmpty()
        if (cuenta == null) login()
        else if (admin && savedInstanceState?.containsKey("editId") == true) {
            editId = savedInstanceState.getLong("editId")
            formulario(db.productos().find { it.id == editId })
            foto = savedInstanceState.getString("foto")
            form?.ivProductoForm?.load(foto)
        } else inventario()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    form != null -> inventario()
                    cuenta != null -> salir()
                    else -> finish()
                }
            }
        })
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("cuenta", cuenta)
        outState.putString("consulta", consulta)
        if (form != null) {
            outState.putLong("editId", editId)
            outState.putString("foto", foto)
        }
    }

    private fun presentar(root: View) {
        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bordes = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(bordes.left, bordes.top, bordes.right, bordes.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }
    private fun aviso(texto: String) = Toast.makeText(this, texto, Toast.LENGTH_SHORT).show()

    private fun login() {
        lista = null
        form = null
        val ui = ActivityLoginBinding.inflate(layoutInflater)
        presentar(ui.root)
        val inicial = !db.configurado()
        if (inicial) {
            ui.tvSubtituloLogin.text = "Configura las cuentas de este almacén. Elige dos contraseñas distintas de al menos 8 caracteres."
            ui.tilUsuario.hint = "Contraseña de admin"
            ui.tilPassword.hint = "Contraseña de empleado"
            ui.etUsuario.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            ui.btnLogin.text = "Crear almacén"
        } else ui.tvSubtituloLogin.text = "Ingresa con tu cuenta admin o empleado."
        ui.etUsuario.isSaveEnabled = false
        ui.etPassword.isSaveEnabled = false
        ui.btnLogin.setOnClickListener {
            val primero = ui.etUsuario.text.toString()
            val segundo = ui.etPassword.text.toString()
            if (inicial && (primero.length < 8 || segundo.length < 8 || primero == segundo)) {
                ui.tvErrorLogin.text = "Usa dos contraseñas distintas de al menos 8 caracteres."
                ui.tvErrorLogin.isVisible = true
                return@setOnClickListener
            }
            ui.btnLogin.isEnabled = false
            ui.progressLogin.isVisible = true
            worker.execute {
                val usuario = primero.trim().lowercase()
                val ok = if (inicial) {
                    runCatching { db.configurar(primero, segundo) }.isSuccess
                } else db.autenticar(usuario, segundo)
                runOnUiThread {
                    if (isDestroyed || isFinishing) return@runOnUiThread
                    ui.btnLogin.isEnabled = true
                    ui.progressLogin.isVisible = false
                    if (ok) {
                        cuenta = if (inicial) "admin" else usuario
                        inventario()
                    } else if (inicial && db.configurado()) login()
                    else ui.tvErrorLogin.isVisible = true
                }
            }
        }
    }

    private fun salir() {
        cuenta = null
        consulta = ""
        login()
    }

    private fun inventario() {
        form = null
        val ui = ActivityInventarioBinding.inflate(layoutInflater)
        lista = ui
        presentar(ui.root)
        ui.toolbarInventario.subtitle = if (admin) "Anaquel  ·  Administrador" else "Anaquel  ·  Empleado"
        ui.toolbarInventario.setNavigationOnClickListener { ui.drawerLayout.open() }
        ui.btnCerrarSesion.setOnClickListener { salir() }
        ViewCompat.setOnApplyWindowInsetsListener(ui.toolbarInventario) { view, insets ->
            val statusBar = insets.getInsets(WindowInsetsCompat.Type.statusBars())
            view.setPadding(view.paddingLeft, statusBar.top, view.paddingRight, view.paddingBottom)
            val params = view.layoutParams
            params.height = (80 * resources.displayMetrics.density).toInt() + statusBar.top
            view.layoutParams = params
            insets
        }
        ViewCompat.requestApplyInsets(ui.toolbarInventario)
        ui.fabAgregar.isVisible = admin
        ui.fabAgregar.setOnClickListener { formulario(null) }
        ui.btnEscanear.setOnClickListener { escanear() }
        ui.btnVender.setOnClickListener { startActivity(Intent(this, VentaActivity::class.java)) }

        ui.navView.getHeaderView(0)?.findViewById<android.widget.TextView>(R.id.tvHeaderRol)?.text =
            if (admin) "Anaquel · Administrador" else "Anaquel · Empleado"

        ui.navView.setNavigationItemSelectedListener { item ->
            ui.drawerLayout.close()
            when (item.itemId) {
                R.id.navConfiguracion -> {
                    val intent = Intent(this, ConfiguracionActivity::class.java).apply {
                        putExtra("cuenta", cuenta)
                    }
                    startActivity(intent)
                    true
                }
                R.id.navSalir -> {
                    salir()
                    true
                }
                else -> false
            }
        }

        val adaptador = ProductosAdapter(admin, ::formulario, ::confirmarEliminar)
        ui.rvProductos.adapter = adaptador
        val productos = db.productos()
        fun filtrar(texto: String) {
            consulta = texto
            val q = texto.trim()
            val visibles = productos.filter { it.nombre.contains(q, true) || it.codigo.contains(q, true) }
            adaptador.mostrar(visibles)
            ui.tvContador.text = if (visibles.size == 1) "1 producto" else "${visibles.size} productos"
            ui.layoutVacio.isVisible = visibles.isEmpty()
            ui.rvProductos.isVisible = visibles.isNotEmpty()
            ui.vacioTitulo.text = if (q.isEmpty()) "Tu inventario está vacío" else "Sin coincidencias"
            ui.vacioDetalle.text = when {
                q.isNotEmpty() -> "Prueba con otro nombre o código."
                admin -> "Agrega tu primer producto para empezar."
                else -> "Aquí aparecerán los productos que registre el administrador."
            }
        }
        ui.etBuscar.setText(consulta)
        filtrar(consulta)
        ui.etBuscar.doAfterTextChanged { filtrar(it.toString()) }
    }

    private fun confirmarEliminar(p: Producto) {
        if (!admin) return
        MaterialAlertDialogBuilder(this).setTitle("¿Eliminar ${p.nombre}?")
            .setMessage("El producto se quitará de este inventario.")
            .setNegativeButton("Cancelar", null).setPositiveButton("Eliminar") { _, _ ->
                if (admin) { db.eliminar(p.id); inventario() }
            }.show()
    }

    private fun escanear() {
        escaner.launch(ScanOptions().setCaptureActivity(LectorActivity::class.java).setPrompt("Centra el código de barras").setBeepEnabled(false)
            .setDesiredBarcodeFormats(ScanOptions.ONE_D_CODE_TYPES))
    }

    private fun formulario(p: Producto?) {
        if (!admin) return
        val ui = ActivityProductoFormBinding.inflate(layoutInflater)
        form = ui
        lista = null
        editId = p?.id ?: 0L
        foto = p?.foto
        presentar(ui.root)
        ui.toolbarForm.title = if (p == null) "Nuevo producto" else "Editar producto"
        ui.toolbarForm.setNavigationOnClickListener { inventario() }
        ViewCompat.setOnApplyWindowInsetsListener(ui.toolbarForm) { view, insets ->
            val statusBar = insets.getInsets(WindowInsetsCompat.Type.statusBars())
            view.setPadding(view.paddingLeft, statusBar.top, view.paddingRight, view.paddingBottom)
            val params = view.layoutParams
            params.height = (56 * resources.displayMetrics.density).toInt() + statusBar.top
            view.layoutParams = params
            insets
        }
        ViewCompat.requestApplyInsets(ui.toolbarForm)
        ui.btnCancelar.setOnClickListener { inventario() }
        ui.etNombre.setText(p?.nombre)
        ui.etCodigo.setText(p?.codigo)
        ui.etPrecio.setText(p?.let { BigDecimal.valueOf(it.centavos, 2).toPlainString() })
        ui.etStock.setText(p?.stock?.toString() ?: "0")
        ui.ivProductoForm.load(foto)
        ui.btnTomarFoto.setOnClickListener {
            if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                camara.launch(null)
            } else {
                pedirPermisoCamara.launch(android.Manifest.permission.CAMERA)
            }
        }
        ui.btnElegirImagen.setOnClickListener { imagen.launch(arrayOf("image/*")) }
        ui.tilCodigo.setEndIconOnClickListener { escanear() }
        ui.btnGuardar.setOnClickListener { guardar(ui) }
    }

    private fun guardar(ui: ActivityProductoFormBinding) {
        if (!admin) return
        val nombre = ui.etNombre.text.toString().trim()
        val codigo = ui.etCodigo.text.toString().trim()
        val precio = ui.etPrecio.text.toString().replace(',', '.').toBigDecimalOrNull()
        val centavos = precio?.takeIf { it.scale() in 0..2 && it.signum() >= 0 }
            ?.let { runCatching { it.movePointRight(2).longValueExact() }.getOrNull() }
        val stock = ui.etStock.text.toString().toIntOrNull()?.takeIf { it >= 0 }
        ui.tilNombre.error = if (nombre.isEmpty()) "Escribe el nombre del producto." else null
        ui.tilPrecio.error = if (centavos == null) "Ingresa un precio válido con hasta dos decimales." else null
        ui.tilStock.error = if (stock == null) "Ingresa una cantidad entera positiva o cero." else null
        ui.tilCodigo.error = null
        if (nombre.isEmpty() || centavos == null || stock == null) return
        try {
            db.guardar(Producto(editId, nombre, codigo, centavos, stock, foto))
            consulta = ""
            inventario()
            aviso("Producto guardado")
        } catch (e: SQLiteConstraintException) {
            ui.tilCodigo.error = "Otro producto ya tiene este código."
            ui.etCodigo.requestFocus()
        }
    }

    override fun onDestroy() {
        worker.execute { db.close() }
        worker.shutdown()
        super.onDestroy()
    }
}
