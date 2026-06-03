# GeoPages - Contesto progetto per Codex

Sto sviluppando un progetto Android universitario chiamato GeoPages.

Aiutami a progettare e implementare l'app in modo ordinato, incrementale e mantenibile. Prima di modificare codice, analizza sempre la struttura attuale del progetto, poi proponi un breve piano di intervento e infine applica le modifiche.

Il progetto nasce come app Android offline-first: deve funzionare prima completamente in locale con Room/SQLite. In futuro potrei aggiungere Supabase per autenticazione, database remoto, storage immagini/audio e condivisione multiutente. La struttura deve quindi permettere questa evoluzione senza riscrivere tutta l'app.

────────────────────────
1. CONCEPT DELL'APP
────────────────────────

GeoPages e' un'app Android basata su diari geolocalizzati pubblici.

Idea principale:

- l'utente vede una mappa con diari associati a luoghi reali;
- ogni diario viene creato nella posizione corrente dell'utente;
- ogni diario ha una foto di copertina obbligatoria;
- la foto di copertina deve essere scattata sul momento tramite fotocamera;
- non e' permesso scegliere foto dalla galleria;
- non si puo' creare un nuovo diario se esiste gia' un diario troppo vicino;
- ogni diario contiene una timeline di pagine;
- un utente puo' aggiungere massimo una pagina al giorno per ciascun diario;
- una pagina puo' essere aggiunta solo se l'utente si trova fisicamente vicino al luogo del diario;
- ogni pagina puo' contenere testo e, in futuro, foto o audio opzionali;
- eventuali foto delle pagine devono essere scattate sul momento tramite fotocamera;
- eventuali audio delle pagine devono essere registrati sul momento tramite microfono;
- gli utenti possono commentare le pagine;
- gli utenti possono salvare pagine tra i preferiti.

Concetto centrale:

"Ogni luogo puo' avere un diario pubblico. Gli utenti possono contribuire solo se si trovano davvero in quel luogo."

────────────────────────
2. STACK TECNICO ATTUALE
────────────────────────

Il progetto e' Android nativo con:

- Kotlin;
- Fragment;
- ViewModel;
- XML Layout;
- Navigation Component;
- Bottom Navigation custom con FAB centrale;
- Room/SQLite;
- Google Maps;
- servizi di localizzazione Android;
- Intent fotocamera;
- MediaRecorder/MediaPlayer predisposti per audio;
- Jetpack Compose configurato e usato in modo mirato;
- possibile futura integrazione Supabase, non ancora nel flusso principale.

Compose e' gia' attivo nel Gradle. Usalo solo per componenti mirati o schermate piccole quando ha senso. Mantieni comunque l'impostazione principale Fragment/XML, perche' il progetto nasce dal template Android Studio e deve restare utile anche per il corso.

Non convertire tutta l'app a Compose senza richiesta esplicita.

────────────────────────
3. STRUTTURA ATTUALE DEL PROGETTO
────────────────────────

Package principale:

it.unipi.a.rossini6.geopages

Struttura Kotlin attuale:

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
│   └── common
│
├── domain
│   ├── model
│   └── usecase
│       ├── auth
│       ├── diary
│       ├── page
│       ├── comment
│       └── favorite
│
├── data
│   ├── local
│   │   ├── AppDatabase.kt
│   │   ├── dao
│   │   ├── entity
│   │   └── cache
│   │
│   ├── remote
│   │   └── AppService.kt
│   │
│   ├── mapper
│   └── repository
│
├── core
│   ├── constants
│   ├── location
│   ├── media
│   └── utils
│
└── di
    └── AppModule.kt

Struttura risorse attuale:

res
├── layout
│   ├── activity_main.xml
│   ├── fragment_maps.xml
│   ├── fragment_diary_detail.xml
│   ├── fragment_create_diary.xml
│   ├── fragment_create_page.xml
│   ├── fragment_page_detail.xml
│   └── item_diary_page.xml
│
├── navigation
│   └── mobile_navigation.xml
│
├── menu
│   └── bottom_nav_menu.xml
│
├── drawable
├── values
└── xml

Nota: Favorites e una parte di PageDetail usano Compose, quindi non hanno necessariamente un layout XML dedicato o adapter RecyclerView dedicati.

────────────────────────
4. ARCHITETTURA DA MANTENERE
────────────────────────

Usa questa divisione:

- ui: Fragment, ViewModel, Adapter, UiState, UiModel, componenti Compose mirati.
- domain: modelli puliti e use case/regole dell'app.
- data: Room database, DAO, Entity, mapper, repository locali concreti, futura parte remote.
- core: utility generali come posizione, distanza, date, file, media, permessi.
- di: inizializzazione manuale delle dipendenze.
- workers: sincronizzazione futura, solo se serve.

