# NewsWatch

**Una newsletter per i siti che non ce l'hanno.** NewsWatch controlla le pagine che ti interessano e ti manda una notifica quando compare qualcosa di nuovo. Per ogni pagina mostra anche da quanti giorni non cambia.

- 🔔 **Notifica quando una pagina cambia**, con il titolo della novità quando il sito lo rende disponibile.
- 📅 **"Ultima novità: 17 giorni fa"**: per ogni pagina vedi quando è uscita l'ultima novità.
- 🔗 **Aggiungi un sito in un attimo**: dal browser fai *Condividi → NewsWatch*, oppure incolli il link nell'app.
- 🧠 **Sceglie da solo il modo di controllo**: usa il feed RSS se c'è, poi l'elenco articoli di WordPress, altrimenti il testo della pagina.
- 🔒 **Tutto resta sul telefono**: nessun server, nessun account, nessuna statistica d'uso.

Richiede **Android 8.0** o successivo.

---

## Installazione

1. Apri la pagina [**Releases**](../../releases) e scarica il file `.apk` dell'ultima versione.
2. Aprilo dal telefono e consenti l'installazione da questa fonte (browser o app File) quando Android lo chiede.
3. Avvia **NewsWatch** e consenti le notifiche.

Per aggiornare, scarica il nuovo `.apk` e aprilo: si installa sopra la versione precedente e le pagine restano.

> ⚠️ **Se hai una versione precedente alla 1.0.1**, che era firmata con un'altra chiave, serve un'ultima reinstallazione:
> 1. per ogni pagina, salva la configurazione con **⋮ → Copia configurazione**;
> 2. disinstalla l'app e installa la nuova versione;
> 3. reincolla le configurazioni con **+**.

---

## Come si usa

### Aggiungere una pagina
- **Dal browser:** apri la pagina e scegli *Condividi → NewsWatch*.
- **Dall'app:** tocca **+** e incolla il link.

L'app analizza la pagina, fa un primo controllo e la salva. Il messaggio finale dice come la controllerà: *Feed RSS*, *API WordPress*, *Pagina (…)*. Se la pagina non funziona, non viene salvata e compare l'errore.

Se appare **"la pagina cambia a ogni visita"**, quella pagina darebbe una notifica a ogni controllo. Serve un'analisi più precisa: vedi [Siti difficili](#siti-difficili).

### La lista
Per ogni pagina la lista mostra:
- il nome, in **grassetto** con un pallino se c'è una novità che non hai ancora visto;
- **Ultima novità**, cioè quanti giorni sono passati e la data;
- il titolo dell'ultima novità, quando il sito lo fornisce;
- l'ora dell'ultimo controllo ed eventuali errori.

Tocca una pagina per aprirla nel browser: la novità viene segnata come vista. Toccare la notifica fa lo stesso.

Il menu **⋮** di ogni pagina contiene:
- **Controlla ora**;
- **Modifica configurazione**, per gli utenti esperti;
- **Copia configurazione**, utile come backup;
- **Elimina**.

### Frequenza dei controlli
In alto a destra, **⋮ → Controlla ogni N h** permette di scegliere tra 1, 3 (predefinito), 6, 12 e 24 ore. I controlli partono solo quando c'è connessione. Android può ritardarli di qualche minuto per risparmiare batteria. Il pulsante **↻** controlla subito tutte le pagine.

### Siti difficili
A volte il controllo automatico non basta: la pagina cambia a ogni visita, compaiono errori, arrivano notifiche per cose che non sono novità oppure non arrivano quando dovrebbero. In questi casi, dal PC, con Claude Code aperto in questa cartella, lancia:

```
/analyze-site https://link/della/pagina
```

La skill studia il sito e sceglie il segnale più affidabile, per esempio "il primo evento della lista". Lo verifica con lo stesso codice dell'app e invia la configurazione al telefono via USB (adb). Sul telefono devi solo toccare **Salva**. Se la pagina era già nella lista, ne viene aggiornata la configurazione e lo storico resta.

