package com.example.proyectofinal

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class CatalogoTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val archivo = "catalogo-prueba-${UUID.randomUUID()}.db"

    @After fun limpiarBaseDePrueba() {
        context.deleteDatabase(archivo)
    }

    @Test fun lasVeinteFotosSeAbrenDesdeElInventario() = runBlocking {
        val productos = Almacen(context, archivo).use { it.productos() }
        assertEquals((101..120).map { "ANA-$it" }.toSet(), productos.map { it.codigo }.toSet())
        assertEquals(20, productos.size)
        val huellas = mutableSetOf<ByteBuffer>()
        for (producto in productos) {
            val ruta = "catalogo/${producto.codigo}.jpg"
            assertEquals("file:///android_asset/$ruta", producto.foto)
            val bytes = context.assets.open(ruta).use { it.readBytes() }
            val huella = MessageDigest.getInstance("SHA-256").digest(bytes)
            assertTrue("Foto repetida en ${producto.codigo}", huellas.add(ByteBuffer.wrap(huella)))
            val solicitud = ImageRequest.Builder(context).data(producto.foto).size(160).build()
            val resultado = context.imageLoader.execute(solicitud)
            assertTrue("Coil no pudo abrir $ruta", resultado is SuccessResult)
            assertTrue((resultado as SuccessResult).drawable.intrinsicWidth > 0)
        }
    }

    @Test fun actualizarDesdeVersionUnoRespetaDatosYPermiteEditarYEliminar() {
        context.openOrCreateDatabase(archivo, Context.MODE_PRIVATE, null).use { db ->
            db.execSQL("CREATE TABLE cuentas(usuario TEXT PRIMARY KEY, sal BLOB NOT NULL, clave BLOB NOT NULL)")
            db.execSQL("INSERT INTO cuentas VALUES('admin', x'11', x'22')")
            db.execSQL("CREATE TABLE productos(id INTEGER PRIMARY KEY, nombre TEXT NOT NULL, codigo TEXT UNIQUE, centavos INTEGER NOT NULL, stock INTEGER NOT NULL, foto TEXT)")
            db.execSQL("INSERT INTO productos VALUES(81, 'Producto previo', 'ANA-101', 2450, 3, 'content://foto/previa')")
            db.execSQL("INSERT INTO productos VALUES(82, 'Café de prueba', '750000001', 8950, 12, NULL)")
            db.version = 1
        }
        Almacen(context, archivo).use { db ->
            assertTrue(db.configurado())
            val productos = db.productos()
            assertEquals(21, productos.size)
            assertEquals(Producto(81, "Producto previo", "ANA-101", 2450, 3, "content://foto/previa"),
                productos.single { it.codigo == "ANA-101" })
            assertTrue(productos.any { it.id == 82L && it.codigo == "750000001" })
            db.guardar(productos.single { it.codigo == "ANA-102" }.copy(stock = 2))
            db.eliminar(productos.single { it.codigo == "ANA-103" }.id)
        }
        Almacen(context, archivo).use { db ->
            assertEquals(2, db.productos().single { it.codigo == "ANA-102" }.stock)
            assertFalse(db.productos().any { it.codigo == "ANA-103" })
        }
    }
}
