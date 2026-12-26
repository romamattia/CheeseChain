# Specifica Tecnica e Architetturale — CheeseChain v1.0

Documento di riferimento per lo sviluppo allineato a `62_Requisiti-Sistema_Roma_CheeseChain.pdf`, `62_Stato-darte_Roma_CheeseChain.pdf` e `62_Gantt-Costi_Roma_CheeseChain.pdf`.

## 1. Struttura dei Package Java (`com.cheesechain.cheesechain`)
- `config/` — Configurazione Spring Security, Web3j, `Clock`, proprietà applicative (`BlockchainProperties`, `ModalitaBlockchain`)
- `contract/` — Client Java scritto a mano sulle API Web3j per `CheeseChainRegistry.sol` (nessun codice generato)
- `model/` — Entità JPA ed enum di dominio
- `repository/` — Interfacce Spring Data JPA
- `dto/` — Record/classi DTO per richieste e risposte API
- `service/` — Logica applicativa (`AuthService`, `TotpService`, `DueFattoriService`, `JwtService`, `KmsService`, `HashService`, `BlockchainService`, `QrCodeService`, `LottoService`, `VerificaService`, `CaseificioService`, `ReportService`, `AuditLogService`)
- `controller/` — Controller REST
- `exception/` — Gestore globale errori (`GlobalExceptionHandler`)

## 2. Modello Dati (PostgreSQL)

