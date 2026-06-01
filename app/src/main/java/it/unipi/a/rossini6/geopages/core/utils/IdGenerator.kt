package it.unipi.a.rossini6.geopages.core.utils

import java.util.UUID

object IdGenerator {
    fun generateId(): String = UUID.randomUUID().toString()
}
