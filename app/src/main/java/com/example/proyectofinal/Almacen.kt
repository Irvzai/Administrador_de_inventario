package com.example.proyectofinal

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class Producto(val id: Long, val nombre: String, val codigo: String, val centavos: Long, val stock: Int, val foto: String?)

class Almacen(private val context: Context, archivo: String = "anaquel.db") : SQLiteOpenHelper(context, archivo, null, 2) {
    private val firebaseService = FirebaseService(context)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE cuentas(usuario TEXT PRIMARY KEY, sal BLOB NOT NULL, clave BLOB NOT NULL)")
        db.execSQL("CREATE TABLE productos(id INTEGER PRIMARY KEY, nombre TEXT NOT NULL, codigo TEXT UNIQUE, centavos INTEGER NOT NULL CHECK(centavos>=0), stock INTEGER NOT NULL CHECK(stock>=0), foto TEXT)")
        cargarCatalogo(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) cargarCatalogo(db)
    }

    private fun cargarCatalogo(db: SQLiteDatabase) {
        val insertar = """
            INSERT INTO productos (codigo, nombre, centavos, stock, foto)
            SELECT ?, ?, ?, ?, ? WHERE NOT EXISTS (SELECT 1 FROM productos WHERE codigo = ?)
        """.trimIndent()
        db.compileStatement(insertar).use { sentencia ->
            for (articulo in catalogoInicial) {
                sentencia.bindString(1, articulo.codigo)
                sentencia.bindString(2, articulo.nombre)
                sentencia.bindLong(3, articulo.centavos)
                sentencia.bindLong(4, articulo.stock)
                sentencia.bindString(5, "file:///android_asset/catalogo/${articulo.codigo}.jpg")
                sentencia.bindString(6, articulo.codigo)
                sentencia.executeInsert()
            }
        }
    }

    fun configurado() = readableDatabase.rawQuery("SELECT 1 FROM cuentas LIMIT 1", null).use { it.moveToFirst() }

    private fun derivar(password: String, sal: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), sal, 210000, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun configurar(admin: String, empleado: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for ((usuario, password) in listOf("admin" to admin, "empleado" to empleado)) {
                val sal = ByteArray(16).also { SecureRandom().nextBytes(it) }
                db.execSQL("INSERT INTO cuentas VALUES(?,?,?)", arrayOf(usuario, sal, derivar(password, sal)))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun autenticar(usuario: String, password: String): Boolean =
        readableDatabase.rawQuery("SELECT sal, clave FROM cuentas WHERE usuario=?", arrayOf(usuario)).use {
            it.moveToFirst() && MessageDigest.isEqual(it.getBlob(1), derivar(password, it.getBlob(0)))
        }

    fun actualizarPasswordEmpleado(nuevaClave: String) {
        val db = writableDatabase
        val sal = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val claveDerivada = derivar(nuevaClave, sal)
        db.update("cuentas", ContentValues().apply {
            put("sal", sal)
            put("clave", claveDerivada)
        }, "usuario=?", arrayOf("empleado"))
    }

    fun productos(): List<Producto> = readableDatabase.rawQuery(
        "SELECT id,nombre,codigo,centavos,stock,foto FROM productos ORDER BY nombre COLLATE NOCASE,id", null
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) add(Producto(cursor.getLong(0), cursor.getString(1),
                cursor.getString(2).orEmpty(), cursor.getLong(3), cursor.getInt(4), cursor.getString(5)))
        }
    }

    fun guardar(p: Producto) {
        val values = ContentValues().apply {
            put("nombre", p.nombre)
            put("codigo", p.codigo.ifBlank { null })
            put("centavos", p.centavos)
            put("stock", p.stock)
            put("foto", p.foto)
        }
        val idReal = if (p.id == 0L) {
            writableDatabase.insertOrThrow("productos", null, values)
        } else {
            writableDatabase.update("productos", values, "id=?", arrayOf(p.id.toString()))
            p.id
        }
        firebaseService.guardarProducto(p.copy(id = idReal))
    }

    fun eliminar(id: Long) {
        writableDatabase.delete("productos", "id=?", arrayOf(id.toString()))
        firebaseService.eliminarProducto(id)
    }

    fun actualizarStock(id: Long, nuevoStock: Int, foto: String?, nombre: String, codigo: String, centavos: Long) {
        val values = ContentValues().apply {
            put("nombre", nombre)
            put("codigo", codigo.ifBlank { null })
            put("centavos", centavos)
            put("stock", nuevoStock)
            put("foto", foto)
        }
        writableDatabase.update("productos", values, "id=?", arrayOf(id.toString()))
        firebaseService.guardarProducto(Producto(id, nombre, codigo, centavos, nuevoStock, foto))
    }
}
