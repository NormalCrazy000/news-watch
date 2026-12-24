# NewsWatch — design

L'obiettivo è simulare una newsletter per i siti che non ce l'hanno. L'app avvisa quando una pagina pubblica qualcosa di nuovo e mostra da quanti giorni non succede.

L'app è un **progetto personale**, distribuito pubblicamente solo su GitHub Releases: non va sul Play Store, non ha server né account.

---

## 1. Decisioni

| Tema | Scelta | Perché |
|---|---|---|
| Piattaforma | Android, Kotlin + Jetpack Compose, minSdk 26 | Stesso stack di block_ads |
| Controlli periodici | WorkManager, ogni 3 h (configurabile: 1/3/6/12/24) | Sopravvive a riavvii e Doze senza un servizio sempre attivo |
| Rete e parsing | OkHttp + Jsoup | Jsoup legge sia HTML sia XML (RSS/Atom) |
| Dati | Un file JSON (`files/watches.json`) | Bastano pochi siti, e un file si ispeziona facilmente; Room sarebbe stato eccessivo |
| Firma delle release | Una chiave fissa, solo su GitHub Actions (secret `RELEASE_KEYSTORE_BASE64` e `RELEASE_KEYSTORE_PASSWORD`); l'originale è in KeePass | Gli aggiornamenti si installano sopra la versione precedente; senza l'originale non si potrebbe più aggiornare l'app |
| Build di debug | App separata, `com.newswatch.debug` | È firmata con un'altra chiave: così si installa accanto a quella ufficiale senza toccarne i dati |
| Dove gira | Tutto sul telefono | Niente server da mantenere |
| Intelligenza | Solo in fase di configurazione (skill `/analyze-site`), mai durante i controlli | I controlli devono essere deterministici e funzionare offline dal PC |

### Perché non basta l'hash dell'intera pagina
Molte pagine cambiano a ogni richiesta: token, email offuscate, banner, date. Per esempio, sulla pagina di ebinter l'offuscamento delle email produce un HTML diverso a ogni visita. Per questo si cerca il segnale più stabile che indichi "è uscito qualcosa di nuovo", in quest'ordine:

1. **feed RSS/Atom**: id dell'elemento più recente;
2. **API JSON**, per esempio WordPress `/wp-json/wp/v2/posts?categories=<id>`: id, data e titolo dell'ultimo articolo;
3. **zona HTML** (selettore CSS): primo elemento della lista, numero di elementi oppure hash del testo;
4. **header HTTP** `ETag` / `Last-Modified`.

I primi due danno una vera data di pubblicazione. Gli altri dicono solo "è cambiato qualcosa".

---

## 2. Approccio ibrido

- **Strada normale (telefono):** l'utente condivide un link e `AutoDetect` prova, in ordine, feed, API WordPress e testo della zona principale. Se il testo cambia tra due richieste consecutive, l'app lo segnala.
- **Siti difficili (PC):** la skill [`.claude/skills/analyze-site`](.claude/skills/analyze-site/SKILL.md) analizza la pagina e scrive una configurazione JSON. La verifica con `ConfigCheckTest`, che fa due controlli e richiede che diano lo stesso risultato, e la invia al telefono tramite adb come se fosse un "Condividi".
- **Codice nuovo** solo quando nessuna strategia esistente va bene. In quel caso si prova con la build di debug e serve una nuova release per averlo nell'app ufficiale.

La configurazione è lo stesso JSON in tutti i passaggi: lo produce la skill, lo incolli in **+**, lo esporti con *Copia configurazione*, ed è salvato in `sites/`.

```json
{
  "name": "Ebinter – News dagli EBT",
  "url": "https://www.ebinter.it/news-dagli-ebt/",
  "config": {
    "strategy": "json",
    "source": "https://www.ebinter.it/wp-json/wp/v2/posts?per_page=1&categories=6&_fields=id,date,title,link",
    "idPath": "0.id", "datePath": "0.date", "titlePath": "0.title.rendered"
  }
}
```

---

## 3. Flusso di un controllo

```
CheckWorker (WorkManager, rete richiesta)
  └─ Checks.runAll → per ogni Watch: Checker.check(config) → Snapshot(fingerprint, date?, title?)
       └─ Checks.apply(watch, snapshot)
            ├─ primo controllo        → solo baseline, nessuna notifica
            ├─ fingerprint uguale     → aggiorna solo lastCheckedAt
            ├─ data più vecchia       → un articolo è stato cancellato: aggiorna senza notificare
            └─ altrimenti             → unseen = true → Notifications.changed
```

- **"Ultima novità"** usa la data del contenuto quando la sorgente la fornisce. Altrimenti usa il momento in cui l'app si è accorta del cambiamento.
- **Errori**: un selettore che non trova più nulla o un'API senza il campo atteso generano un errore visibile nella lista. Non diventano un "nessuna novità" silenzioso, che nasconderebbe un controllo rotto.

---

## 4. Idee per il futuro

- [x] Release firmate con una chiave fissa, così gli aggiornamenti si installano sopra la versione precedente (2026-12-24).
- [ ] Esportare e importare tutte le pagine in un unico file.
- [ ] Mostrare lo storico delle ultime novità di una pagina.
