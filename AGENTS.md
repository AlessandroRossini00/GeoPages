# GeoPages - Contesto progetto per Codex

Sto sviluppando un progetto Android universitario chiamato GeoPages.

Voglio che tu mi aiuti a progettare e implementare l’app in modo ordinato, incrementale e mantenibile. Prima di modificare codice, analizza sempre la struttura attuale del progetto, poi proponi un breve piano di intervento e infine applica le modifiche.

Il progetto nasce come app Android offline-first, quindi deve funzionare prima completamente in locale con Room/SQLite. In futuro potrei aggiungere Supabase per autenticazione, database remoto, storage immagini/audio e condivisione multiutente. La struttura deve quindi essere pensata per permettere questa evoluzione senza riscrivere tutta l’app.

────────────────────────
1. CONCEPT DELL’APP
────────────────────────

GeoPages è un’app Android basata su diari geolocalizzati pubblici.

L’idea principale è:

- l’utente vede una mappa con dei diari associati a luoghi reali;
- ogni diario viene creato nella posizione corrente dell’utente;
- ogni diario ha una foto di copertina obbligatoria;
- la foto di copertina deve essere scattata sul momento tramite fotocamera;
- non è permesso scegliere foto dalla galleria;
- non si può creare un nuovo diario se esiste già un diario troppo vicino;
- ogni diario contiene una timeline di pagine;
- un utente può aggiungere massimo una pagina al giorno per ciascun diario;
- una pagina può essere aggiunta solo se l’utente si trova fisicamente vicino al luogo del diario;
- ogni pagina può contenere testo e, in futuro, foto o audio opzionali;
- eventuali foto delle pagine devono essere scattate sul momento tramite fotocamera;
- eventuali audio delle pagine devono essere registrati sul momento tramite microfono;
- gli utenti possono commentare le pagine;
- gli utenti possono salvare pagine tra i preferiti.

Il concetto centrale è:

“Ogni luogo può avere un diario pubblico. Gli utenti possono contribuire solo se si trovano davvero in quel luogo.”

────────────────────────
2. STACK TECNICO
────────────────────────

Il progetto è Android nativo con:

- Kotlin;
- Fragment;
- ViewModel;
- XML Layout;
- Bottom Navigation generata dal template Android Studio;
- Navigation Component;
- Room/SQLite per la prima versione offline;
- Google Maps o altra soluzione mappa in futuro;
- servizi di localizzazione Android;
- Intent fotocamera per scattare foto;
- MediaRecorder/MediaPlayer per eventuale audio;
- possibile futura integrazione Supabase.

Non usare Jetpack Compose, a meno che il progetto non sia già configurato per Compose.

Mantieni l’approccio Fragment/XML già generato dal template Android Studio.

────────────────────────
3. ARCHITETTURA DESIDERATA
────────────────────────

Usa questa divisione:

- ui: schermate, Fragment, ViewModel, Adapter, UiState, UiModel.
- domain: modelli puliti, repository interface, use case/regole dell’app.
- data: Room database, DAO, Entity, mapper, repository concreti, futura parte remote Supabase.
- core: utility generali come posizione, distanza, date, file, media, permessi.
- di: inizializzazione dipendenze, se serve.
- workers: sincronizzazione futura, se serve.

Non creare una cartella presentation separata, perché il progetto ha già ui. Considera ui come presentation layer.

Il package principale è:

it.unipi.a.rossini6.geopages

La struttura finale deve tendere a questa:

it.unipi.a.rossini6.geopages
├── MainActivity.kt
├── GeoPagesApplication.kt
│
├── ui
│   ├── map
│   ├── favorites
│   ├── diarydetail
│   ├── creatediary
│   ├── createpage
│   ├── pagedetail
│   ├── settings
│   └── common
│
├── domain
│   ├── model
│   ├── repository
│   └── usecase
│
├── data
│   ├── local
│   │   ├── database
│   │   ├── dao
│   │   ├── entity
│   │   ├── converter
│   │   └── preferences
│   │
│   ├── remote
│   │   ├── supabase
│   │   └── dto
│   │
│   ├── mapper
│   └── repository
│
├── core
│   ├── constants
│   ├── location
│   ├── media
│   ├── permissions
│   ├── result
│   └── utils
│
├── di
└── workers

Importante:

- per ora implementa prima la versione offline;
- crea data/remote solo come predisposizione futura;
- non implementare Supabase finché la parte locale non funziona;
- non inserire codice Supabase finto o incompleto nel flusso principale;
- non creare una schermata Explore nella prima versione.

