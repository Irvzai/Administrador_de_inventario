package com.example.proyectofinal

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.proyectofinal.databinding.ActivityVentaBinding
import com.example.proyectofinal.databinding.ItemCarritoBinding
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

class VentaActivity : AppCompatActivity() {
    private lateinit var binding: ActivityVentaBinding
    private val db by lazy { Almacen(applicationContext) }
    private val moneda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX"))
    private val carrito = mutableMapOf<Producto, Int>() // Producto -> Cantidad
    private lateinit var adaptador: CarritoAdapter

    private val escaner = registerForActivityResult(ScanContract()) { resultado ->
        resultado.contents?.let { codigo ->
            agregarPorCodigo(codigo)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityVentaBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val bordes = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(bordes.left, bordes.top, bordes.right, bordes.bottom)
            insets
        }

        binding.toolbarVenta.setNavigationOnClickListener { finish() }
        ViewCompat.setOnApplyWindowInsetsListener(binding.toolbarVenta) { view, insets ->
            val statusBar = insets.getInsets(WindowInsetsCompat.Type.statusBars())
            view.setPadding(view.paddingLeft, statusBar.top, view.paddingRight, view.paddingBottom)
            val params = view.layoutParams
            params.height = (56 * resources.displayMetrics.density).toInt() + statusBar.top
            view.layoutParams = params
            insets
        }
        ViewCompat.requestApplyInsets(binding.toolbarVenta)

        adaptador = CarritoAdapter(carrito.toList(), { producto, nuevaCantidad ->
            if (nuevaCantidad <= 0) {
                carrito.remove(producto)
            } else {
                carrito[producto] = nuevaCantidad
            }
            actualizarTotal()
            adaptador.actualizar(carrito.toList())
        }, { producto ->
            carrito.remove(producto)
            actualizarTotal()
            adaptador.actualizar(carrito.toList())
        })

        binding.rvCarrito.adapter = adaptador

        binding.btnEscanearVenta.setOnClickListener {
            escaner.launch(ScanOptions().setCaptureActivity(LectorActivity::class.java).setPrompt("Escanea el código del producto").setBeepEnabled(false)
                .setDesiredBarcodeFormats(ScanOptions.ONE_D_CODE_TYPES))
        }

        binding.etCodigoVenta.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                val codigo = binding.etCodigoVenta.text.toString().trim()
                if (codigo.isNotEmpty()) {
                    agregarPorCodigo(codigo)
                    binding.etCodigoVenta.setText("")
                }
                true
            } else false
        }

        binding.btnCobrar.setOnClickListener {
            if (carrito.isEmpty()) {
                Toast.makeText(this, "El carrito está vacío. Escanea productos para vender.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Verificar stock antes de procesar
            val productosActuales = db.productos()
            for ((p, cant) in carrito) {
                val stockReal = productosActuales.find { it.id == p.id }?.stock ?: 0
                if (stockReal < cant) {
                    Toast.makeText(this, "Stock insuficiente para ${p.nombre} (Disponibles: $stockReal)", Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
            }

            var totalCentavos = 0L
            for ((p, cant) in carrito) {
                val stockReal = productosActuales.find { it.id == p.id }?.stock ?: 0
                val nuevoStock = stockReal - cant
                db.actualizarStock(p.id, nuevoStock, p.foto, p.nombre, p.codigo, p.centavos)
                totalCentavos += p.centavos * cant
            }

            Toast.makeText(this, "¡Venta completada por ${moneda.format(BigDecimal.valueOf(totalCentavos, 2))}!", Toast.LENGTH_LONG).show()
            finish()
        }

        actualizarTotal()
    }

    private fun agregarPorCodigo(codigo: String) {
        val productos = db.productos()
        val producto = productos.find { it.codigo.equals(codigo, ignoreCase = true) || it.nombre.contains(codigo, ignoreCase = true) }
        if (producto == null) {
            Toast.makeText(this, "Producto no encontrado: $codigo", Toast.LENGTH_SHORT).show()
            return
        }

        val cantidadActual = carrito[producto] ?: 0
        if (cantidadActual >= producto.stock) {
            Toast.makeText(this, "Stock máximo alcanzado para ${producto.nombre} (${producto.stock})", Toast.LENGTH_SHORT).show()
            return
        }

        carrito[producto] = cantidadActual + 1
        actualizarTotal()
        adaptador.actualizar(carrito.toList())
        Toast.makeText(this, "Agregado: ${producto.nombre}", Toast.LENGTH_SHORT).show()
    }

    private fun actualizarTotal() {
        var total = 0L
        for ((p, cant) in carrito) {
            total += p.centavos * cant
        }
        binding.tvTotalVenta.text = moneda.format(BigDecimal.valueOf(total, 2))
    }
}

class CarritoAdapter(
    private var items: List<Pair<Producto, Int>>,
    private val onCambiarCantidad: (Producto, Int) -> Unit,
    private val onEliminar: (Producto) -> Unit
) : RecyclerView.Adapter<CarritoAdapter.FilaCarrito>() {
    private val moneda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX"))

    class FilaCarrito(val ui: ItemCarritoBinding) : RecyclerView.ViewHolder(ui.root)

    override fun getItemCount() = items.size

    fun actualizar(nuevosItems: List<Pair<Producto, Int>>) {
        items = nuevosItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        FilaCarrito(ItemCarritoBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: FilaCarrito, position: Int) {
        val (p, cant) = items[position]
        val subtotal = p.centavos * cant
        with(holder.ui) {
            tvNombreCarrito.text = p.nombre
            tvDetalleCarrito.text = "$cant x ${moneda.format(BigDecimal.valueOf(p.centavos, 2))} = ${moneda.format(BigDecimal.valueOf(subtotal, 2))}"
            tvCantidadCarrito.text = cant.toString()

            btnMasCarrito.setOnClickListener {
                if (cant < p.stock) {
                    onCambiarCantidad(p, cant + 1)
                }
            }

            btnMenosCarrito.setOnClickListener {
                if (cant > 1) {
                    onCambiarCantidad(p, cant - 1)
                } else {
                    onEliminar(p)
                }
            }
        }
    }
}
