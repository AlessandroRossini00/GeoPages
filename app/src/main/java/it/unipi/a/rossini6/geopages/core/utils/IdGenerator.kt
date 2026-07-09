package it.unipi.a.rossini6.geopages.core.utils

import java.util.UUID

/**
 * Generatore centralizzato di identificativi applicativi.
 *
 * Gli id sono stringhe UUID per restare compatibili con sincronizzazione remota
 * e merge offline-first senza dipendere da autoincrementi locali.
 */
object IdGenerator {
    /**
     * Genera un nuovo id univoco.
     *
     * @return UUID in formato stringa.
     */
    fun generateId(): String = UUID.randomUUID().toString()
}