────────────────────────
4. UX PRINCIPALE
────────────────────────

La UI principale deve avere:

- tab Mappa;
- bottone rotondo centrale;
- tab Preferiti.

Il bottone rotondo centrale NON è una tab navigabile. È solo una FloatingActionButton centrale usata per avviare un’azione.

Quindi la Bottom Navigation ha solo due destinazioni vere:

1. Mappa
2. Preferiti

Il bottone centrale cambia comportamento in base alla schermata corrente:

- se l’utente si trova sulla Mappa, il bottone serve per creare un nuovo diario nella posizione corrente;
- se l’utente si trova nei Preferiti, il bottone serve per creare un nuovo diario nella posizione corrente;
- se l’utente si trova nel Dettaglio Diario, il bottone serve per creare una nuova pagina per quel diario;
- durante i flussi CreateDiary, CreatePage, fotocamera, registrazione audio e PageDetail, la bottom bar e il bottone centrale devono essere nascosti/non cliccabili.

Il bottone centrale deve essere gestito dalla MainActivity in base alla destination corrente del Navigation Component.

Regole FAB:

- MapFragment: bottom bar visibile, FAB visibile, icona “add location”, azione “crea diario qui”.
- FavoritesFragment: bottom bar visibile, FAB visibile, icona “add location”, azione “crea diario qui”.
- DiaryDetailFragment: bottom bar visibile, FAB visibile, icona “note add”, azione “crea pagina”.
- CreateDiaryFragment: bottom bar nascosta, FAB nascosto.
- CreatePageFragment: bottom bar nascosta, FAB nascosto.
- PageDetailFragment: bottom bar nascosta, FAB nascosto.

────────────────────────
5. SCHERMATE PRINCIPALI
────────────────────────

MapFragment:

- mostra la posizione dell’utente;
- mostra i diari vicini sulla mappa;
- permette di aprire un diario cliccando sulla sua copertina/marker;
- il FAB centrale crea un diario nella posizione corrente;
- prima di creare un diario controlla se esiste già un diario troppo vicino.

FavoritesFragment:

- mostra le pagine preferite;
- permette di aprire il dettaglio di una pagina;
- il FAB centrale crea un diario nella posizione corrente.

DiaryDetailFragment:

- mostra la foto copertina del diario;
- mostra posizione/distanza;
- mostra le pagine del diario in ordine cronologico tramite RecyclerView;
- non usare ViewPager2 nella prima versione;
- ogni pagina mostra data, autore, testo, eventuale foto/audio, numero commenti e stato preferito;
- il FAB centrale crea una nuova pagina per quel diario;
- prima di creare una pagina controlla se l’utente è vicino al diario;
- prima di creare una pagina controlla se l’utente ha già scritto oggi in quel diario.

CreateDiaryFragment:

- viene aperto dopo l’azione “crea diario qui”;
- prende la posizione corrente;
- controlla se si può creare il diario;
- apre la fotocamera per scattare la foto copertina;
- la foto copertina è obbligatoria;
- non permettere scelta da galleria;
- salva il diario in Room/SQLite.

CreatePageFragment:

- viene aperto dopo l’azione “crea pagina” dal dettaglio diario;
- permette di scrivere testo;
- in futuro permette foto scattata al momento;
- in futuro permette audio registrato al momento;
- non permettere scelta media da galleria;
- controlla se si può scrivere la pagina;
- salva la pagina in Room/SQLite.

PageDetailFragment:

- mostra pagina completa;
- mostra commenti;
- permette di aggiungere commento;
- permette toggle preferito;
- bottom bar e FAB nascosti.

────────────────────────
6. MODELLO DATI DOMINIO
────────────────────────

I modelli principali del dominio sono:

UserProfile:
- id: String
- username: String
- avatarUri: String?
- createdAt: Long

Diary:
- id: String
- createdBy: String
- coverImageUri: String
- latitude: Double
- longitude: Double
- address: String?
- createdAt: Long

DiaryPage:
- id: String
- diaryId: String
- authorId: String
- pageDate: String
- text: String
- imageUri: String?
- audioUri: String?
- createdAt: Long

Comment:
- id: String
- pageId: String
- authorId: String
- text: String
- createdAt: Long

Favorite:
- id: String
- userId: String
- pageId: String
- createdAt: Long

Usa UUID string come id, non id numerici autoincrementali, perché in futuro i dati dovranno poter essere sincronizzati con Supabase.

────────────────────────
7. DATABASE LOCALE ROOM
────────────────────────

