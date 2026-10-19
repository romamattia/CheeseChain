# CheeseChain
Sistema di tracciabilità e autenticità per l'artigianato agroalimentare basato su Blockchain e Java

Buonasera,

di seguito presentiamo i primi step di analisi e la strutturazione della nostra idea, denominata "CheeseChain". Essendo uno di noi proprietario di un caseificio artigianale, abbiamo deciso di utilizzare l'azienda reale come caso di studio per risolvere il problema concreto della contraffazione e della certificazione di autenticità dei prodotti agroalimentari.

## 1. Ricerca, studio e analisi di paper accademici

Abbiamo effettuato un'analisi della letteratura scientifica (tramite Google Scholar, Scopus e MDPI) focalizzandoci sull'applicazione della blockchain nella filiera lattiero-casearia (Dairy Supply Chain). I 5 paper che abbiamo analizzato e da cui stiamo traendo spunto sono:

***"Blockchain-based food supply chain traceability: a case study in the dairy sector"***

Il paper analizza come la tracciabilità digitale prevenga le frodi e faciliti il richiamo di lotti. Affronta il cosiddetto "Oracle Problem" e propone un framework basato su codici QR per trasformare i log in un ecosistema sicuro e accessibile al consumatore.

***"Traceability Platform Based on Green Blockchain: An Application Case Study in Dairy Supply Chain"***

Uno studio molto vicino al nostro caso reale (formaggio DOP). Dimostra la fattibilità economica dell'uso di una "Green Blockchain" (reti a basso consumo energetico) per abbattere le "Gas Fees" e rendere il sistema accessibile alle piccole e medie imprese casearie.

***"Blockchain-Enabled Supply Chain platform for Indian Dairy Industry"***

Il documento analizza l'uso degli Smart Contract per garantire la trasparenza del latte e dei derivati, eliminando la necessità di fiducia (sistema trustless). Conferma la validità di far comunicare un server gestionale con contratti intelligenti per automatizzare il registro.

***"Research on the whole chain traceability system of dairy products"***

Propone un sistema di tracciabilità basato su una "Consortium Blockchain" per risolvere l'asimmetria delle informazioni. Ci fornisce uno spunto fondamentale per un futuro scale-up del nostro software: passare da una rete pubblica a un consorzio di caseifici locali.

***"Blockchain-based smart dairy supply chain: Catching the digital transformation"***

Analizza casi di studio (come il marchio Amul) per certificare l'inefficienza delle vecchie etichette cartacee. Supporta la nostra scelta architetturale di interfacciarci con reti EVM compatibili tramite librerie standard.

## 2. Scelta delle Tecnologie e dei Framework

**Backend**: Sviluppato in Java con il framework Spring Boot. Gestirà l'autenticazione sicura dei produttori, la generazione dei QR Code e l'esposizione delle API REST.

**Integrazione Web3**: Libreria Web3j (in Java), per far comunicare il nostro server backend direttamente con gli Smart Contract.

**Smart Contract**: Scritto in Solidity ed eseguito su una Testnet (es. Ethereum Sepolia o Polygon Mumbai) per la fase di sviluppo.

**Database (Off-chain)**: PostgreSQL o MySQL per la memorizzazione dei dati anagrafici degli utenti e dei metadati non sensibili.

**Frontend**: HTML/CSS/JavaScript (con framework leggero come Vue.js/React) diviso in due interfacce: una dashboard B2B per il produttore e una web-app B2C mobile-first per il consumatore.

## 3. Elaborazione dell'idea di progetto ("CheeseChain")

**Il Problema**: Le micro-imprese agroalimentari subiscono danni d'immagine a causa delle falsificazioni. I certificati cartacei non offrono garanzie matematiche e le soluzioni blockchain di livello Enterprise (es. IBM Food Trust) sono troppo costose per le piccole realtà.

**La Soluzione**: Sviluppare una Web App SaaS (Software as a Service) "chiavi in mano" con un'architettura a singolo passaggio produttivo.

***Flusso Operativo (Workflow)***:

1. Il casaro (produttore) accede alla sua Dashboard, compila i dati essenziali del nuovo lotto (es. "Caciotta - Lotto #123") e preme "Certifica".

2. Il backend in Java intercetta la richiesta e tramite Web3j invia una transazione allo Smart Contract, registrando l'hash del lotto in modo immutabile.

3. Il sistema restituisce un QR code univoco da stampare sull'etichetta del prodotto fisico.

4. L'acquirente inquadra il QR code e accede a una pagina web che interroga (in sola lettura) la blockchain, verificando matematicamente l'autenticità e la data di produzione.