Non creare una cartella presentation separata. Considera ui come presentation layer.

Regole importanti:

- per ora implementa prima la versione offline;
- non introdurre Supabase nel flusso principale;
- non inserire codice Supabase finto o incompleto;
- non creare una schermata Explore nella prima versione;
- non mettere logica database nei Fragment;
- non usare Entity direttamente nella UI;
- non mettere logica UI nei DAO o Repository;
- non usare ViewPager2 nella prima versione;
- usa RecyclerView per mantenere almeno un esempio classico, in particolare nella timeline del diario;
- usa Compose solo dove aiuta davvero e senza trasformare tutto il progetto.

────────────────────────
5. DI ATTUALE E DIREZIONE FUTURA
────────────────────────

Attualmente la DI manuale e' in:

- GeoPagesApplication.kt
- di/AppModule.kt

GeoPagesApplication espone:

- appModule: AppModule

AppModule crea:

- AppDatabase;
- LocalAuthRepository;
- LocalDiaryRepository;
- LocationService.

Questa struttura e' accettabile per la fase attuale.

Quando il numero di dipendenze cresce, la direzione preferita e':

di
├── GeoPagesContainer.kt
├── RepositoryProvider.kt
├── UseCaseProvider.kt
└── ServiceProvider.kt

Interpretazione:

- GeoPagesContainer: punto unico esposto da GeoPagesApplication;
- RepositoryProvider: crea repository locali/remoti;
- UseCaseProvider: crea use case;
- ServiceProvider: crea servizi core come LocationService, ImageManager, AudioRecorder.

Non fare questa riorganizzazione senza richiesta esplicita. Per ora AppModule puo' restare.

────────────────────────
6. UX PRINCIPALE
────────────────────────

La UI principale ha:

- tab Mappa;
- bottone rotondo centrale;
- tab Preferiti.

Il bottone rotondo centrale NON e' una tab navigabile. E' una FloatingActionButton centrale usata per avviare un'azione.

La Bottom Navigation ha solo due destinazioni vere:

1. Mappa
2. Preferiti

Il bottone centrale cambia comportamento in base alla schermata corrente:

- MapFragment: bottom bar visibile, FAB visibile, icona add location, azione crea diario qui.
- FavoritesFragment: bottom bar visibile, FAB visibile, icona add location, azione crea diario qui.
- DiaryDetailFragment: bottom bar visibile, FAB visibile, icona note add, azione crea pagina.
- CreateDiaryFragment: bottom bar nascosta, FAB nascosto.
- CreatePageFragment: bottom bar nascosta, FAB nascosto.
- PageDetailFragment: bottom bar nascosta, FAB nascosto.

Il FAB centrale deve essere gestito da MainActivity in base alla destination corrente del Navigation Component.

────────────────────────
7. SCHERMATE ATTUALI
────────────────────────

MapFragment:

- mostra la posizione dell'utente;
- mostra i diari sulla mappa;
- permette di aprire il dettaglio diario;
- usa Google Maps;
- il FAB centrale porta a CreateDiaryFragment.

FavoritesFragment:

- mostra pagine preferite;
- usa Compose tramite FavoritesScreen;
- permette di aprire PageDetailFragment;
- il FAB centrale porta a CreateDiaryFragment.

DiaryDetailFragment:

- mostra copertina e informazioni del diario;
- mostra le pagine del diario tramite RecyclerView;
- usa DiaryPagesAdapter e item_diary_page.xml;
- il FAB centrale porta a CreatePageFragment.

CreateDiaryFragment:

- crea un diario nella posizione corrente;
- usa fotocamera per la copertina;
- non deve usare gallery;
- salva in Room tramite ViewModel/use case/repository.

CreatePageFragment:

- crea una pagina per un diario;
- controlla posizione e regola una pagina al giorno;
- salva in Room tramite ViewModel/use case/repository.

PageDetailFragment:

- mostra dettaglio pagina;
- mostra commenti con Compose tramite PageCommentsSection;
- permette commenti e toggle preferito;
- bottom bar e FAB nascosti.

────────────────────────
8. MODELLO DATI DOMINIO
────────────────────────

Modelli principali:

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

Usa UUID string come id, non id numerici autoincrementali, per facilitare futura sincronizzazione con Supabase.

────────────────────────
9. DATABASE LOCALE ROOM
────────────────────────

Database attuale:

- data/local/AppDatabase.kt

Entity:

- UserProfileEntity
- DiaryEntity
- DiaryPageEntity
- CommentEntity
- FavoriteEntity

DAO:

- UserProfileDao
- DiaryDao
- DiaryPageDao
- CommentDao
- FavoriteDao

Vincoli importanti:

DiaryPage deve avere vincolo unico su:

