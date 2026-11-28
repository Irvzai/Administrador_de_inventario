package com.example.proyectofinal

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.platform.app.InstrumentationRegistry
import org.hamcrest.Matchers.not
import org.junit.Assume.assumeNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InventarioTest {
    @Test fun recorridoDeInventario() {
        val args = InstrumentationRegistry.getArguments()
        val claveAdmin = args.getString("claveAdmin")
        val claveEmpleado = args.getString("claveEmpleado")
        assumeNotNull(claveAdmin, claveEmpleado)
        val codigo = System.currentTimeMillis().toString()
        fun campo(id: Int, valor: String) {
            onView(withId(id)).perform(scrollTo(), replaceText(valor), closeSoftKeyboard())
        }
        fun pulsar(id: Int) { onView(withId(id)).perform(click()) }
        fun esperar(id: Int) {
            repeat(100) {
                try { onView(withId(id)).check(matches(isDisplayed())); return }
                catch (_: androidx.test.espresso.NoMatchingViewException) { Thread.sleep(150) }
            }
            onView(withId(id)).check(matches(isDisplayed()))
        }
        ActivityScenario.launch(MainActivity::class.java).use { escenario ->
            val db = Almacen(InstrumentationRegistry.getInstrumentation().targetContext)
            val inicial = db.use { !it.configurado() }
            campo(R.id.etUsuario, if (inicial) claveAdmin!! else "admin")
            campo(R.id.etPassword, if (inicial) claveEmpleado!! else claveAdmin!!)
            pulsar(R.id.btnLogin)
            esperar(R.id.fabAgregar)
            pulsar(R.id.fabAgregar)
            campo(R.id.etNombre, "Producto de prueba")
            campo(R.id.etCodigo, codigo)
            campo(R.id.etPrecio, "42.50")
            campo(R.id.etStock, "8")
            pulsar(R.id.btnGuardar)
            onView(withId(R.id.etBuscar)).perform(replaceText(codigo), closeSoftKeyboard())
            onView(withText("Producto de prueba")).check(matches(isDisplayed()))
            pulsar(R.id.btnEditar)
            campo(R.id.etNombre, "Producto editado")
            pulsar(R.id.btnGuardar)
            pulsar(R.id.btnCerrarSesion)
            campo(R.id.etUsuario, "empleado")
            campo(R.id.etPassword, claveEmpleado!!)
            pulsar(R.id.btnLogin)
            esperar(R.id.btnCerrarSesion)
            escenario.recreate()
            onView(withId(R.id.etBuscar)).perform(replaceText(codigo), closeSoftKeyboard())
            onView(withText("Producto editado")).check(matches(isDisplayed()))
            onView(withId(R.id.fabAgregar)).check(matches(not(isDisplayed())))
            onView(withId(R.id.layoutAccionesAdmin)).check(matches(not(isDisplayed())))
            pulsar(R.id.btnCerrarSesion)
            campo(R.id.etUsuario, "admin")
            campo(R.id.etPassword, claveAdmin!!)
            pulsar(R.id.btnLogin)
            esperar(R.id.btnCerrarSesion)
            onView(withId(R.id.etBuscar)).perform(replaceText(codigo), closeSoftKeyboard())
            pulsar(R.id.btnEliminar)
            onView(withText("Eliminar")).perform(click())
            onView(withId(R.id.vacioTitulo)).check(matches(isDisplayed()))
        }
    }
}
