package it.unipi.a.rossini6.geopages.data.mapper

import it.unipi.a.rossini6.geopages.data.remote.dto.CommentDto
import it.unipi.a.rossini6.geopages.data.remote.dto.DiaryDto
import it.unipi.a.rossini6.geopages.data.remote.dto.DiaryPageDto
import it.unipi.a.rossini6.geopages.data.remote.dto.FavoriteDto
import it.unipi.a.rossini6.geopages.data.remote.dto.UserProfileDto
import it.unipi.a.rossini6.geopages.domain.model.Comment
import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import it.unipi.a.rossini6.geopages.domain.model.Favorite
import it.unipi.a.rossini6.geopages.domain.model.UserProfile

/**
 * Converte un profilo remoto nel modello di dominio.
 *
 * Il DTO rappresenta il contratto Supabase, inclusi serializzazione e nomi delle colonne.
 * Il dominio riceve solo il profilo applicativo, così resta indipendente dal client remoto
 * e dallo schema PostgREST.
 *
 * @receiver DTO decodificato dalla tabella remota `profiles`
 * @return profilo applicativo pronto per use case e UI
 * @sideEffects nessuno
 * @threadSafety pura; non legge né modifica stato condiviso
 */
fun UserProfileDto.toDomain(): UserProfile =
    UserProfile(
        id = id,
        username = username,
        fullName = fullName,
        birthDate = birthDate,
        avatarUri = avatarUri,
        createdAt = createdAt,
    )

/**
 * Converte un profilo di dominio nel DTO remoto.
 *
 * Centralizzare questa conversione evita che i repository conoscano direttamente lo schema
 * della tabella remota dei profili. Le regole su unicità username e ownership restano fuori
 * dal mapper, nei repository e nelle policy Supabase.
 *
 * @receiver profilo applicativo da inviare a Supabase
 * @return DTO serializzabile dal client Supabase
 * @sideEffects nessuno
 * @threadSafety pura; non legge né modifica stato condiviso
 */
fun UserProfile.toDto(): UserProfileDto =
    UserProfileDto(
        id = id,
        username = username,
        fullName = fullName,
        birthDate = birthDate,
        avatarUri = avatarUri,
        createdAt = createdAt,
    )

/**
 * Converte un diario remoto nel modello di dominio.
 *
 * Il mapper mantiene il dominio libero dai dettagli dello schema remoto, inclusi nomi
 * delle colonne e formato usato dal client Supabase. Eventuali controlli sulla distanza
 * o sulla duplicazione geografica restano nei use case e nei repository.
 *
 * @receiver DTO decodificato dalla tabella remota `diaries`
 * @return diario applicativo pronto per use case e UI
 * @sideEffects nessuno
 * @threadSafety pura; non legge né modifica stato condiviso
 */
fun DiaryDto.toDomain(): Diary =
    Diary(
        id = id,
        createdBy = createdBy,
        coverImageUri = coverImageUri,
        latitude = latitude,
        longitude = longitude,
        address = address,
        createdAt = createdAt,
    )

/**
 * Converte un diario di dominio nel DTO remoto.
 *
 * La conversione è esplicita perché i repository possono aggiornare URI locali in URL
 * remoti prima dell'upsert, senza cambiare il modello di dominio. Questo mapper assume che
 * la cover sia già stata normalizzata dal layer storage quando il DTO viene inviato al remoto.
 *
 * @receiver diario applicativo da inviare a Supabase
 * @return DTO serializzabile dal client Supabase
 * @sideEffects nessuno
 * @threadSafety pura; non legge né modifica stato condiviso
 */
fun Diary.toDto(): DiaryDto =
    DiaryDto(
        id = id,
        createdBy = createdBy,
        coverImageUri = coverImageUri,
        latitude = latitude,
        longitude = longitude,
        address = address,
        createdAt = createdAt,
    )