- diaryId
- authorId
- pageDate

Favorite deve avere vincolo unico su:

- userId
- pageId

Miglioramento futuro consigliato:

- aggiungere foreign key Room tra DiaryPage/Diary, Comment/Page, Favorite/Page;
- aggiungere indici su diaryId, pageId, userId, authorId;
- gestire migration Room quando cambia la versione del database.

────────────────────────
10. REGOLE DELL'APP
────────────────────────

Usa costanti centralizzate in core/constants/AppConstants.kt:

- DIARY_CREATION_RADIUS_METERS = 80.0
- PAGE_WRITE_RADIUS_METERS = 50.0
- DIARY_SEARCH_RADIUS_METERS = 1000.0

Regole:

1. Un diario puo' essere creato solo nella posizione corrente dell'utente.
2. Un diario deve avere una foto copertina obbligatoria.
3. La foto copertina deve essere scattata sul momento con la fotocamera.
4. Non si puo' creare un diario se ne esiste gia' uno entro DIARY_CREATION_RADIUS_METERS.
5. Una pagina puo' essere scritta solo se l'utente e' entro PAGE_WRITE_RADIUS_METERS dal diario.
6. Ogni utente puo' scrivere massimo una pagina al giorno per ogni diario.
7. Ogni pagina puo' ricevere commenti.
8. Ogni pagina puo' essere aggiunta o rimossa dai preferiti.
9. Eventuali foto delle pagine devono essere scattate sul momento.
10. Eventuali audio delle pagine devono essere registrati sul momento.
11. Non implementare selezione da galleria nella prima versione.

────────────────────────
11. USE CASE ATTUALI
────────────────────────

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
- GetDiaryPageByIdUseCase
- AddDiaryPageUseCase
- CanWritePageHereUseCase
- HasUserWrittenTodayUseCase

comment:

- GetPageCommentsUseCase
- AddCommentUseCase

favorite:

- GetFavoritePagesUseCase
- ToggleFavoriteUseCase

I use case devono contenere regole applicative e coordinare i repository. Non mettere logica complessa nei Fragment.

Possibile miglioramento futuro:

- aggiungere GetOrCreateLocalUserUseCase se la logica di creazione/recupero utente si ripete in piu' ViewModel.

────────────────────────
12. REPOSITORY
────────────────────────

Repository locali concreti attuali:

- LocalAuthRepository
- LocalDiaryRepository

Per ora l'app puo' dipendere dai repository locali concreti, cosi' la prima versione offline resta semplice.

Quando verra' introdotta una parte remota reale, valuta una di queste strade:

- introdurre interfacce nel domain;
- separare DiaryRepository, DiaryPageRepository, CommentRepository, FavoriteRepository;
- creare un repository offline-first che coordina locale e remoto.

Schema attuale:

Fragment
↓
ViewModel
↓
UseCase
↓
LocalRepository
↓
DAO
↓
Room

Schema futuro possibile:

Fragment
↓
ViewModel
↓
UseCase
↓
Repository interface
↓
OfflineFirstRepository
↓
Room + Supabase

────────────────────────
13. MAPPER
────────────────────────

I mapper sono in data/mapper.

Usali per convertire:

- Entity -> Domain Model
- Domain Model -> Entity

Non usare direttamente le Entity nella UI.

In futuro i mapper potranno convertire anche:

- DTO -> Domain Model
- Domain Model -> DTO

────────────────────────
14. UI STATE, UI MODEL, UI EVENT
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

Usa UiModel quando serve per dati gia' pronti da mostrare:

- DiaryMarkerUiModel
- DiaryPageUiModel
- FavoritePageUiModel
- CommentUiModel

I modelli UI possono contenere testi gia' formattati come:

- "250 m da te"
- "Creato oggi"
- "3 commenti"

Non mettere UiState nel domain. Gli UiState appartengono alla UI.

Per eventi una tantum usa UiEvent o una soluzione simile:

- toast;
- snackbar;
- navigazione;
- messaggi di salvataggio completato.

Evita di trattare eventi una tantum come stato permanente quando questo puo' causare ripetizioni dopo rotazioni o refresh.

────────────────────────
15. CORE
────────────────────────

core/constants/AppConstants.kt:

- raggi in metri;
- valori generali.

core/location/DistanceCalculator.kt:

- calcolo distanza tra coordinate.

core/location/LocationService.kt:

- ottenere posizione corrente dell'utente;
- controllare internamente i permessi prima di chiamare API di localizzazione;
- gestire SecurityException restituendo null o un errore gestibile.

core/media/ImageManager.kt:

- gestione URI/file immagini scattate con fotocamera.

core/media/AudioRecorder.kt:

- registrazione audio, se implementata.

core/media/AudioPlayer.kt:

- riproduzione audio, se implementata.