Le configurazioni prodotte dalla skill vengono salvate in [`sites/`](sites/).

---

## Domande frequenti

**Perché non mi arrivano notifiche?**
Controlla che le notifiche di NewsWatch siano attive e che la batteria non sia limitata (Impostazioni → App → NewsWatch → Batteria → *Senza restrizioni*). Sui Samsung imposta l'app anche come *mai in sospensione*.

**Ricevo notifiche anche quando non c'è niente di nuovo.**
La pagina contiene parti che cambiano da sole, come banner, contatori o date. Usa `/analyze-site` per seguire solo l'elenco delle novità.

**Che dati escono dal telefono?**
Solo le richieste alle pagine che controlli, fatte come le farebbe un normale browser. Non ci sono server di NewsWatch né statistiche d'uso.

**L'antivirus segnala l'app. È sicura?**
Alcuni antivirus segnalano le app installate fuori dagli store. Per controllare che il file sia quello originale, verifica la firma dal PC con `apksigner`, incluso negli Android SDK Build-Tools:

```bash
apksigner verify --print-certs newswatch-vX.Y.Z.apk
```

L'impronta SHA-256 del certificato deve essere questa (`apksigner` la scrive in minuscolo e senza `:`):

```
84:42:47:B5:7E:02:E4:B5:F2:75:B6:C3:53:BE:B7:5C:F0:8B:47:A3:92:31:D4:42:63:15:54:50:D1:24:0E:97
```

**Posso controllare qualsiasi sito?**
L'app visita le pagine in automatico e alcuni siti lo vietano: spetta a te rispettare le condizioni d'uso di quelli che aggiungi.

---

## Per sviluppatori

Kotlin + Jetpack Compose, WorkManager, OkHttp + Jsoup. Architettura e scelte sono descritte in [DESIGN.md](DESIGN.md), le istruzioni per Claude Code in [CLAUDE.md](CLAUDE.md).

```bash
./gradlew assembleDebug                    # compila l'APK di debug
./gradlew installDebug                     # installa "NewsWatch Debug" sul telefono collegato via USB
./gradlew testDebugUnitTest                # test offline (gli stessi della pipeline)
./gradlew testDebugUnitTest -Plive         # anche i test sui siti reali
./release.sh                               # nuova versione: GitHub Actions pubblica la release con l'APK firmato
```

"NewsWatch Debug" è un'app separata: sta accanto a quella ufficiale e ha una sua lista di pagine. Le release si firmano solo su GitHub Actions, quindi per compilare il progetto non serve la chiave.

Per provare una configurazione dal PC, con lo stesso codice dell'app:

```bash
./gradlew :app:testDebugUnitTest --tests '*ConfigCheckTest*' -Pconfig="$PWD/sites/ebinter-news.json" --console=plain | grep RESULT
```

## Controllo delle vulnerabilità

[OSV-Scanner](https://google.github.io/osv-scanner/) e [Trivy](https://trivy.dev) cercano vulnerabilità note nelle dipendenze. Segnalano soltanto: se aggiornare lo decidi tu.

- **A ogni commit**, sul tuo computer: un avviso, il commit prosegue. Si attiva una volta per clone con `git config core.hooksPath .githooks`.
- **A ogni push e ogni giorno**, su GitHub: il controllo diventa rosso per qualsiasi vulnerabilità.
- **A mano**: `scripts/vuln_scan.sh`, oppure `scripts/vuln_scan.sh --gradle` per le librerie risolte da Gradle (più lento).

Le versioni nuove aspettano: Dependabot le propone solo dopo almeno 7 giorni. I suoi aggiornamenti di sicurezza invece non aspettano, se sono attivi nelle impostazioni del repository.

Per accettare una vulnerabilità, elencala in `osv-scanner.toml` e in `.trivyignore.yaml`, con il motivo e una scadenza.

## Licenza

[MIT](LICENSE). Le licenze delle librerie incluse nell'app sono in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