Crea entity Room corrispondenti ai modelli:

- UserProfileEntity
- DiaryEntity
- DiaryPageEntity
- CommentEntity
- FavoriteEntity

Crea DAO:

- UserProfileDao
- DiaryDao
- DiaryPageDao
- CommentDao
- FavoriteDao

Crea database:

- GeoPagesDatabase

Vincoli importanti:

DiaryPage deve avere vincolo unico su:

- diaryId
- authorId
- pageDate

Questo impedisce che lo stesso utente scriva più di una pagina al giorno nello stesso diario.

Favorite deve avere vincolo unico su:

- userId
- pageId

Questo impedisce preferiti duplicati.

────────────────────────
8. REGOLE DELL’APP
────────────────────────

Usa costanti centralizzate in core/constants/AppConstants.kt:

DIARY_CREATION_RADIUS_METERS = 80.0
PAGE_WRITE_RADIUS_METERS = 50.0
DIARY_SEARCH_RADIUS_METERS = 1000.0

Regole:

1. Un diario può essere creato solo nella posizione corrente dell’utente.
2. Un diario deve avere una foto copertina obbligatoria.
3. La foto copertina deve essere scattata sul momento con la fotocamera.
4. Non si può creare un diario se ne esiste già uno entro DIARY_CREATION_RADIUS_METERS.
5. Una pagina può essere scritta solo se l’utente è entro PAGE_WRITE_RADIUS_METERS dal diario.
6. Ogni utente può scrivere massimo una pagina al giorno per ogni diario.
7. Ogni pagina può ricevere commenti.
8. Ogni pagina può essere aggiunta o rimossa dai preferiti.
9. Eventuali foto delle pagine devono essere scattate sul momento.
10. Eventuali audio delle pagine devono essere registrati sul momento.
11. Non implementare selezione da galleria nella prima versione.

────────────────────────
9. USE CASE DESIDERATI
────────────────────────

Crea use case per non mettere logica complessa nei ViewModel.

auth:

- GetCurrentUserUseCase
- CreateLocalUserUseCase

diary:

- GetNearbyDiariesUseCase
- GetDiaryByIdUseCase
- CreateDiaryUseCase
- CanCreateDiaryHereUseCase

page:

- GetDiaryPagesUseCase
- AddDiaryPageUseCase
- CanWritePageHereUseCase
- HasUserWrittenTodayUseCase

comment:

- GetPageCommentsUseCase
- AddCommentUseCase

favorite:

- GetFavoritePagesUseCase
- ToggleFavoriteUseCase

────────────────────────
10. REPOSITORY
────────────────────────

Nel domain crea le interfacce:

- AuthRepository
- DiaryRepository

Nel data crea implementazioni:

- LocalAuthRepository
- LocalDiaryRepository

In futuro potranno essere aggiunte:

- RemoteAuthRepository
- RemoteDiaryRepository

Il resto dell’app deve dipendere dalle interfacce nel domain, non direttamente dai repository concreti.

Schema desiderato:

Fragment
↓
ViewModel
↓
UseCase
↓
DiaryRepository interface
↓
LocalDiaryRepository oppure RemoteDiaryRepository
↓
DAO / SupabaseService
↓
Room / Supabase

────────────────────────
11. MAPPER
────────────────────────

Crea mapper per convertire:

- Entity → Domain Model
- Domain Model → Entity

Esempi:

- DiaryEntity.toDomain()
- Diary.toEntity()
- DiaryPageEntity.toDomain()
- DiaryPage.toEntity()

Non usare direttamente le Entity nella UI.

In futuro i mapper dovranno anche poter convertire:

- DTO → Domain Model
- Domain Model → DTO

────────────────────────
12. UI STATE E UI MODEL
────────────────────────

Per ogni schermata usa uno UiState vicino alla schermata.

Esempi:

- MapUiState
- FavoritesUiState
- DiaryDetailUiState
- CreateDiaryUiState
- CreatePageUiState
- PageDetailUiState

Gli UiState devono contenere:

- isLoading;
- dati da mostrare;
- eventuale errorMessage;
- eventuali flag tipo canCreateDiaryHere o canWritePageHere.

Usa UiModel quando serve per dati pronti da mostrare:

- DiaryCardUiModel
- DiaryMarkerUiModel
- DiaryPageUiModel
- CommentUiModel

I modelli UI possono contenere testi già formattati come:

- “250 m da te”
- “Creato oggi”
- “3 commenti”

Non mettere gli UiState nel domain. Gli UiState appartengono alla UI.