core/utils/DateUtils.kt:

- data di oggi in formato yyyy-MM-dd;
- formattazione date per la UI.

core/utils/IdGenerator.kt:

- generare UUID string.

────────────────────────
16. SUPABASE FUTURO
────────────────────────

La parte remota attuale contiene solo:

- data/remote/AppService.kt

Per ora non introdurre Supabase nel flusso principale.

In futuro, quando la versione locale sara' stabile, la struttura remota potra' diventare:

data/remote
├── supabase
│   ├── SupabaseClientProvider
│   ├── SupabaseAuthService
│   ├── SupabaseDiaryService
│   └── SupabaseStorageService
└── dto
    ├── UserProfileDto
    ├── DiaryDto
    ├── DiaryPageDto
    ├── CommentDto
    └── FavoriteDto

Tabelle remote future:

- profiles
- diaries
- diary_pages
- comments
- favorites

Supabase deve restare dietro repository/service nel data layer. Non inserirlo in Fragment o ViewModel.

────────────────────────
17. RESOURCES, XML E COMPOSE
────────────────────────

Il progetto usa XML come struttura principale.

Layout attuali:

- activity_main.xml
- fragment_maps.xml
- fragment_diary_detail.xml
- fragment_create_diary.xml
- fragment_create_page.xml
- fragment_page_detail.xml
- item_diary_page.xml

Compose attuale:

- ui/favorites/FavoritesScreen.kt
- ui/pagedetail/PageCommentsSection.kt

Regole:

- il menu bottom_nav_menu.xml deve contenere solo Mappa e Preferiti;
- il FAB centrale non deve essere una voce del menu;
- se il corso richiede tag <fragment>, mantieni i tag <fragment> nei layout dove gia' usati;
- non aggiungere layout XML inutili per schermate gia' gestite da Compose;
- non convertire DiaryDetail RecyclerView a Compose senza richiesta, per mantenere un esempio RecyclerView.

────────────────────────
18. STILE DI LAVORO
────────────────────────

Quando ti chiedo di implementare qualcosa:

1. prima analizza i file esistenti;
2. proponi un breve piano;
3. non riscrivere tutto se non serve;
4. mantieni lo stile del progetto;
5. fai modifiche piccole e progressive;
6. spiega brevemente cosa hai cambiato;
7. se mancano dipendenze Gradle, dimmi esattamente cosa aggiungere;
8. se ci sono alternative, scegli quella piu' semplice e robusta per un progetto universitario;
9. non introdurre Supabase finche' la versione offline non e' stabile;
10. non mettere logica database nei Fragment;
11. non mettere logica UI nei DAO o Repository;
12. non usare ViewPager2 nella prima versione;
13. usa RecyclerView per mostrare le pagine del diario;
14. non usare selezione immagini da galleria nella prima versione;
15. usa Intent fotocamera o una soluzione semplice e coerente con Android nativo per scattare foto;
16. non creare una schermata Explore nella prima versione;
17. non rinominare AppModule/Container o riorganizzare la DI senza richiesta esplicita.

Quando fai una revisione, controlla:

- build Gradle;
- errori Kotlin;
- lint/warning importanti;
- architettura;
- repository;
- uso corretto di UiState/UiEvent;
- assenza di Entity usate direttamente nella UI;
- assenza di logica database nei Fragment;
- assenza di Supabase nel flusso principale.

────────────────────────
19. DEFINIZIONE DI FATTO - VERSIONE OFFLINE
────────────────────────

Per considerare completata la prima versione offline, l'app deve:

- avviarsi senza crash;
- avere una struttura dati Room funzionante;
- permettere creazione locale di un diario;
- creare il diario nella posizione corrente;
- richiedere foto copertina scattata sul momento;
- salvare il diario nel database locale;
- impedire la creazione di un diario troppo vicino a un altro;
- mostrare i diari sulla mappa;
- permettere apertura del dettaglio diario;
- mostrare le pagine del diario con RecyclerView;
- permettere creazione di una pagina;
- impedire piu' pagine al giorno dello stesso utente nello stesso diario;
- permettere commenti locali;
- permettere preferiti locali.

────────────────────────
20. PROSSIMI MIGLIORAMENTI MINIMI CONSIGLIATI
────────────────────────

Senza grandi riscritture, i miglioramenti piu' utili sono:

1. aggiungere test unitari per DistanceCalculator e use case principali;
2. introdurre GetOrCreateLocalUserUseCase se la logica utente resta duplicata;
3. migliorare Room con foreign key, indici e migration;
4. valutare UiEvent per eventi una tantum;
5. valutare una DI piu' ordinata solo quando AppModule diventa troppo grande;
6. tenere Supabase fuori dal flusso principale finche' l'offline non e' stabile.
