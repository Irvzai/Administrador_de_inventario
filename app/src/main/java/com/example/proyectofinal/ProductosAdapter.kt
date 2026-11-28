package com.example.proyectofinal

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.proyectofinal.databinding.ItemProductoBinding
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

class ProductosAdapter(
    private val admin: Boolean,
    private val editar: (Producto) -> Unit,
    private val eliminar: (Producto) -> Unit
) : RecyclerView.Adapter<ProductosAdapter.Fila>() {
    private val moneda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX"))
    private var filas = emptyList<Producto>()
    class Fila(val ui: ItemProductoBinding) : RecyclerView.ViewHolder(ui.root)
    override fun getItemCount() = filas.size
    fun mostrar(lista: List<Producto>) {
        filas = lista
        notifyDataSetChanged()
    }
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Fila(ItemProductoBinding.inflate(LayoutInflater.from(parent.context), parent, false))
    override fun onBindViewHolder(holder: Fila, position: Int) {
        val producto = filas[position]
        with(holder.ui) {
            tvNombre.text = producto.nombre
            tvCodigo.text = producto.codigo
            tvCodigo.isVisible = producto.codigo.isNotEmpty()
            tvPrecio.text = moneda.format(BigDecimal.valueOf(producto.centavos, 2))
            tvStock.text = if (producto.stock == 0) "Agotado" else "${producto.stock} en existencia"
            ivProducto.load(producto.foto) { fallback(R.drawable.placeholder_producto); error(R.drawable.placeholder_producto) }
            layoutAccionesAdmin.isVisible = admin
            btnEditar.setOnClickListener { editar(producto) }
            btnEliminar.setOnClickListener { eliminar(producto) }
        }
    }
}
