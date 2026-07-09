package it.unipi.a.rossini6.geopages.data.mapper

import it.unipi.a.rossini6.geopages.data.local.entity.FavoriteEntity
import it.unipi.a.rossini6.geopages.data.local.SyncStatus
import it.unipi.a.rossini6.geopages.domain.model.Favorite

/**
 * Converte un preferito Room nel modello di dominio.
 *
 * `isDeleted` e `syncStatus` non attraversano il confine verso il dominio perché descrivono
 * come sincronizzare il record, non il concetto applicativo di preferito. Il dominio vede
 * solo relazioni utente-pagina attive; le rimozioni pendenti restano responsabilità del
 * repository offline-first.
 *
 * @receiver entity letta dalla cache locale Room
 * @return preferito applicativo pronto per use case e UI
 * @sideEffects nessuno
 * @threadSafety pura; non legge né modifica stato condiviso
 */
fun FavoriteEntity.toDomain(): Favorite =
    Favorite(
        id = id,
        userId = userId,
        pageId = pageId,
        createdAt = createdAt,
    )

/**
 * Converte un preferito di dominio in entity Room.
 *
 * I parametri operativi sono espliciti perché upload e cancellazione logica usano lo stesso
 * modello di dominio ma devono produrre stati locali diversi.
 *
 * @receiver preferito applicativo da salvare nella cache locale
 * @param syncStatus stato operativo da salvare insieme all'entity locale
 * @param isDeleted `true` quando l'entity deve rappresentare una rimozione locale da
 * sincronizzare con Supabase
 * @return entity persistibile in Room
 * @sideEffects nessuno
 * @threadSafety pura; non legge né modifica stato condiviso
 */
fun Favorite.toEntity(
    syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
    isDeleted: Boolean = false,
): FavoriteEntity =
    FavoriteEntity(
        id = id,
        userId = userId,
        pageId = pageId,
        createdAt = createdAt,
        isDeleted = isDeleted,
        syncStatus = syncStatus.name,
    )