────────────────────────
13. CORE
────────────────────────

Crea utility in core.

core/constants/AppConstants.kt:

- raggi in metri;
- valori generali.

core/location/DistanceCalculator.kt:

- calcolo distanza tra due coordinate.

core/location/LocationService.kt:

- ottenere posizione corrente dell’utente.

core/media/ImageManager.kt:

- gestione URI/file immagini scattate con fotocamera.

core/media/AudioRecorder.kt:

- registrazione audio, se implementata.

core/media/AudioPlayer.kt:

- riproduzione audio, se implementata.

core/utils/DateUtils.kt:

- ottenere data di oggi in formato yyyy-MM-dd;
- formattare date per la UI.

core/utils/IdGenerator.kt:

- generare UUID string.

core/result/AppResult.kt:

- wrapper semplice per Success/Error, se utile.

────────────────────────
14. SUPABASE FUTURO
────────────────────────

Predisponi la struttura ma non implementarla subito.

In futuro:

data/remote/supabase:

- SupabaseClientProvider
- SupabaseAuthService
- SupabaseDiaryService
- SupabaseStorageService

data/remote/dto:

- UserProfileDto
- DiaryDto
- DiaryPageDto
- CommentDto
- FavoriteDto

Tabelle remote future:

- profiles
- diaries
- diary_pages
- comments
- favorites

La struttura remota deve essere il più possibile simile a quella locale, così la sincronizzazione sarà più semplice.

Per ora non introdurre Supabase nel flusso principale.

────────────────────────
15. RESOURCES AND XML
────────────────────────

La parte res deve contenere layout XML e risorse.

Layout attesi:

- activity_main.xml
- fragment_map.xml
- fragment_favorites.xml
- fragment_diary_detail.xml
- fragment_create_diary.xml
- fragment_create_page.xml
- fragment_page_detail.xml
- item_diary_page.xml
- item_comment.xml
- item_favorite_page.xml

Menu:

- bottom_nav_menu.xml

Navigation:

- mobile_navigation.xml

Il menu della bottom navigation deve contenere solo:

- Mappa
- Preferiti

Il FAB centrale non deve essere una voce del menu e non deve essere una destinazione navigabile.

────────────────────────
16. STILE DI LAVORO
────────────────────────

Quando ti chiedo di implementare qualcosa:

1. prima analizza i file esistenti;
2. non riscrivere tutto se non serve;
3. mantieni lo stile del progetto;
4. fai modifiche piccole e progressive;
5. spiega brevemente cosa hai cambiato;
6. se mancano dipendenze Gradle, dimmi esattamente cosa aggiungere;
7. se ci sono alternative, scegli quella più semplice e robusta per un progetto universitario;
8. non introdurre Supabase finché la versione offline non è stabile;
9. non mettere logica di database nei Fragment;
10. non mettere logica di UI nei DAO o Repository;
11. non usare ViewPager2 nella prima versione;
12. usa RecyclerView per mostrare le pagine del diario;
13. non usare selezione immagini da galleria nella prima versione;
14. usa Intent fotocamera o una soluzione semplice e coerente con Android nativo per scattare foto;
15. non creare una schermata Explore nella prima versione.

────────────────────────
17. DEFINIZIONE DI FATTO - VERSIONE OFFLINE
────────────────────────

Per considerare completata la prima versione offline, l’app deve:

- avviarsi senza crash;
- avere una struttura dati Room funzionante;
- permettere creazione locale di un diario;
- creare il diario nella posizione corrente;
- richiedere foto copertina scattata al momento;
- salvare il diario nel database locale;
- impedire la creazione di un diario troppo vicino a un altro;
- mostrare i diari sulla mappa o almeno in una lista temporanea;
- permettere apertura del dettaglio diario;
- mostrare le pagine del diario con RecyclerView;
- permettere creazione di una pagina;
- impedire più pagine al giorno dello stesso utente nello stesso diario;
- permettere commenti locali;
- permettere preferiti locali.

────────────────────────
18. OBIETTIVO ATTUALE
────────────────────────

Per prima cosa, analizza il progetto attuale e proponi una riorganizzazione sicura delle cartelle partendo dal template Android Studio esistente con MainActivity, Bottom Navigation e cartella ui.

Non implementare ancora tutte le funzionalità.

Inizia creando/modificando solo:

- struttura package;
- modelli domain;
- entity Room;
- DAO;
- database Room;
- repository interface;
- repository locale;
- mapper base.

Non introdurre Supabase per ora.
