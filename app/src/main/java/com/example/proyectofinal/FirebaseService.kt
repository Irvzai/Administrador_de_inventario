package com.example.proyectofinal

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore

class FirebaseService(context: Context) {
    private var firestore: FirebaseFirestore? = null

    init {
        try {
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                firestore = FirebaseFirestore.getInstance()
            }
        } catch (e: Exception) {
            Log.w("FirebaseService", "Firebase not initialized or google-services.json missing: ${e.message}")
        }
    }

    fun guardarProducto(p: Producto, onComplete: (Boolean) -> Unit = {}) {
        val db = firestore ?: run { onComplete(false); return }
        val data = hashMapOf(
            "id" to p.id,
            "nombre" to p.nombre,
            "codigo" to p.codigo,
            "centavos" to p.centavos,
            "stock" to p.stock,
            "foto" to p.foto
        )
        db.collection("productos")
            .document(p.id.toString())
            .set(data)
            .addOnSuccessListener { onComplete(true) }
            .addOnFailureListener { e ->
                Log.e("FirebaseService", "Error guardando en Firestore", e)
                onComplete(false)
            }
    }

    fun eliminarProducto(id: Long, onComplete: (Boolean) -> Unit = {}) {
        val db = firestore ?: run { onComplete(false); return }
        db.collection("productos")
            .document(id.toString())
            .delete()
            .addOnSuccessListener { onComplete(true) }
            .addOnFailureListener { e ->
                Log.e("FirebaseService", "Error eliminando de Firestore", e)
                onComplete(false)
            }
    }
}
