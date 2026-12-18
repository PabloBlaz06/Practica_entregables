package es.dam.psp.ut2.practicas

import kotlin.random.Random

/**
 * Práctica 1 · Carrera de hilos. Código de partida: completa los TODO (sus letras son las de
 * los apartados del enunciado).
 *
 * Apuntes UT-2, apartados 2 (crear, esperar e interrumpir), 3 (estados) y 6.1 (synchronized).
 * Ejecutar: ▶ junto a `main`. Mientras falten los TODO, lanza NotImplementedError.
 *
 * Cada corredor es un hilo que avanza entre 1 y 10 metros cada 100-300 ms hasta llegar a 100 m.
 * La Meta registra el orden de llegada. Cuando han llegado 3 corredores (podio), el juez
 * interrumpe a los demás, que deben retirarse indicando cuántos metros llevaban.
 */

const val DISTANCIA = 100
const val PODIO = 3

class Meta {
    private val llegadas = mutableListOf<String>()

    /**
     * TODO a: registra la llegada de [nombre] y devuelve su puesto (1, 2, 3...).
     * Varios hilos llaman a este método a la vez: protégelo.
     */
    fun llegar(nombre: String): Int = synchronized(this) {
        llegadas.add(nombre)
        llegadas.size
    }

    /** Número de corredores que han llegado. También debe estar protegido. */
    fun llegados(): Int = synchronized(this) {
        llegadas.size
    }

    /** Copia de la lista de llegadas, hecha dentro del cerrojo para que nadie la cambie a la vez. */
    fun clasificacion(): List<String> = synchronized(this) { llegadas.toList() }
}

class Corredor(nombre: String, private val meta: Meta) : Thread(nombre) {
    @Volatile
    var metros = 0
        private set                 // solo el propio corredor cambia sus metros; el juez los lee

    override fun run() {
        try {
            while (metros < DISTANCIA && !isInterrupted) {
                sleep(Random.nextLong(100, 301))
                metros = minOf(DISTANCIA, metros + Random.nextInt(1, 11))
            }
            if (metros >= DISTANCIA) {
                val puesto = meta.llegar(name)
                println("$name llega a meta en el puesto $puesto")
            } else {
                println("$name se retira en $metros m")
            }
        } catch (_: InterruptedException) {
            println("$name se retira en $metros m")
        }
    }
}

fun main() {
    val meta = Meta()
    val corredores = listOf("Ana", "Bruno", "Carla", "David", "Elena", "Fran").map { Corredor(it, meta) }

    corredores.forEach { it.start() }

    while (meta.llegados() < PODIO) {
        Thread.sleep(500)
        val resumen = corredores.joinToString(" | ") { "${it.name}: ${it.metros}m (${it.state})" }
        println(resumen)
    }
    corredores.filter { it.isAlive }.forEach { it.interrupt() }

    corredores.forEach { it.join() }
    println("\nClasificación final:")
    meta.clasificacion().forEachIndexed { indice, nombre ->
        println("${indice + 1}.º $nombre")
    }
}
