# CheeseChain — Piattaforma SaaS di Notarizzazione per l'Artigianato Agroalimentare

**Corso di Ingegneria del Software — Gruppo 62 (Macro-tema: Blockchain)**  
**Autori:** Mattia Roma, Federico Tanzarella  
**Stato del progetto:** MVP completo e verificato (83 test automatici su 83); milestone M4 raggiunta, W5/M5 in consegna (30 Dicembre 2026)  
**Case Study:** Applicazione su caseificio artigianale reale

---

## Indice
1. [Abstract e Posizionamento](#1-abstract-e-posizionamento)
2. [Analisi della Concorrenza (Competitive Landscape)](#2-analisi-della-concorrenza-competitive-landscape)
3. [Architettura, Stack Tecnologico e Sicurezza](#3-architettura-stack-tecnologico-e-sicurezza)
4. [Flusso Operativo (Workflow End-to-End)](#4-flusso-operativo-workflow-end-to-end)
5. [Sintesi dei Requisiti di Sistema](#5-sintesi-dei-requisiti-di-sistema)
6. [Stato dell'Arte e Riferimenti Scientifici](#6-stato-dellarte-e-riferimenti-scientifici)
7. [Pianificazione (WBS) e Stato di Avanzamento](#7-pianificazione-wbs-e-stato-di-avanzamento)
8. [Analisi dei Costi, OPEX e Modello di Business SaaS](#8-analisi-dei-costi-opex-e-modello-di-business-saas)
9. [Struttura del Repository e Avvio Locale](#9-struttura-del-repository-e-avvio-locale)
10. [Sviluppi Futuri e Scalabilità Architetturale](#10-sviluppi-futuri-e-scalabilità-architetturale)

---

## 1. Abstract e Posizionamento

Le micro-imprese agroalimentari subiscono ingenti danni d'immagine ed economici a causa delle contraffazioni alimentari. I certificati cartacei tradizionali non offrono alcuna garanzia matematica di autenticità, mentre le soluzioni blockchain di livello Enterprise (es. *IBM Food Trust*) presentano costi di licenza, tempi di onboarding e complessità di integrazione ERP proibitivi per le piccole realtà.

**CheeseChain** è una Web App **SaaS (*Software as a Service*) "chiavi in mano"** progettata per i piccoli produttori caseari. A differenza dei complessi sistemi logistici multi-attore, CheeseChain adotta un paradigma di **Notarizzazione a Singolo Passaggio (*Single-Step Notarization*)**:

* **Valore della Blockchain (*Time-Stamping Trustless*):** sebbene la blockchain non possa validare la veridicità intrinseca del dato al momento dell'inserimento (*garbage in, garbage out*), essa garantisce **immutabilità retroattiva** e marca temporale inalterabile. A differenza di un database centralizzato gestito dal produttore, la dichiarazione del lotto viene cristallizzata al momento esatto della creazione, disincentivando frodi ex-post e offrendo a consumatori ed enti di controllo una prova matematica di inalterabilità storica.
* **Astrazione Web3 completa:** il casaro opera tramite una semplice dashboard web senza installare wallet browser (es. MetaMask), gestire *seed phrase* o acquistare criptovalute.

---

## 2. Analisi della Concorrenza (Competitive Landscape)

| Criterio | Soluzioni Enterprise (es. *IBM Food Trust*) | **CheeseChain (SaaS PMI)** |
| :--- | :--- | :--- |
| **Target** | Grande distribuzione organizzata (GDO) e grandi filiere | Micro-imprese, caseifici artigianali e consorzi locali |
| **Modello operativo** | Tracciabilità logistica multi-livello con integrazione ERP | **Single-Step Notarization** "chiavi in mano" |
| **Barriere d'ingresso** | Licenze elevate, personale IT dedicato, setup lungo | Zero configurazione IT, dashboard B2B essenziale |
| **Gestione Blockchain** | Infrastruttura e governance complesse | Astrazione totale Web3 e Gas Fees incluse nel canone |
| **Focus di valore** | Ottimizzazione logistica B2B | Fiducia diretta B2C tramite QR Code *Tamper-Evident* |

---

## 3. Architettura, Stack Tecnologico e Sicurezza

CheeseChain adotta un'architettura **ibrida Web2/Web3** che separa la gestione operativa dei dati (off-chain) dalla prova crittografica di integrità (on-chain), risolvendo le principali vulnerabilità di sicurezza fisica e digitale.

### Stack Tecnologico
* **Backend:** **Java** con **Spring Boot** (API REST, logica applicativa, calcolo impronte SHA-256, generazione QR Code).
* **Database (Off-chain):** **PostgreSQL** (`cheesechain_db`) per l'archiviazione strutturata di anagrafiche, metadati dei lotti, audit log e *Transaction Hash*.
* **Integrazione Web3:** libreria Java **Web3j** per la comunicazione tra backend e Smart Contract.
* **Smart Contract:** **Solidity** (`CheeseChainRegistry.sol`, `^0.8.19`), compatibile con l'ecosistema **EVM**.
* **Frontend:** **HTML5 / CSS3 / JavaScript / Bootstrap**, suddiviso in:
  * **Dashboard B2B** (`dashboard.html`) per il produttore;
  * **Pagina B2C mobile-first** (`verifica.html`) in sola lettura per il consumatore finale.
* **Reti Blockchain:**
  * *Sviluppo locale:* **Ganache** (con fallback Mock per sviluppo rapido dei test).
  * *Collaudo (Testnet):* **Ethereum Sepolia** o **Polygon Amoy**.
  * *Produzione (Mainnet):* reti Proof-of-Stake / Layer-2 **EVM-compatibili** a bassissimo costo operativo e alta scalabilità (es. **Polygon PoS Mainnet**, **Arbitrum** o **Base**), in piena coerenza con lo stack Solidity/Web3j.

### Pilastri di Sicurezza (Digitale e Fisica)
* **Gestione Sicura delle Chiavi (KMS & Custodial Wallets):** per evitare che il provider SaaS detenga una singola chiave privata globale, il servizio **KMS** genera un wallet *Custodial* segregato per ogni caseificio (`NFR-S2`) e ne salva la chiave privata cifrata in **AES-256-GCM**. Nel prototipo il KMS è un componente applicativo locale, con chiave master fornita via configurazione; in produzione la chiave master andrebbe affidata a un KMS cloud o a un HSM.
* **Principio di Non-Ripudio (2FA):** l'autorizzazione alla firma della transazione via Web3j è subordinata a un'autenticazione a due fattori (**2FA**) da parte del casaro, registrata nell'audit log (`NFR-S3`, `FR-S6`). Ogni codice OTP vale **una sola volta**, dopo 5 codici errati in 15 minuti la verifica si blocca (HTTP 429) e il secret TOTP è cifrato sul database. Anche il *retry* richiede un nuovo codice.
* **Audit log append-only:** l'entità `AuditLog` non ha setter ed è `@Immutable` per Hibernate; su PostgreSQL il trigger [`docs/postgres-audit-trigger.sql`](docs/postgres-audit-trigger.sql) rifiuta `UPDATE`, `DELETE` e `TRUNCATE`.
* **Risoluzione dell'*Oracle Problem* (*Tamper-Evident QR Seals*):** per ancorare l'immutabilità digitale al prodotto fisico e impedire la clonazione dell'etichetta su formaggi contraffatti, il QR Code viene applicato su **sigilli olografici distruttibili antieffrazione** a chiusura della confezione (`NFR-S4`). Ogni tentativo di rimozione ne provoca la distruzione irreversibile.

---

## 4. Flusso Operativo (Workflow End-to-End)

1. **Registrazione Lotto (B2B):** il casaro accede alla Dashboard con credenziali protette e 2FA, inserisce i metadati del lotto (codice lotto, tipologia formaggio, data di produzione, quantità, note) e avvia la certificazione.
2. **Hashing e Notarizzazione Ibrida:** il backend Spring Boot salva i dati in chiaro su **PostgreSQL**, calcola l'impronta crittografica **SHA-256** del lotto (compresi denominazione e località del produttore in quel momento) e, tramite **Web3j** (utilizzando il wallet segregato nel KMS), invia la transazione allo Smart Contract per registrare l'hash on-chain in modo immutabile, memorizzando il *Transaction Hash*.
3. **Emissione QR Code *Tamper-Evident*:** il sistema genera un QR Code univoco associato al lotto, scaricabile dal caseificio per la stampa su sigillo antieffrazione.
4. **Verifica Matematica (B2C):** il consumatore inquadra il sigillo con la fotocamera dello smartphone (senza app dedicate). La pagina `verifica.html` recupera i dati in chiaro dal database relazionale, **ricalcola in tempo reale l'hash SHA-256** e interroga in sola lettura lo Smart Contract per estrarre l'hash originale depositato alla produzione. La certificazione risulta valida solo se i due hash coincidono e se il firmatario on-chain è il wallet del produttore. La pagina ripete il calcolo **anche nel browser**, partendo dal testo pubblico (`canonicalString`) restituito dall'API.

---

## 5. Sintesi dei Requisiti di Sistema

La specifica completa è raccolta nel documento `62_Requisiti-Sistema_Roma_CheeseChain.pdf`:

### Requisiti Funzionali (FR)
* **Utente (B2B / B2C):**
  * `FR-U1` — Accesso sicuro B2B alla dashboard riservata.
  * `FR-U2` — Inserimento dati anagrafici e operativi di un nuovo lotto.
  * `FR-U3` — Scansione QR Code e visualizzazione pubblica B2C della scheda lotto.
  * `FR-U4` — Gestione del profilo del caseificio (dati anagrafici) e del piano SaaS, con soglia mensile dei lotti.
  * `FR-U5` — Storico dei lotti con ricerca e report mensile su lotti e *Gas Fees*.
* **Sistema (Backend / Web3):**
  * `FR-S1` — Calcolo automatico dell'impronta crittografica SHA-256.
  * `FR-S2` — Notarizzazione on-chain dell'hash tramite Smart Contract e recupero del *Transaction Hash*.
  * `FR-S3` — Persistenza off-chain dei metadati del lotto e del riferimento transazione su PostgreSQL.
  * `FR-S4` — Generazione del QR Code univoco scaricabile per la stampa.
  * `FR-S5` — Verifica matematica B2C mediante ricalcolo SHA-256 e confronto con l'hash on-chain.
  * `FR-S6` — Registro di audit non modificabile per eventi 2FA, firme KMS ed esiti on-chain.

### Requisiti Non Funzionali (NFR)
* **Usabilità:** `NFR-U1` (Astrazione Web3 lato B2B), `NFR-U2` (Interfaccia B2C *mobile-first* accessibile da browser standard).
* **Architettura, Sicurezza e Prestazioni:**
  * `NFR-S1a` — Vincolo backend e database: Java/Spring Boot e PostgreSQL.
  * `NFR-S1b` — Vincolo blockchain: Smart Contract Solidity su rete EVM-compatibile, integrati con Web3j.
  * `NFR-S2` — KMS con portafogli *Custodial* segregati per caseificio.
  * `NFR-S3` — Autorizzazione firma transazione subordinata a 2FA (*Non-Ripudio*).
  * `NFR-S4` — Applicazione dei QR Code su sigilli fisici *Tamper-Evident*.
  * `NFR-S5a` — Rete PoS/L2 EVM-compatibile con tempo di conferma $< 15\text{ s}$ in produzione.
  * `NFR-S5b` — Gas Fee $\le 0{,}01\text{ €}$ per lotto notarizzato sulla rete di produzione.
  * `NFR-S6` — Resilienza RPC: lotto conservato in `PENDING_ONCHAIN`, retry idempotente senza doppie scritture, QR Code disponibile solo dopo la conferma on-chain.

---

## 6. Stato dell'Arte e Riferimenti Scientifici

Le scelte progettuali e la roadmap di scalabilità sono supportate dall'analisi di **8 articoli scientifici** (Google Scholar, Scopus, MDPI), dettagliati nel documento di Stato dell'Arte:

1. **Casino et al. (2021)** — *Blockchain-based food supply chain traceability: a case study in the dairy sector*, International Journal of Production Research. *(Prevenzione frodi, richiamo lotti, Oracle Problem e framework QR).*
2. **Varavallo et al. (2022)** — *Traceability Platform Based on Green Blockchain: An Application Case Study in Dairy Supply Chain*, Sustainability (MDPI). *(Caso reale Fontina DOP, sostenibilità economica delle Gas Fees per PMI tramite architetture Green Blockchain — Algorand nello studio di riferimento).*
3. **Khanna et al. (2022)** — *Blockchain-Enabled Supply Chain platform for Indian Dairy Industry: Safety and Traceability*, Foods, 11(17), 2716. *(Architettura a strati e Smart Contract per trasparenza trustless).*
4. **Zhang et al. (2022)** — *Research on the whole chain traceability system of dairy products based on consortium blockchain*, MATEC Web of Conferences, 355, 02038. *(Consortium Blockchain come modello di scale-up per consorzi locali).*
5. **Kumar & Kumar (2025)** — *Blockchain-based smart dairy supply chain: catching the momentum for digital transformation*, Journal of Agribusiness in Developing and Emerging Economies, 15(2), 225–248, [doi:10.1108/JADEE-07-2022-0141](https://doi.org/10.1108/JADEE-07-2022-0141). *(Indagine sull'industria lattiero-casearia indiana: effetto positivo della blockchain sulle prestazioni della filiera).*
6. **Bosona & Gebresenbet (2023)** — *The Role of Blockchain Technology in Promoting Traceability Systems in Agri-Food Production and Supply Chains*. *(Sensori wireless WSN e IoT per ancoraggio fisico-digitale).*
7. **Serrano-Torres et al. (2025)** — *Transformation of the Dairy Supply Chain Through Artificial Intelligence: A Systematic Review*, Sustainability, 17(3), 982. *(Biosensori IoT e AI per controllo preventivo qualità latte).*
8. **Melissari et al. (2024)** — *Experiences Using Ethereum and Quorum Blockchain Smart Contracts in Dairy Production*, Journal of Sensor and Actuator Networks, 13(1), 6. *(Caso Feta DOP, architettura dual-chain e tracciabilità end-to-end multi-attore).*

---

## 7. Pianificazione (WBS) e Stato di Avanzamento

Il progetto segue un processo ibrido **Water-Scrum-Fall** su 12 settimane lavorative (**1° Ottobre – 30 Dicembre 2026**) con team di 2 sviluppatori (**Dev 1:** Backend Core, Solidity, Web3j, KMS/2FA, test automatici; **Dev 2:** PostgreSQL, API REST e anagrafiche, Frontend B2B/B2C, QA/Case Study).

| Macro-fase | Periodo | Attività principali | Stato a fine Dicembre |
| :--- | :--- | :--- | :--- |
| **W1 — Avvio e Analisi Preliminare** | S1–S2 (Ott) | Analisi dominio, requisiti preliminari, ricerca iniziale e stack (`M1`) | Completata |
| **W2 — Progettazione Core e Setup** | S3–S4 (Ott) | Schema PostgreSQL e contratti API REST; setup Git, prototipo v0, ambiente Java/DB e Ganache (`M2`) | Completata |
| **W3 — Sviluppo Iterativo (Sprint 1–2)** | S5–S8 (Nov) | Smart Contract Solidity, API Java, Dashboard B2B, Verifica B2C, connettore Web3j (`M3`) | Completata |
| **W4 — Consegne Documentali Intermedie** | S6–S8 (Nov) | *Stato dell'Arte* (8/11), *Requisiti di Sistema* (18/11), *Gantt e Analisi dei Costi* (29/11) | Completata |
| **W3.5 — Sprint 3** | S9–S10 (30/11–13/12) | Riscrittura modulare, CI GitHub Actions, integrazione completa B2B/B2C, KMS/2FA, Gas Fees, piani SaaS e diagrammi **UML** (`M4`) | Completata |
| **W5 — Validazione, Collaudo e Chiusura** | S11–S12 (14–30/12) | Suite di 83 test e CI, audit interno di sicurezza con remediation, collaudo end-to-end su Ganache e PostgreSQL 16, relazione finale, slide e video demo (`M5`, 30/12) | In consegna |

---

## 8. Analisi dei Costi, OPEX e Modello di Business SaaS

L'analisi economica completa è riportata nel documento `62_Gantt-Costi_Roma_CheeseChain.pdf` (tariffa piena di riferimento: $6.000\text{ €/PM}$, con $1\text{ PM} = 152\text{ ore}$).

### Stime di Effort e Investimento (CAPEX)
* **Prototipo / MVP Accademico (Ott–Dic 2026):** triangolazione tra **COCOMO II Application Composition** ($56\text{ AP}$, riuso $25\%$, $42\text{ NOP}$, $PROD = 13 \Rightarrow 3{,}23\text{ PM}$) e **Stima Agile** ($80\text{ Story Point}$, velocity $20\text{ SP/sprint} \Rightarrow 3{,}16\text{ PM}$), con scarto del $2{,}2\%$.
  * **Stima consolidata MVP:** **$3{,}2\text{ PM}$** ($\approx 485\text{ ore}$) $\Rightarrow$ valore figurativo **$19.200\text{ €}$** (intervallo $\pm 25\%$: $14.400\text{ €} - 24.000\text{ €}$).
* **Piattaforma SaaS Commerciale (v1.0 Market-Ready):** pipeline **IFPUG** ($108\text{ UFP}$, $VAF = 1{,}11$, $120\text{ AFP} \Rightarrow 6{,}36\text{ KSLOC}$ in Java) + **COCOMO II Post-Architecture** ($E = 1{,}0833$, $\prod EM_i = 1{,}0791$).
  * **Baseline:** **$23{,}5\text{ PM}$**, durata $9{,}9\text{ mesi}$, team $2{,}4$ persone, costo **$141.200\text{ €}$**.
  * **Analisi What-If:** compressione schedula al $75\%$ ($SCED = 1{,}43$) $\Rightarrow$ $+43\%$ ($202.000\text{ €}$); team Senior capace ($ACAP = 0{,}71$, $PCAP = 0{,}76$) $\Rightarrow$ $-46\%$ ($76.200\text{ €}$).

### Costi Operativi (OPEX) e Sigilli Fisici
* **Infrastruttura Cloud (Fissi):** backend Java, PostgreSQL managed, SSL e backup $\approx 100\text{ €/mese}$ in avvio.
* **Gas Fees Blockchain (Variabili):** $0{,}001 - 0{,}005\text{ €/lotto}$ su reti PoS/L2 EVM-compatibili (rispettando `NFR-S5b` $\le 0{,}01\text{ €/lotto}$).
* **Manutenzione:** $15 - 20\%$ annuo del costo di sviluppo.
* **Sigilli *Tamper-Evident* (`NFR-S4`):** il costo fisico delle etichette distruttibili ($0{,}03 - 0{,}10\text{ €/sigillo}$ in bobina) resta un costo ordinario di packaging a carico del caseificio (non incluso negli OPEX SaaS; possibile servizio opzionale di *upselling* futuro).

### Pricing SaaS e Break-Even

| Piano SaaS | Volume incluso | Canone/mese | Costi var. (Gas/Cloud/Supporto) | Margine stimato/mese |
| :--- | :--- | ---: | ---: | ---: |
| **Piano Base** | Fino a 100 lotti/mese | $29\text{ €}$ | $\approx 4\text{ €}$ | $\approx 25\text{ €}$ |
| **Piano Pro** | Fino a 500 lotti/mese + Badge produttore verificato | $79\text{ €}$ | $\approx 9\text{ €}$ | $\approx 70\text{ €}$ |
| **Piano Consorzio** | Fino a 2.500 lotti/mese + Export audit | $169\text{ €}$ | $\approx 24\text{ €}$ | $\approx 145\text{ €}$ |

Con un mix clienti $50\%$ Base / $35\%$ Pro / $15\%$ Consorzio (margine medio ponderato $\approx 59\text{ €/mese}$):
* **Break-Even operativo ricorrente:** $2 - 3$ caseifici attivi.
* **Payback MVP ($19.200\text{ €}$):** $\approx 16$ clienti in 24 mesi (o $\approx 29$ clienti in 12 mesi).
* **Payback v1.0 Scenario Senior ($76.200\text{ €}$):** $55 - 60$ clienti in meno di 24 mesi.

---

## 9. Struttura del Repository e Avvio Locale

```text
CheeseChain/
├── .github/
│   └── workflows/
│       └── ci.yml                               # Pipeline CI GitHub Actions (Java 21 + ./mvnw test)
├── contracts/
│   └── CheeseChainRegistry.sol                  # Smart Contract Solidity (^0.8.19, EVM-compatibile)
├── docs/
│   ├── ARCHITETTURA.md                          # Specifica tecnica, modello dati, regola SHA-256 e API REST
│   └── postgres-audit-trigger.sql               # Trigger PostgreSQL che rende append-only la tabella audit_logs
├── src/
│   ├── main/
│   │   ├── java/com/cheesechain/cheesechain/
│   │   │   ├── CheesechainApplication.java      # Entry point Spring Boot 3.4.5
│   │   │   ├── config/                          # Spring Security stateless, JWT, Web3j e BlockchainProperties
│   │   │   ├── contract/                        # Client Web3j per CheeseChainRegistry.sol (e Gas Sponsor)
│   │   │   ├── model/                           # Entità JPA (Caseificio, Lotto, AuditLog) ed enum (PianoSaaS, StatoNotarizzazione)
│   │   │   ├── repository/                      # Interfacce Spring Data JPA
│   │   │   ├── dto/                             # DTO per richieste e risposte REST (B2B e B2C)
│   │   │   ├── service/                         # KmsService (AES-256-GCM), TotpService e DueFattoriService (2FA), HashService (SHA-256),
│   │   │   │                                    # BlockchainService (mock/real), QrCodeService (ZXing), LottoService,
│   │   │   │                                    # VerificaService, ReportService, AuthService, AuditLogService
│   │   │   ├── controller/                      # API REST (/api/auth, /api/caseificio, /api/lotti, /api/report, /api/audit, /api/public)
│   │   │   └── exception/                       # GlobalExceptionHandler ed eccezioni di dominio/RPC
│   │   └── resources/
│   │       ├── application.properties           # Configurazione base senza segreti (profilo default: local)
│   │       ├── application-local.properties.example # Template per credenziali locali DB, KMS, JWT e RPC
│   │       └── static/
│   │           ├── index.html                   # Landing page (Single-Step Notarization)
│   │           ├── login.html                   # Registrazione Caseificio (con QR 2FA offline) e Login TOTP
│   │           ├── dashboard.html               # Dashboard B2B (notarizzazione, QR, retry RPC, report Gas Fees, piani SaaS, audit)
│   │           └── verifica.html                # Interfaccia B2C mobile-first (verifica matematica hash DB vs Blockchain)
│   └── test/                                    # 83 test automatici (KMS, 2FA monouso, Auth/JWT, Lotti/Retry, Anti-Manomissione, Concorrenza, Report, QR)
├── AGENTS.md                                    # Linee guida architetturali e vincoli di sviluppo
├── mvnw / mvnw.cmd                              # Maven Wrapper
├── pom.xml                                      # Dipendenze Maven (Spring Boot 3.4.5, Java 21, PostgreSQL, Web3j, ZXing, JJWT)
└── README.md
```

### Prerequisiti e Avvio Rapido

1. **Prerequisiti:**
   * **JDK 21+** (verificato anche su JDK 25)
   * **PostgreSQL** con database locale `cheesechain_db`
   * *(Opzionale, per modalità `real`)* **Ganache** locale oppure endpoint RPC di una Testnet EVM (**Polygon Amoy** / **Ethereum Sepolia**)

2. **Configurazione locale (segreti esclusi da Git):**
   Copiare il template di configurazione in `application-local.properties` (già ignorato dal `.gitignore`):
   ```bash
   # Linux / macOS
   cp src/main/resources/application-local.properties.example src/main/resources/application-local.properties

   # Windows (PowerShell)
   Copy-Item src\main\resources\application-local.properties.example src\main\resources\application-local.properties
   ```
   Compilare nel nuovo file le credenziali di `cheesechain_db`, le chiavi locali (`cheesechain.kms.master-key`, `cheesechain.jwt.secret`) e la modalità blockchain. Se manca una chiave o la modalità non è `mock` o `real`, l'applicazione **non si avvia**.
   * **`cheesechain.blockchain.mode=mock`**: avvio immediato senza nodo esterno. Il registro è simulato in memoria e **si azzera a ogni riavvio**; le pagine mostrano il banner "MODALITÀ DEMO".
   * **`cheesechain.blockchain.mode=real`**: dopo il deploy di `contracts/CheeseChainRegistry.sol` (compilatore Solidity `0.8.19`), impostare `rpc-url`, `chain-id` (`1337` per Ganache, `80002` per Polygon Amoy, `11155111` per Sepolia), `contract-address` e `sponsor-private-key` (wallet Gas Sponsor che finanzia automaticamente i wallet custodial dei caseifici).
   * **`cheesechain.blockchain.eth-eur-rate`**: prezzo in euro della moneta nativa della rete (ETH, oppure POL su Polygon). In `real` il costo mostrato è `gas usato × prezzo effettivo del gas × cambio`; in `mock` è una stima configurata.

3. **Deploy dello Smart Contract su Ganache (solo modalità `real`):**
   1. Avviare Ganache con chain ID `1337` e RPC `http://127.0.0.1:7545`.
   2. In [Remix](https://remix.ethereum.org) aprire `contracts/CheeseChainRegistry.sol` e compilarlo con Solidity `0.8.19`.
   3. In *Deploy & Run* scegliere *Dev - Ganache Provider*, indicare l'URL RPC ed eseguire **Deploy**.
   4. Copiare l'indirizzo del contratto in `cheesechain.blockchain.contract-address` e la chiave di un account Ganache di sviluppo in `sponsor-private-key`, poi avviare l'applicazione.

   A ogni modifica del contratto o nuova chain Ganache servono un nuovo deploy e il nuovo indirizzo: i lotti notarizzati sul contratto precedente non risultano più verificabili.

4. **Esecuzione della suite di test (83 test automatici):**
   ```bash
   # Linux / macOS
   ./mvnw test

   # Windows (PowerShell)
   .\mvnw.cmd test
   ```

5. **Avvio dell'applicazione:**
   ```bash
   # Linux / macOS
   ./mvnw spring-boot:run

   # Windows (PowerShell)
   .\mvnw.cmd spring-boot:run
   ```

6. **Attivazione dell'audit log append-only (una volta, dopo il primo avvio):**
   ```bash
   psql -U postgres -d cheesechain_db -f docs/postgres-audit-trigger.sql
   ```

   > **Aggiornamento da una versione precedente:** il formato dell'hash, i secret TOTP cifrati e il tipo di `quantita_kg` sono cambiati. Un database creato prima va ricreato vuoto: account e lotti di prova esistenti non sono riutilizzabili.

7. **Accesso alle interfacce locali:**
   * **Home / Landing Page:** `http://localhost:8080/`
   * **Registrazione e Login 2FA (B2B):** `http://localhost:8080/login.html`
   * **Dashboard Produttore (B2B):** `http://localhost:8080/dashboard.html`
   * **Verifica Pubblica Certificato (B2C):** `http://localhost:8080/verifica.html`

### Limiti Noti del Prototipo
* **KMS locale:** la chiave master è nella configurazione del server, non in un KMS cloud o HSM.
* **Associazione caseificio–wallet:** è garantita dal database della piattaforma. La blockchain prova che i dati non sono cambiati e quale wallet li ha firmati, non chi sia il titolare di quel wallet.
* **Audit log:** il trigger blocca le modifiche ordinarie, ma il proprietario della tabella o un superutente PostgreSQL può rimuoverlo.
* **Dato iniziale:** la blockchain non verifica che quanto dichiarato dal produttore sia vero (*garbage in, garbage out*).
* **Sessione:** il token JWT è conservato nel `localStorage` del browser e non è attiva una *Content Security Policy*.

---

## 10. Sviluppi Futuri e Scalabilità Architetturale

Pur concentrandosi oggi sulla *Single-Step Notarization* per abbattere costi e barriere d'ingresso, l'architettura modulare di CheeseChain prevede tre direttrici di evoluzione:

* **Consortium Blockchain:** transizione da rete pubblica a rete di consorzio tra caseifici locali o consorzi DOP/IGP per ottimizzare governance e ridurre l'asimmetria informativa.
* **Automazione IoT e Biosensori:** integrazione con sensori wireless (WSN) per il monitoraggio automatico di temperatura/catena del freddo e biosensori per la qualità del latte, riducendo il rischio di errore umano all'input.
* **Tracciabilità Multi-Attore (End-to-End):** estensione a strati con Smart Contract dedicati per integrare allevatori, trasportatori, stagionatori e distributori lungo l'intera filiera.