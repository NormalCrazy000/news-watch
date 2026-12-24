# release-signing: Release firmate con una chiave fissa

Le release passano da APK di debug, con una chiave diversa a ogni build, ad APK release firmati sempre con la stessa chiave.
Così gli aggiornamenti si installano sopra la versione precedente conservando i siti, e l'app si può distribuire pubblicamente su GitHub Releases.

## Decisions
- **Distribuzione:** solo GitHub Releases, da questo repository, che diventerà pubblico. Niente Google Play per ora.
- **Una sola app:** `applicationId` resta `com.newswatch`, senza suffisso per il debug. Dal PC si installa con `./gradlew installRelease`, firmato con la stessa chiave delle release: aggiorna l'app ufficiale e ne conserva i dati.
- **La build `debug` non cambia:** resta firmata con la chiave di debug di Android e non si installa sopra l'app ufficiale. La chiave di release non firma mai APK `debuggable`.
- **Chiave:** un file PKCS12 `release.jks`, alias `newswatch`, RSA 4096, valido 10000 giorni, certificato `CN=NewsWatch` senza dati personali. PKCS12 usa una sola password per file e chiave.
- **Password:** generata da KeePass, solo lettere e cifre (almeno 24), per evitare problemi di escape nel file `.properties`.
- **Dove sta la chiave:**
  - KeePass: originale di `release.jks` (allegato) e password, con una copia del database fuori dal PC;
  - PC: `~/.config/newswatch/release.jks` e `~/.config/newswatch/keystore.properties`, leggibili solo dall'utente;
  - GitHub Actions: secret `RELEASE_KEYSTORE_BASE64` e `RELEASE_KEYSTORE_PASSWORD`.
- **Un solo meccanismo:** Gradle legge sempre `~/.config/newswatch/`. La pipeline ricrea lì gli stessi due file a partire dai secret.
- **Senza chiave** devono continuare a funzionare build di debug e test, così chiunque può compilare il progetto. Le build release invece falliscono con un messaggio chiaro: mai un APK non firmato o firmato con la chiave di debug.
- **R8 disattivato** (`isMinifyEnabled = false`): nessun rischio di malfunzionamenti, e il codice è comunque pubblico.
- **File pubblicato:** `newswatch-vX.Y.Z.apk`.
- **Licenza:** MIT, titolare `NormalCrazy000`.
- **Prima versione firmata:** `1.0.1`. Chi ha una versione precedente deve disinstallarla un'ultima volta.

## Changes
- **`app/build.gradle.kts`**
  - legge `~/.config/newswatch/keystore.properties` (chiave `password`), se esiste;
  - definisce `signingConfigs.release` con `release.jks` della stessa cartella e alias `newswatch`;
  - il build type `release` usa questa firma, con `isMinifyEnabled = false`;
  - se la chiave manca, un task release fallisce spiegando quali file servono. Il controllo avviene solo quando si esegue un task release, non durante la configurazione, altrimenti romperebbe debug e test.
- **`.github/workflows/release.yml`**, in quest'ordine:
  1. controllo della versione rispetto al tag, come ora;
  2. test, prima che la chiave sia presente sulla macchina;
  3. errore esplicito se uno dei due secret è vuoto, poi creazione dei due file con permessi `600`. I secret passano solo da `env` di questo step e non vengono mai stampati;
  4. `./gradlew :app:assembleRelease`;
  5. rimozione dei due file, anche se la build fallisce (`if: always()`);
  6. verifica con `apksigner verify --print-certs`: l'APK deve essere valido e il certificato deve essere `CN=NewsWatch`;
  7. pubblicazione di `app/build/outputs/apk/release/app-release.apk` come `newswatch-vX.Y.Z.apk`.
- **`release.sh`**: solo il commento iniziale, che parla di APK di debug.
- **`.gitignore`**: aggiungere `*.p12`; `*.jks`, `*.keystore` e `keystore.properties` ci sono già.
- **`LICENSE`**: nuovo, testo MIT.
- **`THIRD_PARTY_NOTICES.md`**: nuovo, con le librerie incluse nell'APK e le loro licenze.
- **`README.md`**
  - sostituire l'avviso sugli aggiornamenti: dalla 1.0.1 si installano sopra; chi arriva da una versione precedente copia le configurazioni, disinstalla e reinstalla un'ultima volta;
  - spiegare che un antivirus può segnalare app fuori dagli store, e riportare l'impronta SHA-256 del certificato con il comando per verificarla;
  - ricordare che spetta all'utente rispettare le condizioni d'uso dei siti controllati;
  - comandi per sviluppatori: `installRelease` richiede la chiave, `assembleDebug` no; aggiungere la licenza.
- **`DESIGN.md`**: segnare come fatta, con la data, l'idea "Release firmate con una chiave fissa" e descrivere dove sta la chiave.
- **`CLAUDE.md`**: aggiornare i comandi (`installRelease` per il telefono) e la sezione Releases.
- **`.claude/skills/analyze-site/SKILL.md`**: `installRelease` al posto di `installDebug`.

## Passi manuali dell'utente
1. **Prima di forge**, creare la chiave. `keytool` chiede la password in modo interattivo, così non resta nella cronologia della shell:
   ```bash
   mkdir -p -m 700 ~/.config/newswatch
   keytool -genkeypair -storetype PKCS12 -keystore ~/.config/newswatch/release.jks \
     -alias newswatch -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=NewsWatch"
   ```
   Creare con un editor `~/.config/newswatch/keystore.properties`, contenente la riga `password=<password>`, poi:
   ```bash
   chmod 600 ~/.config/newswatch/*
   ```
2. Salvare `release.jks` e la password in KeePass, e copiare il database fuori dal PC.
3. Creare i secret in GitHub → Settings → Secrets and variables → Actions. Il valore di `RELEASE_KEYSTORE_BASE64` è l'output di `base64 -w0 ~/.config/newswatch/release.jks`.
4. **Dopo il merge**, lanciare `./release.sh 1.0.1`.
5. Sul telefono: copiare la configurazione di ogni sito, disinstallare la vecchia app, installare la 1.0.1 e reincollare le configurazioni.

## Verifica
- Senza i file della chiave: `assembleDebug` e `testDebugUnitTest` funzionano, `assembleRelease` fallisce con il messaggio previsto.
- Con la chiave: `apksigner verify --print-certs` sull'APK release mostra `CN=NewsWatch`, e `aapt2 dump badging` non riporta `application-debuggable`.
- L'APK della 1.0.1 pubblicato su GitHub ha la stessa impronta di quello compilato sul PC, e `installRelease` si installa sopra senza perdere i siti.
