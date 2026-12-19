# GeoPages

GeoPages è un'app Android in cui i **luoghi reali hanno un diario pubblico**. Ogni diario è ancorato a una posizione GPS e ha una foto di copertina; chi si trova fisicamente vicino al luogo può aggiungere una pagina alla sua timeline (testo, foto, audio). Le pagine si possono commentare e salvare tra i preferiti.

L'app è **offline-first**: tutto viene salvato prima nel database locale (Room) e poi sincronizzato con il backend (Supabase) quando c'è rete.

---

## Indice

1. [Funzionalità](#funzionalità)
2. [Regole di dominio](#regole-di-dominio)
3. [Stack tecnologico](#stack-tecnologico)
4. [Configurazione e avvio](#configurazione-e-avvio)
5. [Architettura](#architettura)
6. [Struttura delle cartelle](#struttura-delle-cartelle)
7. [Navigazione e schermate](#navigazione-e-schermate)
8. [Dati: modello, database locale e remoto](#dati-modello-database-locale-e-remoto)
9. [Sincronizzazione offline-first](#sincronizzazione-offline-first)
10. [Autenticazione e profilo](#autenticazione-e-profilo)
11. [Media: foto e audio](#media-foto-e-audio)
12. [Backend Supabase](#backend-supabase)
13. [Permessi Android](#permessi-android)
14. [Test](#test)
15. [Punti di attenzione e possibili miglioramenti](#punti-di-attenzione-e-possibili-miglioramenti)

---

## Funzionalità

- **Mappa** (Google Maps) con i diari vicini alla posizione dell'utente, mostrati come marker circolari con la foto di copertina.
- **Creazione di un diario** dalla posizione corrente: si scatta la foto di copertina sul momento con la fotocamera interna (CameraX).
- **Dettaglio diario**: copertina, distanza dall'utente e timeline delle pagine.
- **Creazione di una pagina**: testo obbligatorio, foto opzionale scattata sul momento, registrazione audio opzionale.
- **Dettaglio pagina**: testo, immagine, riproduzione audio, commenti e pulsante preferito.
- **Preferiti**: elenco delle pagine salvate, disponibile anche offline.
- **Account**: registrazione/login con email e password o con Google (Credential Manager nativo), seguito dal completamento del profilo (username, nome, data di nascita, foto profilo).
- **Stato di sincronizzazione** visibile in UI (elementi in attesa, offline, refresh in corso).
- **Modalità solo locale**: se le chiavi Supabase non sono configurate l'app funziona comunque, senza backend.

## Regole di dominio

Le costanti sono in `core/constants/AppConstants.kt`.

| Regola | Valore | Dove |
|---|---|---|
| Distanza minima tra due diari | 80 m (`DIARY_CREATION_RADIUS_METERS`) | `CanCreateDiaryHereUseCase` |
| Distanza massima dal diario per scrivere una pagina | 50 m (`PAGE_WRITE_RADIUS_METERS`) | `CanWritePageHereUseCase` |
| Raggio di ricerca dei diari sulla mappa | 1000 m (`DIARY_SEARCH_RADIUS_METERS`) | `GetNearbyDiariesUseCase` |
| Una pagina al giorno per utente e diario | data `yyyy-MM-dd` | `HasUserWrittenTodayUseCase` + vincolo `unique (diary_id, author_id, page_date)` su Supabase |
| La copertina del diario è obbligatoria | | `CreateDiaryUseCase` |
| Il testo della pagina è obbligatorio | | `AddDiaryPageUseCase` |
| I commenti vuoti vengono scartati | | `AddCommentUseCase` |
| Refresh remoto dei diari solo dopo uno spostamento di almeno 100 m | `MIN_REFRESH_DISTANCE_METERS` | `MapViewModel` |

Validazione del profilo (`ValidateUserProfileUseCase`):

- **username**: minuscolo, 3–20 caratteri, solo `a-z`, `0-9`, `_`, unico;
- **nome completo**: 2–60 caratteri;
- **data di nascita**: formato ISO `yyyy-MM-dd`, non nel futuro;
- **avatar**: obbligatorio.

Un profilo è "completo" (`UserProfile.isComplete`) solo quando tutti questi campi sono presenti.

## Stack tecnologico

| Ambito | Tecnologia |
|---|---|
| Linguaggio | Kotlin 2.0.21, Java 11 (con core library desugaring) |
| Build | Gradle 8.11.1 (wrapper), AGP 8.9.3, version catalog in `gradle/libs.versions.toml` |
| SDK | `minSdk 24`, `targetSdk 36`, `compileSdk 36` |
| UI | Fragment + XML con ViewBinding; Jetpack Compose (Material 3) per Preferiti e sezione commenti |
| Navigazione | Navigation Component (`res/navigation/mobile_navigation.xml`) |
| Stato | ViewModel, LiveData, Kotlin Coroutines/Flow |
| Database locale | Room 2.6.1 (KSP) |
| Lavoro in background | WorkManager 2.10 |
| Mappe e posizione | Google Maps SDK (`play-services-maps`), `LocationManager` Android |
| Fotocamera | CameraX 1.4.2 |
| Backend | Supabase (`supabase-kt` 3.0.3: Auth, PostgREST, Storage) con client Ktor Android |
| Login Google | AndroidX Credential Manager + `googleid` |
| Serializzazione | kotlinx.serialization |
| Segreti | Secrets Gradle Plugin (`local.properties`) |
| Dependency injection | manuale (nessun framework), vedi `di/` |

## Configurazione e avvio

### Requisiti

- Android Studio recente con Android SDK 36.
- JDK 11 o superiore.
- Un dispositivo o emulatore con Google Play Services (per mappe e login Google) e fotocamera.

### Chiavi e segreti

Le chiavi vengono lette dal **Secrets Gradle Plugin** ed esposte come `BuildConfig` e come placeholder nel Manifest.

- `local.defaults.properties` (versionato) contiene i valori di default `DEFAULT_...`.
- `local.properties` (ignorato da git) contiene i valori reali.

Aggiungi a `local.properties`:

```properties
MAPS_API_KEY=<chiave Google Maps SDK for Android>
SUPABASE_URL="https://<progetto>.supabase.co"
SUPABASE_ANON_KEY="<anon key del progetto Supabase>"
GOOGLE_WEB_CLIENT_ID="<OAuth Web Client ID usato da Supabase per Google>"
```

Se `SUPABASE_URL` o `SUPABASE_ANON_KEY` mancano o sono ancora `DEFAULT_...`, `SupabaseClientProvider.isConfigured()` restituisce `false` e l'app parte in **modalità solo locale** (repository Room, nessuna sync).

> Non versionare mai `local.properties`: contiene chiavi reali.

### Build ed esecuzione

```bash
./gradlew assembleDebug        # genera l'APK di debug
./gradlew installDebug         # installa sul dispositivo collegato
./gradlew test                 # unit test
./gradlew connectedAndroidTest # test strumentali
```

Oppure apri la cartella in Android Studio ed esegui la configurazione `app`.

### Preparare Supabase

1. Crea un progetto Supabase.
2. Esegui nel SQL editor lo schema in `app/src/main/java/.../data/remote/supabase/DB` (tabelle, indici, bucket di Storage).
3. Esegui le policy in `.../data/remote/supabase/RLS`.
4. In *Authentication*, abilita Email e Google; aggiungi `it.unipi.a.rossini6.geopages://auth-callback` tra i Redirect URL.
5. Configura il Client ID Google (Web) anche lato Supabase.

> Nei file `DB` e `RLS` le intestazioni di sezione usano `//`, che **non è un commento valido in SQL**. Prima di eseguirli sostituiscile con `--` oppure rimuovile.

## Architettura

L'app segue una **Clean Architecture a tre livelli** con DI manuale:

```
UI (Fragment / Compose)  →  ViewModel  →  Use case (domain)  →  Repository (interfacce domain)
                                                                   │
                                          ┌────────────────────────┴─────────────────────┐
                                          │ data: OfflineFirstDiaryRepository              │
                                          │   ├── LocalDiaryRepository  (Room)  ← fonte UI │
                                          │   └── RemoteDiaryRepository (Supabase)         │
                                          └────────────────────────────────────────────────┘
                                                         ▲
                                     SyncWorker (WorkManager) → PendingSyncManager
```

- **`domain/`**: modelli puri (`Diary`, `DiaryPage`, `Comment`, `Favorite`, `UserProfile`, `SyncStatus`), interfacce dei repository e use case con le regole di business. Non dipende da Android, Room o Supabase.
- **`data/`**: implementazioni dei repository, Entity e DAO Room, DTO e servizi Supabase, mapper tra i livelli, sync.
- **`ui/`**: un package per schermata, ognuno con `Fragment`, `ViewModel`, `UiState` e modelli UI. Gli eventi one-shot passano da `UiEvent`, i testi da `UiText`.
- **`core/`**: servizi di piattaforma (posizione, rete, media, credenziali Google, date, id).
- **`di/`**: grafo delle dipendenze costruito a mano.
- **`workers/`**: job di WorkManager.

### Dependency injection

`GeoPagesApplication` crea in modo lazy un `AppModule`, che compone quattro provider:

| Provider | Responsabilità |
|---|---|
| `ServiceProvider` | Room, client Supabase (opzionale), posizione, rete, credenziali Google, audio, immagini |
| `RepositoryProvider` | sceglie tra repository solo locali e repository remoti + offline-first, in base alla configurazione Supabase |
| `UseCaseProvider` | crea i use case a partire dalle interfacce repository |
| `SyncProvider` | pianifica i lavori WorkManager e verifica la sessione prima della sync |

I ViewModel si ottengono tramite factory che leggono le dipendenze da `appModule`. I worker le recuperano tramite `WorkerDependencyProvider`.

## Struttura delle cartelle

```
app/src/main/java/it/unipi/a/rossini6/geopages/
├── GeoPagesApplication.kt      # crea AppModule e pianifica la sync periodica
├── MainActivity.kt             # NavHost, bottom bar custom, loader globale, deep link OAuth
├── core/
│   ├── auth/                   # GoogleCredentialService (Credential Manager)
│   ├── constants/              # AppConstants (raggi in metri)
│   ├── location/               # LocationService, DistanceCalculator, UserLocation, LocationResult
│   ├── media/                  # AudioRecorder, AudioPlayer, ImageManager
│   ├── network/                # NetworkMonitor (connettività validata)
│   └── utils/                  # DateUtils, IdGenerator (UUID)
├── data/
│   ├── local/                  # AppDatabase, dao/, entity/, cache/CurrentUserStore, SyncStatus
│   ├── mapper/                 # Entity ↔ domain ↔ DTO
│   ├── remote/dto/             # DTO serializzabili per Supabase
│   ├── remote/supabase/        # servizi Auth, PostgREST, Storage + file DB e RLS (SQL)
│   ├── repository/             # Local*, Remote*, OfflineFirstDiaryRepository
│   └── sync/                   # PendingSyncManager
├── di/                         # AppModule e provider
├── domain/
│   ├── model/
│   ├── repository/             # interfacce
│   └── usecase/                # auth, diary, page, comment, favorite, sync
├── ui/
│   ├── auth/                   # AuthGate, Login, Register, CompleteProfile
│   ├── camera/                 # CameraCaptureFragment (CameraX riusabile)
│   ├── common/                 # GlobalLoadingHost, UiEvent, UiText, SyncStatusUiModel
│   ├── createpage/
│   ├── diarydetail/
│   ├── favorites/              # host Fragment + schermata Compose
│   ├── map/
│   └── pagedetail/             # layout XML + commenti in Compose
└── workers/                    # SyncWorker, WorkerDependencyProvider
```

Le risorse sono in `app/src/main/res/` (layout XML, drawable, temi chiaro/scuro in `values` e `values-night`, navigation graph, menu della bottom bar).

## Navigazione e schermate

La destinazione iniziale è `navigation_auth_gate`. `MainActivity` ospita una **bottom bar custom** (non `BottomNavigationView`) con due tab: **Mappa** e **Preferiti**. Nelle altre schermate la bottom bar è nascosta.

| Destinazione | Classe | Ruolo |
|---|---|---|
| `navigation_auth_gate` | `AuthGateFragment` | decide se andare a login, completamento profilo o mappa |
| `navigation_auth` | `LoginFragment` | login email/password e Google |
| `navigation_register` | `RegisterFragment` | registrazione email/password |
| `navigation_complete_profile` | `CompleteProfileFragment` | username, nome, data di nascita, foto profilo |
| `navigation_camera_capture` | `CameraCaptureFragment` | fotocamera interna riusata per avatar, copertina e foto pagina; restituisce l'URI tramite `SavedStateHandle` |
| `navigation_map` | `MapFragment` | mappa, marker dei diari, creazione diario |
| `navigation_diary_detail` | `DiaryDetailFragment` | copertina, distanza, timeline delle pagine (RecyclerView) |
| `navigation_create_page` | `CreatePageFragment` | nuova pagina con testo, foto e audio |
| `navigation_page_detail` | `PageDetailFragment` | pagina, media, commenti (Compose), preferito |
| `navigation_favorites` | `FavoritesFragment` | lista Compose dei preferiti |

Altri dettagli della UI:

- **Loader globale** (`GlobalLoadingHost`, implementato da `MainActivity`): appare dopo 50 ms e resta visibile almeno 200 ms, per evitare sfarfallii.
- `MainActivity` è in `singleTask` e bloccata in verticale. Gestisce il deep link `it.unipi.a.rossini6.geopages://auth-callback` per il ritorno da OAuth.
- A ogni `onStart` dell'Activity viene accodata una sync one-shot.

### Flusso di creazione di un diario

1. L'utente tocca "crea diario" sulla mappa e `MapViewModel.onCreateDiaryClicked` verifica la regola degli 80 m.
2. La posizione viene **congelata** e si apre la fotocamera per la copertina.
3. Al ritorno, `createDiaryFromCover` ricontrolla la distanza (nel frattempo potrebbe essere comparso un diario vicino) e salva il diario.
4. Il campo `address` oggi viene salvato a `null`; sulla mappa il titolo di riserva è "Diario N".

## Dati: modello, database locale e remoto

### Modello di dominio

| Modello | Campi principali |
|---|---|
| `UserProfile` | `id`, `username`, `fullName`, `birthDate`, `avatarUri`, `createdAt` |
| `Diary` | `id`, `createdBy`, `coverImageUri`, `latitude`, `longitude`, `address`, `createdAt` |
| `DiaryPage` | `id`, `diaryId`, `authorId`, `pageDate` (`yyyy-MM-dd`), `text`, `imageUri`, `audioUri`, `createdAt` |
| `Comment` | `id`, `pageId`, `authorId`, `text`, `createdAt` |
| `Favorite` | `id`, `userId`, `pageId`, `createdAt` |

Gli id sono **UUID generati sul client** (`IdGenerator`), così i record creati offline hanno già il loro id definitivo. I timestamp sono in millisecondi (`bigint`).

### Room (`geopages.db`)

- `AppDatabase` è alla **versione 4**, con migrazioni `1→2`, `2→3` e `3→4`, e `exportSchema = false`.
- Tabelle: `user_profiles`, `diaries`, `diary_pages`, `comments`, `favorites`.
- Le Entity di diari, pagine, commenti e preferiti hanno una colonna `syncStatus` (`SYNCED`, `PENDING_UPLOAD`, `PENDING_DELETE`).
- I preferiti usano anche `isDeleted` (cancellazione logica) per poter rimuovere un preferito offline.
- Le chiavi esterne con `ON DELETE CASCADE` collegano pagine, commenti e preferiti.
- `CurrentUserStore` (SharedPreferences) ricorda l'id del profilo attivo sul dispositivo, anche offline.

> Quando modifichi una Entity, incrementa la `version` e aggiungi una `Migration` in `AppDatabase`: senza migrazione l'app va in crash all'aggiornamento.

## Sincronizzazione offline-first

Principio: **Room è l'unica fonte osservata dalla UI**. Supabase è la destinazione della sync e la sorgente dei refresh.

- **Scrittura**: `OfflineFirstDiaryRepository` salva prima in Room con stato `PENDING_UPLOAD`, poi tenta subito l'invio remoto. Se fallisce chiama `requestSync`, che pianifica un retry.
- **Lettura e refresh**: i `refresh*` scaricano da Supabase e uniscono i dati in Room come `SYNCED`, **senza sovrascrivere** i record locali ancora pendenti. Il refresh dei preferiti scarica anche le pagine e i diari collegati, così la lista funziona offline.
- **`PendingSyncManager`**: svuota le code in cinque gruppi indipendenti, nell'ordine diari, pagine, commenti, preferiti aggiunti, preferiti rimossi. Un errore in un gruppo non blocca gli altri; se qualcosa fallisce il worker lancia un errore e WorkManager ritenta.
- **`SyncWorker`** (WorkManager), pianificato da `SyncProvider`:
  - periodico ogni **15 minuti** (`geopages_pending_sync`, policy `KEEP`);
  - one-shot (`geopages_pending_sync_once`, policy `REPLACE`) con backoff esponenziale;
  - entrambi richiedono rete connessa (`NetworkType.CONNECTED`).
- Prima della sync viene verificata una sessione Supabase valida.
- `NetworkMonitor` considera online solo una rete **validata** da Android (esclude captive portal e reti senza Internet).
- `ObserveSyncStatusUseCase` unisce numero di elementi pendenti, stato della rete e refresh in corso in un unico `SyncStatus` per la UI.

## Autenticazione e profilo

- **Email/password**: Supabase Auth (`SupabaseAuthService.signIn` / `signUp`). Alla registrazione, se lo username è vuoto viene derivato dall'email.
- **Google**: il percorso principale è nativo. `GoogleCredentialService` ottiene un ID token tramite Credential Manager (`GOOGLE_WEB_CLIENT_ID`) e `SignInWithGoogleIdTokenUseCase` lo scambia con una sessione Supabase. Esiste anche un flusso OAuth via browser (`signInWithGoogle`) con ritorno sul deep link.
- Dopo il login, `RemoteAuthRepository` garantisce che esista una riga in `profiles`.
- **AuthGate**: senza sessione o utente porta al Login; con profilo incompleto porta a CompleteProfile; altrimenti alla Mappa.
- **Offline non equivale a logout**: `SupabaseAuthService` distingue la rete assente (la sessione resta) da una sessione rifiutata dal server (la sessione viene invalidata).
- `RemoteProfileRepository` scrive il profilo prima in locale e poi su Supabase, caricando l'avatar su Storage.

## Media: foto e audio

- **Foto**: scattate solo con `CameraCaptureFragment` (CameraX), mai dalla galleria, per garantire che siano scattate sul momento. `ImageManager` crea file privati esposti tramite `FileProvider` (`${applicationId}.fileprovider`) come URI `content://`.
- **Audio**: `AudioRecorder` (MediaRecorder, 44,1 kHz, 128 kbps, `.m4a`) e `AudioPlayer` (una riproduzione alla volta).
- **Upload**: `SupabaseStorageService` carica il file locale nel bucket e salva l'URL pubblico nel database remoto.
- **Download**: su un altro dispositivo l'URL remoto viene scaricato nella cache privata e convertito in URI locale per ImageView, marker e MediaPlayer.

Percorsi su Storage (la prima cartella è sempre l'id dell'utente, come richiesto dalle policy RLS):

| Bucket | Percorso |
|---|---|
| `avatars` | `{userId}/avatar.jpg` |
| `diary-covers` | `{userId}/{diaryId}/cover.jpg` |
| `page-images` | `{userId}/{pageId}/image.jpg` |
| `page-audio` | `{userId}/{pageId}/audio.m4a` |

## Backend Supabase

Schema (file `DB`):

- `profiles`, con `id` che fa riferimento a `auth.users`, e `username` unico;
- `diaries`, con `created_by` che fa riferimento a `profiles`;
- `diary_pages`, con vincolo `unique (diary_id, author_id, page_date)`;
- `comments`;
- `favorites`, con vincolo `unique (user_id, page_id)`;
- indici su chiavi esterne e `created_at`;
- quattro bucket pubblici: `avatars`, `diary-covers`, `page-images`, `page-audio`.

Policy RLS (file `RLS`):

| Tabella | Lettura | Scrittura |
|---|---|---|
| `profiles` | tutti | insert/update solo del proprio profilo |
| `diaries` | tutti | insert/update solo dal creatore |
| `diary_pages` | tutti | insert/update solo dall'autore |
| `comments` | tutti | insert/update/delete solo dall'autore |
| `favorites` | solo i propri | insert/delete solo i propri |
| Storage | pubblica | upload/update solo nella cartella `{auth.uid()}/...` |

Il client usa solo la **anon key**: la sicurezza dipende interamente dalle policy RLS.

## Permessi Android

`CAMERA`, `RECORD_AUDIO`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `INTERNET`, `ACCESS_NETWORK_STATE`. La fotocamera è dichiarata come `required="false"`. I permessi runtime vengono chiesti dai Fragment al momento dell'uso. `LocationService` restituisce un `LocationResult` tipizzato (permesso mancante, provider disabilitato, nessuna posizione).

## Test

Al momento ci sono solo i test di esempio generati da Android Studio (`ExampleUnitTest`, `ExampleInstrumentedTest`). I use case del dominio non dipendono da Android e sono i candidati più semplici da cui partire con gli unit test (validazione profilo, regole di distanza, una pagina al giorno).

## Punti di attenzione e possibili miglioramenti

- **SQL non eseguibile così com'è**: i file `DB` e `RLS` usano `//` come commento e non hanno estensione. Conviene rinominarli in `.sql`, usare `--` e spostarli fuori da `src/main/java`, per esempio in una cartella `supabase/`.
- **Nessuna policy di delete** per `diaries` e `diary_pages`: oggi non si possono cancellare diari o pagine dal client.
- **`address` sempre `null`** alla creazione del diario: si potrebbe valorizzare con `Geocoder`.
- **`pageDate` usa il fuso orario del dispositivo**: due utenti in fusi diversi hanno un "oggi" diverso, e la regola è applicata anche sul server tramite il vincolo unique.
- **Flag di debug** `ALLOW_NEARBY_DIARY_CREATION_FOR_CAMERA_TEST` in `MapViewModel`: deve restare `false` in produzione.
- **Release**: `isMinifyEnabled = false`. Prima di abilitarlo servono regole ProGuard/R8 per kotlinx.serialization, Ktor e Supabase.
- **Room** con `exportSchema = false`: abilitarlo aiuterebbe a verificare le migrazioni.
- **Test automatici** quasi assenti (vedi sopra).
- I bucket di Storage sono **pubblici**: chiunque abbia l'URL può vedere foto e audio, coerentemente con il fatto che i diari sono pubblici.