## 4. Analisi della Concorrenza (Competitive Landscape)
Il mercato della tracciabilità agroalimentare su blockchain è attualmente dominato da soluzioni di livello Enterprise, che lasciano scoperta la nicchia delle PMI e dei piccoli produttori artigianali.

**Competitor Principale:** IBM Food Trust
*   **Punti di forza:** Sistema estremamente complesso, adozione da parte della grande distribuzione (es. Carrefour, Walmart), tracciamento multi-livello (dal campo allo scaffale).
*   **Punti di debolezza (per le PMI):** Costi di licenza mensili proibitivi (si parte da centinaia di dollari/mese), necessità di integrazioni ERP complesse, personale IT dedicato e tempi di onboarding lunghissimi.

**La nostra Unique Selling Proposition (USP) - Il vantaggio di CheeseChain:**
A differenza dei sistemi Enterprise, CheeseChain si rivolge al mercato dei piccoli produttori (come i caseifici artigianali) offrendo un approccio *Single-Step Notarization*:
1.  **Zero barriere all'ingresso:** Nessun ERP complesso da configurare, l'interfaccia è una semplice dashboard B2B con due campi essenziali.
2.  **Focus sul consumatore:** L'obiettivo non è il tracciamento logistico interno, ma la creazione di un rapporto di fiducia diretto B2C (Business-to-Consumer) tramite il QR Code, offrendo un potentissimo strumento di marketing locale contro le frodi alimentari.

## 5. Analisi dei Costi (Cost Structure)
Essendo CheeseChain progettato come un'applicazione Cloud-Native e Web3, i costi si dividono in due categorie principali:

### Costi Fissi (Infrastruttura Web2)
*   **Hosting Server Backend (Java/Spring Boot):** Ospitato su piattaforme Cloud come AWS (EC2) o Heroku. Costo stimato: *~20-50 €/mese* per garantire scalabilità.
*   **Database Relazionale (PostgreSQL):** Per l'archiviazione sicura delle anagrafiche dei produttori e dei metadati dei lotti. Servizio gestito in Cloud (es. AWS RDS). Costo stimato: *~15-30 €/mese*.
*   **Dominio e Certificati SSL:** Fondamentali per garantire connessioni sicure e la fruibilità dei QR Code (HTTPS). Costo stimato: *~20 €/anno*.

### Costi Variabili (Infrastruttura Web3 - Gas Fees)
L'interazione con gli Smart Contract richiede il pagamento di commissioni di rete (*Gas Fees*). 
*   **Fase di Test / POC:** Attualmente il progetto utilizza Ganache (nodo locale) o Testnet pubbliche (es. Sepolia), annullando completamente i costi operativi.
*   **Fase di Produzione:** Per la messa in opera reale, si prevede l'utilizzo di reti Layer-2 o "Green Blockchain" (es. Polygon o Algorand) che utilizzano meccanismi di consenso Proof-of-Stake (PoS).
    *   *Stima dei costi:* Su una rete come Polygon, la registrazione di un singolo hash di un lotto costa frazioni di centesimo (es. ~0,001 € a transazione).
    *   *Impatto:* Tracciando 1000 forme di formaggio al mese, il costo vivo della blockchain sarebbe inferiore a 1 €, garantendo un'altissima sostenibilità economica.

## 6. Modello di Business e Pricing (SaaS)
CheeseChain è concepito per essere distribuito come un **SaaS (Software as a Service) B2B**. L'obiettivo è sollevare il piccolo produttore agricolo da qualsiasi complessità legata alla gestione dei server, alle chiavi private o all'acquisto diretto di criptovalute per pagare le transazioni.

**Struttura dell'Abbonamento Mensile "Flat":**
Il modello di business prevede abbonamenti mensili scaglionati in base al volume di lotti che l'azienda intende certificare. Il canone pagato dal cliente assorbe sia i costi fissi (infrastruttura) sia i costi variabili (Gas Fees per la registrazione on-chain).

*   **Piano Base (Small Business) - 29 €/mese:** Fino a 100 registrazioni lotti/mese. Ideale per le micro-imprese (es. il caseificio artigianale caso di studio) che producono lotti specializzati di alta qualità.
*   **Piano Pro (Medium Business) - 79 €/mese:** Fino a 500 registrazioni lotti/mese, con supporto tecnico prioritario e branding personalizzato della pagina B2C visualizzata dai clienti post-scansione.

Questo modello garantisce flussi di cassa (MRR - Monthly Recurring Revenue) stabili per chi gestisce il software, mantenendo il servizio estremamente accessibile per i clienti finali rispetto alle soluzioni Enterprise.    

