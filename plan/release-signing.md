# release-signing: Release firmate con una chiave fissa

Le release passano da APK di debug, con una chiave diversa a ogni build, ad APK release firmati sempre con la stessa chiave.
Così gli aggiornamenti si installano sopra la versione precedente conservando i siti, e l'app si può distribuire pubblicamente su GitHub Releases.

## Decisions
- **Distribuzione:** solo GitHub Releases, da questo repository, che diventerà pubblico. Niente Google Play per ora.
- **Firma solo GitHub Actions:** sul PC non si compilano release firmate e non serve la chiave.
- **Due app affiancate:** le release sono `com.newswatch`, "NewsWatch". La build di debug diventa `com.newswatch.debug`, "NewsWatch Debug", firmata con la chiave di debug di Android: si installa via USB con `./gradlew installDebug` accanto a quella ufficiale, con una lista di siti separata.
- **Chiave:** un file PKCS12 `release.jks`, alias `newswatch`, RSA 4096, valido 10000 giorni, certificato `CN=NewsWatch` senza dati personali. PKCS12 usa una sola password per file e chiave.
- **Impronta SHA-256 del certificato** (pubblica): `84:42:47:B5:7E:02:E4:B5:F2:75:B6:C3:53:BE:B7:5C:F0:8B:47:A3:92:31:D4:42:63:15:54:50:D1:24:0E:97`. `apksigner` la stampa come `844247b57e02e4b5f275b6c353beb75cf08b47a39231d44263155450d1240e97`.
- **Password:** generata da KeePass, solo lettere e cifre. Mai salvata in chiaro su disco: Gradle la riceve solo da una variabile d'ambiente.
- **Dove sta la chiave:**
  - KeePass: originale di `release.jks` (allegato) e password, con una copia del database fuori dal PC;
  - GitHub Actions: secret `RELEASE_KEYSTORE_BASE64` e `RELEASE_KEYSTORE_PASSWORD`.
- **Gradle** riceve la chiave da due variabili d'ambiente, impostate dalla pipeline: `NEWSWATCH_KEYSTORE_FILE` (percorso) e `NEWSWATCH_KEYSTORE_PASSWORD`.
- **Senza chiave** devono continuare a funzionare build di debug e test, così chiunque può compilare il progetto. Le build release invece falliscono con un messaggio chiaro: mai un APK non firmato o firmato con la chiave di debug.
- **R8 disattivato** (`isMinifyEnabled = false`): nessun rischio di malfunzionamenti, e il codice è comunque pubblico.
- **File pubblicato:** `newswatch-vX.Y.Z.apk`.
- **Licenza:** MIT, titolare `NormalCrazy000`.
- **Prima versione firmata:** `1.0.1`. Chi ha una versione precedente deve disinstallarla un'ultima volta.

## Changes
- **`app/build.gradle.kts`**
  - definisce `signingConfigs.release` con file e password presi dalle due variabili d'ambiente e alias `newswatch`;
  - il build type `release` usa questa firma, con `isMinifyEnabled = false`;
  - il build type `debug` usa `applicationIdSuffix = ".debug"` e il nome "NewsWatch Debug" (risorsa `app_name` in `app/src/debug/res/values/strings.xml`);
  - se manca una variabile o il file, un task release fallisce spiegando cosa serve. Il controllo avviene solo quando si esegue un task release, non durante la configurazione, altrimenti romperebbe debug e test.
- **`.github/workflows/release.yml`**, in quest'ordine:
  1. controllo della versione rispetto al tag, come ora;
  2. test, prima che la chiave sia presente sulla macchina;
  3. errore esplicito se uno dei due secret è vuoto, poi creazione di `release.jks` in `$RUNNER_TEMP`, fuori dal progetto, con permessi `600`. I secret passano solo da `env` degli step che li usano e non vengono mai stampati;
  4. `./gradlew :app:assembleRelease`, con le due variabili nell'`env` del solo step;
  5. rimozione di `release.jks`, anche se la build fallisce (`if: always()`);
  6. verifica con `apksigner verify --print-certs`: l'APK deve essere valido e l'impronta SHA-256 del certificato deve essere quella indicata in Decisions, altrimenti la release non viene pubblicata;
  7. pubblicazione di `app/build/outputs/apk/release/app-release.apk` come `newswatch-vX.Y.Z.apk`.
- **`release.sh`**: solo il commento iniziale, che parla di APK di debug.
- **`.gitignore`**: aggiungere `*.p12`; `*.jks`, `*.keystore` e `keystore.properties` ci sono già.
- **`LICENSE`**: nuovo, testo MIT.
- **`THIRD_PARTY_NOTICES.md`**: nuovo, con le librerie incluse nell'APK e le loro licenze.
- **`README.md`**
  - sostituire l'avviso sugli aggiornamenti: dalla 1.0.1 si installano sopra; chi arriva da una versione precedente copia le configurazioni, disinstalla e reinstalla un'ultima volta;
  - spiegare che un antivirus può segnalare app fuori dagli store, e riportare l'impronta SHA-256 del certificato indicata in Decisions, con il comando per verificarla;
  - ricordare che spetta all'utente rispettare le condizioni d'uso dei siti controllati;
  - comandi per sviluppatori: `installDebug` installa "NewsWatch Debug" accanto all'app ufficiale; aggiungere la licenza.
- **`DESIGN.md`**: segnare come fatta, con la data, l'idea "Release firmate con una chiave fissa" e descrivere dove sta la chiave.
- **`CLAUDE.md`**: spiegare le due app nei comandi e aggiornare la sezione Releases.
- **`.claude/skills/analyze-site/SKILL.md`**: l'invio via adb resta verso l'app ufficiale `com.newswatch`. Una nuova strategia provata con `installDebug` si invia invece a `com.newswatch.debug/com.newswatch.ui.MainActivity`, e arriva nell'app ufficiale solo con la release successiva.

## Passi manuali dell'utente
1. **Prima di forge**, creare la chiave. `keytool` chiede la password in modo interattivo, così non resta nella cronologia della shell:
   ```bash
   mkdir -p -m 700 ~/.config/newswatch
   keytool -genkeypair -storetype PKCS12 -keystore ~/.config/newswatch/release.jks \
     -alias newswatch -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=NewsWatch"
   ```
   Poi proteggere il file:
   ```bash
   chmod 600 ~/.config/newswatch/release.jks
   ```
2. Salvare `release.jks` e la password in KeePass, e copiare il database fuori dal PC.
3. Creare i secret in GitHub → Settings → Secrets and variables → Actions. Il valore di `RELEASE_KEYSTORE_BASE64` è l'output di `base64 -w0 ~/.config/newswatch/release.jks`.
4. **Dopo il merge**, lanciare `./release.sh 1.0.1`.
5. Sul telefono: copiare la configurazione di ogni sito, disinstallare la vecchia app, installare la 1.0.1 e reincollare le configurazioni.

## Verifica
- Senza le variabili: `assembleDebug` e `testDebugUnitTest` funzionano, `assembleRelease` fallisce con il messaggio previsto.
- Con una chiave di prova temporanea, mai quella vera: `assembleRelease` produce un APK firmato con quella chiave, e `aapt2 dump badging` non riporta `application-debuggable`.
- `installDebug` si installa accanto all'app ufficiale.
- L'APK della 1.0.1 pubblicato su GitHub ha la stessa impronta di `release.jks`, e la release successiva si installa sopra senza perdere i siti.