/**
 * Converte una pagina remota nel modello di dominio.
 *
 * La pagina può contenere riferimenti media già remoti; il dominio li tratta come URI
 * opachi e lascia ai servizi media la responsabilità di caricarli o scaricarli.
 *
 * @receiver DTO decodificato dalla tabella remota `diary_pages`
 * @return pagina applicativa pronta per use case e UI
 * @sideEffects nessuno
 * @threadSafety pura; non legge né modifica stato condiviso
 */
fun DiaryPageDto.toDomain(): DiaryPage =
    DiaryPage(
        id = id,
        diaryId = diaryId,
        authorId = authorId,
        pageDate = pageDate,
        text = text,
        imageUri = imageUri,
        audioUri = audioUri,
        createdAt = createdAt,
    )

/**
 * Converte una pagina di dominio nel DTO remoto.
 *
 * Il mapper non decide se un URI sia locale o remoto: quella normalizzazione appartiene
 * ai repository e ai servizi storage prima della persistenza su Supabase.
 *
 * @receiver pagina applicativa da inviare a Supabase
 * @return DTO serializzabile dal client Supabase
 * @sideEffects nessuno
 * @threadSafety pura; non legge né modifica stato condiviso
 */
fun DiaryPage.toDto(): DiaryPageDto =
    DiaryPageDto(
        id = id,
        diaryId = diaryId,
        authorId = authorId,
        pageDate = pageDate,
        text = text,
        imageUri = imageUri,
        audioUri = audioUri,
        createdAt = createdAt,
    )

/**
 * Converte un commento remoto nel modello di dominio.
 *
 * I commenti non portano metadati di sincronizzazione nel dominio: quando arrivano dal
 * remoto sono già considerati stato confermato.
 *
 * @receiver DTO decodificato dalla tabella remota `comments`
 * @return commento applicativo pronto per use case e UI
 * @sideEffects nessuno
 * @threadSafety pura; non legge né modifica stato condiviso
 */
fun CommentDto.toDomain(): Comment =
    Comment(
        id = id,
        pageId = pageId,
        authorId = authorId,
        text = text,
        createdAt = createdAt,
    )

/**
 * Converte un commento di dominio nel DTO remoto.
 *
 * Il DTO resta confinato al layer data, così i use case non dipendono dal formato richiesto
 * dalla tabella remota dei commenti. Eventuali stati locali di retry vengono gestiti prima
 * di arrivare a questa conversione.
 *
 * @receiver commento applicativo da inviare a Supabase
 * @return DTO serializzabile dal client Supabase
 * @sideEffects nessuno
 * @threadSafety pura; non legge né modifica stato condiviso
 */
fun Comment.toDto(): CommentDto =
    CommentDto(
        id = id,
        pageId = pageId,
        authorId = authorId,
        text = text,
        createdAt = createdAt,
    )

/**
 * Converte un preferito remoto nel modello di dominio.
 *
 * Il remoto espone solo preferiti confermati; cancellazioni pendenti e soft delete sono
 * dettagli della cache locale e non entrano nel modello di dominio.
 *
 * @receiver DTO decodificato dalla tabella remota `favorites`
 * @return preferito applicativo pronto per use case e UI
 * @sideEffects nessuno
 * @threadSafety pura; non legge né modifica stato condiviso
 */
fun FavoriteDto.toDomain(): Favorite =
    Favorite(
        id = id,
        userId = userId,
        pageId = pageId,
        createdAt = createdAt,
    )

/**
 * Converte un preferito di dominio nel DTO remoto.
 *
 * Le operazioni remote sui preferiti lavorano sul record confermato; gli stati locali
 * `PENDING_UPLOAD` e `PENDING_DELETE` vengono gestiti prima di arrivare a questo mapper.
 *
 * @receiver preferito applicativo da inviare a Supabase
 * @return DTO serializzabile dal client Supabase
 * @sideEffects nessuno
 * @threadSafety pura; non legge né modifica stato condiviso
 */
fun Favorite.toDto(): FavoriteDto =
    FavoriteDto(
        id = id,
        userId = userId,
        pageId = pageId,
        createdAt = createdAt,
    )