### Enum `PianoSaaS`
- `BASE` (29 €/mese, limite 100 lotti/mese)
- `PRO` (79 €/mese, limite 500 lotti/mese, badge produttore verificato nella pagina B2C)
- `CONSORZIO` (169 €/mese, limite 2500 lotti/mese, badge ed export CSV dell'audit log)

### Enum `StatoNotarizzazione`
- `PENDING_ONCHAIN` (salvato su DB, in attesa di invio/retry RPC — soddisfa `NFR-S6`)
- `NOTARIZED` (confermato on-chain con `txHash`)
- `FAILED` (on-chain esiste già un record diverso per lo stesso produttore e codice: conflitto definitivo)

### Entità `Caseificio` (`caseifici`)
- `id` (Long, PK)
- `ragioneSociale` (String, not null)
- `email` (String, unique, not null)
- `passwordHash` (String, BCrypt, not null)
- `partitaIva` (String, unique, nullable)
- `localita` (String)
- `pianoSaas` (Enum `PianoSaaS`, default `BASE`)
- `totpSecret` (String, cifrato AES-256-GCM dal `KmsService`)
- `ultimoStepTotp` (Long, nullable — ultimo intervallo OTP usato: rende i codici monouso)
- `totpEnabled` (boolean)
- `walletAddress` (String, indirizzo pubblico Ethereum dedicato — `NFR-S2`)
- `encryptedPrivateKey` (String, chiave privata cifrata AES-256-GCM — `NFR-S2`)
- `createdAt` (LocalDateTime)

### Entità `Lotto` (`lotti`)
- `id` (Long, PK)
- `codiceLotto` (String, unique, not null — es. `LOTTO-2026-001`)
- `tipoFormaggio` (String, not null)
- `dataProduzione` (LocalDate, not null)
- `quantitaKg` (BigDecimal, `numeric(12,2)`, not null)
- `note` (String, nullable)
- `produttoreRagioneSociale`, `produttoreLocalita` (String — copia dell'anagrafica alla creazione, inclusa nell'hash)
- `dataHashSha256` (String, 64 char hex — impronta calcolata lato backend, `FR-S1`)
- `txHash` (String, nullable; può essere valorizzato già in `PENDING_ONCHAIN` se la transazione è stata inviata ma non confermata — `FR-S2`)
- `stato` (Enum `StatoNotarizzazione`, not null)
- `gasUsed` (BigInteger / Long, nullable — per report Gas Fees)
- `gasCostEur` (BigDecimal, nullable — in `real` gas usato × prezzo effettivo × cambio, in `mock` stima configurata)
- `createdAt` (LocalDateTime, not null)
- `caseificio` (ManyToOne verso `Caseificio`, not null)

### Entità `AuditLog` (`audit_logs`) — `FR-S6`, `NFR-S3`
Registro append-only: nessun setter, `@Immutable` per Hibernate e, su PostgreSQL, trigger `docs/postgres-audit-trigger.sql` che rifiuta `UPDATE`, `DELETE` e `TRUNCATE`. I test usano H2 e non eseguono lo script.
- `id` (Long, PK)
- `caseificioId` (Long, not null)
- `codiceLotto` (String, nullable)
- `azione` (String — `REGISTER`, `LOGIN_2FA_OK`, `LOGIN_PASSWORD_FAIL`, `LOGIN_2FA_FAIL`, `OTP_GIA_USATO`, `NOTARIZE_2FA_FAIL`, `NOTARIZE_AUTHORIZED`, `NOTARIZE_PENDING_RPC`, `NOTARIZE_RETRY`, `ANAGRAFICA_UPDATED`, `PIANO_SAAS_UPDATED_*`)
- `esito` (String — `SUCCESS` / `FAILURE`)
- `walletAddress` (String)
- `txHash` (String, nullable)
- `timestamp` (LocalDateTime, not null)

## 3. Regola Deterministica per Hash SHA-256 (`FR-S1`, `FR-S5`)
Per garantire che il ricalcolo B2C coincida sempre con l'hash notarizzato B2B, `HashService` deve costruire la stringa canonica esatta in UTF-8 prima di applicare SHA-256 (output lowercase hex da 64 caratteri):
`CHEESECHAIN-v2|<n>:codiceLotto|<n>:tipoFormaggio|<n>:YYYY-MM-DD|<n>:quantitaKg|<n>:note|<n>:ragioneSociale|<n>:localita|<n>:caseificioId`

- `<n>` è la lunghezza del campo (`String.length()`): un `|` dentro un campo non può simulare un separatore.
- `quantitaKg` ha sempre 2 decimali con il punto; i campi null valgono stringa vuota (`0:`).
- Ragione sociale e località sono quelle copiate nel lotto alla creazione: modificare il profilo non invalida i lotti già notarizzati.

Esempio: `CHEESECHAIN-v2|14:LOTTO-2026-001|16:Burrata Pugliese|10:2026-11-30|5:45.50|0:|15:Caseificio Test|4:Bari|1:7`

La stringa è pubblica (`canonicalString` nella risposta B2C): chiunque può ricalcolare l'hash, e `verifica.html` lo fa nel browser con `crypto.subtle` (disponibile solo su HTTPS o localhost).

## 4. Smart Contract Unico (`contracts/CheeseChainRegistry.sol`)
Un solo contratto Solidity `^0.8.19`, con un registro separato per ogni produttore (`msg.sender`):
- `struct RecordLotto { bytes32 hashDati; uint256 timestamp; address produttore; bool exists; }`
- `mapping(address => mapping(string => RecordLotto)) private lotti;`
- `event LottoNotarizzato(string indexed codiceLotto, bytes32 hashDati, uint256 timestamp, address indexed produttore);`
- `function registraLotto(string calldata _codiceLotto, bytes32 _hashDati) external` (require: codice e hash non vuoti, codice non ancora usato da `msg.sender`)
- `function getLottoHash(address _produttore, string calldata _codiceLotto) external view returns (bytes32 hashDati, uint256 timestamp, address produttore, bool exists)`

## 5. Contratto API REST
- **Auth & 2FA (pubbliche / protette):**
  - `POST /api/auth/register` — registra caseificio, genera wallet KMS cifrato e secret TOTP (restituisce `totpUri` per Google Authenticator); 409 se email o partita IVA sono già usate
  - `POST /api/auth/login` — verifica email/password + codice 2FA TOTP, restituisce JWT; 429 dopo 5 OTP errati in 15 minuti
- **Profilo & Piano SaaS (protette B2B):**
  - `GET /api/caseificio/me` — profilo, wallet pubblico, piano SaaS e conteggio lotti mese corrente vs soglia
  - `PUT /api/caseificio/me` — aggiornamento di ragione sociale, località e partita IVA (`FR-U4`)
  - `PUT /api/caseificio/piano` — aggiornamento piano (`BASE` / `PRO` / `CONSORZIO`)
- **Lotti & QR Code (protette B2B):**
  - `GET /api/lotti` — elenco lotti del caseificio autenticato (con filtro ricerca opzionale `?q=...`)
  - `POST /api/lotti` — richiede campo `totpCode` nel body per non-ripudio (`NFR-S3`), verifica soglia piano, calcola SHA-256, firma via KMS/Web3j (fallback `PENDING_ONCHAIN` se RPC down), salva su DB e `AuditLog`
  - `POST /api/lotti/{codiceLotto}/retry` — richiede `totpCode` nel body. Legge prima il registro on-chain: stesso hash → `NOTARIZED` senza reinvio, transazione ancora in coda → 202, record diverso → 409 e `FAILED`, nessun record → nuovo invio (`NFR-S6`)
  - `GET /api/lotti/{codiceLotto}/qr` — restituisce immagine PNG del QR Code puntante a `/verifica.html?codice={codiceLotto}` (`FR-S4`); 409 finché il lotto non è `NOTARIZED`
- **Reportistica & Audit (protette B2B):**
  - `GET /api/report/mensile` — riepilogo lotti notarizzati, pendenti e stima consumo Gas Fees (`FR-U5`)
  - `GET /api/audit` — elenco log di audit 2FA/KMS del caseificio (`FR-S6`)
  - `GET /api/audit/export` — audit log in CSV, solo piano `CONSORZIO` (403 per `BASE` e `PRO`)
- **Verifica Pubblica B2C (pubblica, sola lettura):**
  - `GET /api/public/verifica/{codiceLotto}` — legge il lotto da PostgreSQL, ricalcola SHA-256 live, interroga sempre `CheeseChainRegistry.getLottoHash(wallet, codice)` senza fidarsi dello stato salvato, confronta hash e firmatario e restituisce i dati + `autentico: true/false` + `canonicalString`, hash locale/on-chain e `txHash` (`FR-U3`, `FR-S5`).
  - `GET /api/public/info` — modalità blockchain (`mock` / `real`), usata per il banner di demo.

## 6. Interfacce Frontend (`src/main/resources/static/`)
- `index.html` / `login.html` — Registrazione, setup 2FA e login B2B
- `dashboard.html` — Dashboard B2B (inserimento lotto con codice 2FA, elenco/ricerca lotti, download QR, stato `PENDING_ONCHAIN` con pulsante retry, profilo/piano SaaS, report mensile e log audit)
- `verifica.html` — Pagina B2C mobile-first (lettura parametro `?codice=...`, banner verde **Autentico** o rosso **Manomissione rilevata**, scheda lotto, confronto visivo hash DB vs hash Blockchain e link explorer).

## 7. Roadmap a 5 Blocchi Verticali
1. **Blocco 1:** Progetto Maven Spring Boot 3.x + PostgreSQL + `CheeseChainRegistry.sol` + client Web3j + modalità Mock/Ganache.
2. **Blocco 2:** Entità JPA, Auth B2B (Spring Security + JWT), TOTP 2FA, `KmsService` (AES-256-GCM + wallet segregato), `AuditLog`, Piani SaaS.
3. **Blocco 3:** `HashService`, `LottoService`, notarizzazione Web3j con resilienza RPC (`PENDING_ONCHAIN` + retry) e `QrCodeService` (ZXing).
4. **Blocco 4:** Endpoint pubblico `/api/public/verifica/{codiceLotto}` + `verifica.html` (demo anti-manomissione).
5. **Blocco 5:** `login.html`, `dashboard.html` (report mensile, Gas Fees, audit log), test JUnit/Mockito, switch Testnet (Sepolia/Amoy) e CI GitHub Actions.