package it.unipi.a.rossini6.geopages.core.utils

import java.util.UUID
/**
 * Oggetto singleton che fornisce utility piccole e riusabili senza dipendenze Android complesse.
 */
object IdGenerator {
    fun generateId(): String = UUID.randomUUID().toString()
}
