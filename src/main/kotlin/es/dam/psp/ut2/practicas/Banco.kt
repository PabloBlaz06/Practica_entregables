package es.dam.psp.ut2.practicas

import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.thread
import kotlin.random.Random
import kotlin.time.measureTime

/**
 * Práctica 2 · Banco concurrente. Código de partida: sigue los TODO (letras del enunciado).
 *
 * Apuntes UT-2, apartados 5 (condición de carrera), 6.1 (synchronized y ReentrantLock) y
 * 6.2 (interbloqueo y volcado de hilos).
 * Ejecutar: ▶ junto a `main`. Muestra el total inicial, el final y el tiempo. Si haces una
 * función por versión, elige cuál usar con un argumento del programa
 * (Run > Edit Configurations > Program arguments) y léelo en `main(args: Array<String>)`.
 *
 * 10 cuentas con 1000 € cada una. 8 hilos hacen transferencias aleatorias entre ellas.
 * El dinero total (10 000 €) debe mantenerse siempre: las transferencias solo lo mueven.
 * Sigue los apartados del enunciado: este código tiene un defecto de concurrencia a propósito.
 */

class Cuenta(val id: Int, var saldo: Long) {
    val lock = ReentrantLock()
}

class Banco(nCuentas: Int, saldoInicial: Long) {
    val cuentas = List(nCuentas) { Cuenta(it, saldoInicial) }

    private fun moverSaldo(origen: Cuenta, destino: Cuenta, cantidad: Long) {
        if (origen.saldo >= cantidad) {
            origen.saldo -= cantidad
            destino.saldo += cantidad
        }
    }

    /** Apartado a: sin protección (presenta condición de carrera). */
    fun transferirSinProteger(origen: Cuenta, destino: Cuenta, cantidad: Long) {
        moverSaldo(origen, destino, cantidad)
    }

    /** Apartado b: bloquea primero origen y luego destino (puede producir interbloqueo). */
    fun transferirConInterbloqueo(origen: Cuenta, destino: Cuenta, cantidad: Long) {
        synchronized(origen) {
            synchronized(destino) {
                moverSaldo(origen, destino, cantidad)
            }
        }
    }

    /** Apartado c: bloquea siempre primero la cuenta de menor id para romper el ciclo. */
    fun transferirOrdenFijo(origen: Cuenta, destino: Cuenta, cantidad: Long) {
        val primero = if (origen.id < destino.id) origen else destino
        val segundo = if (origen.id < destino.id) destino else origen
        synchronized(primero) {
            synchronized(segundo) {
                moverSaldo(origen, destino, cantidad)
            }
        }
    }

    /** Apartado d: lock() en origen y tryLock() en destino; si falla, suelta y reintenta. */
    fun transferirTryLock(origen: Cuenta, destino: Cuenta, cantidad: Long) {
        while (true) {
            origen.lock.lock()
            try {
                if (destino.lock.tryLock()) {
                    try {
                        moverSaldo(origen, destino, cantidad)
                        return
                    } finally {
                        destino.lock.unlock()
                    }
                }
            } finally {
                origen.lock.unlock()
            }
            Thread.onSpinWait()
        }
    }

    fun total(): Long = cuentas.sumOf { it.saldo }
}

const val HILOS_BANCO = 8
const val OPERACIONES = 200_000

private fun ejecutarPrueba(nombre: String, transferir: (Banco, Cuenta, Cuenta, Long) -> Unit) {
    val banco = Banco(10, 1000)
    println("=== $nombre ===")
    println("Total inicial: ${banco.total()} €")

    val tiempo = measureTime {
        List(HILOS_BANCO) {
            thread(name = "banco-$it") {
                repeat(OPERACIONES) {
                    val o = banco.cuentas.random()
                    var d = banco.cuentas.random()
                    while (d === o) d = banco.cuentas.random()   // origen y destino distintos
                    transferir(banco, o, d, Random.nextLong(1, 50))
                }
            }
        }.forEach { it.join() }
    }

    println("Total final:   ${banco.total()} €   (tiempo: $tiempo)\n")
}

fun main(args: Array<String>) {
    when (args.firstOrNull()?.lowercase()) {
        "a", "sin-proteger" ->
            ejecutarPrueba("Apartado a - Sin proteger") { b, o, d, c -> b.transferirSinProteger(o, d, c) }
        "b", "interbloqueo", "deadlock" ->
            ejecutarPrueba("Apartado b - Con interbloqueo") { b, o, d, c -> b.transferirConInterbloqueo(o, d, c) }
        "c", "orden", "orden-fijo" ->
            ejecutarPrueba("Apartado c - Orden fijo por id") { b, o, d, c -> b.transferirOrdenFijo(o, d, c) }
        "d", "trylock" ->
            ejecutarPrueba("Apartado d - ReentrantLock con tryLock") { b, o, d, c -> b.transferirTryLock(o, d, c) }
        else -> {
            ejecutarPrueba("Apartado a - Sin proteger") { b, o, d, c -> b.transferirSinProteger(o, d, c) }
            ejecutarPrueba("Apartado c - Orden fijo por id") { b, o, d, c -> b.transferirOrdenFijo(o, d, c) }
            ejecutarPrueba("Apartado d - ReentrantLock con tryLock") { b, o, d, c -> b.transferirTryLock(o, d, c) }
        }
    }
}
