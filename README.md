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
