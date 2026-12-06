# Xtream Player (Android + Android TV / Google TV)

App nativa Kotlin + Jetpack Compose + Media3 (ExoPlayer) per server Xtream Codes.
Un solo APK funziona su smartphone (touch) e su Android TV / Google TV (telecomando D-Pad).

## 1. Server
Il server è già configurato in `app/src/main/java/com/streamplayer/tv/Config.kt`:

```kotlin
const val BASE_SERVER_URL = "http://nehfkopo.top:8080"
```

Per cambiarlo modifica questa riga (sempre **senza barra finale**).

## Grafica
Tema "Jolly" ispirato alle carte da gioco: nero, oro e rosso cremisi, icona e banner TV
con cappello da giullare, sezioni della Home disegnate come carte (♥ Diretta, ♠ Film, ♦ Serie).

## 2. Compila su GitHub (senza Android Studio)
1. Crea un nuovo repository su GitHub.
2. Carica **tutto** il contenuto di questa cartella, comprese `.github/` e `gradle/`.
   (Dal web: *Add file → Upload files*, trascinando le cartelle.)
3. Vai su **Actions → Build APK**. La build parte da sola a ogni push, oppure avviala a mano con *Run workflow*.
4. A fine build apri l'esecuzione e scarica l'artifact **app-debug** (contiene `app-debug.apk`).

Se `gradlew` o `gradle-wrapper.jar` mancassero, il workflow li rigenera automaticamente.

## 3. Installazione
- **Smartphone**: apri l'APK e consenti l'installazione da origini sconosciute.
- **Google TV / Android TV**: installa l'APK con un'app come *Downloader* o *Send Files to TV*,
  oppure via ADB: `adb install app-debug.apk`. L'app compare tra le app grazie a `LEANBACK_LAUNCHER`.

## Comandi del telecomando nel player
| Contenuto | Tasto | Azione |
|---|---|---|
| Tutti | OK | Mostra i controlli (Play/Pausa, avanti/indietro) |
| Tutti | Indietro | Nasconde i controlli, poi esce dal player |
| Diretta | CH+ / CH- oppure Su / Giù | Canale successivo / precedente |
| Film / Serie | Destra / Sinistra (controlli nascosti) | +10 s / -10 s |
| Film / Serie | FF / REW | +10 s / -10 s |
| Serie | Next / Prev | Episodio successivo / precedente |

In Diretta lo stream viene aperto come `.ts`; in caso di errore l'app passa in automatico a `.m3u8`.

## Tor / Orbot
Dalla Home (pulsante **⚙ Rete**) o dal login (**Impostazioni di rete**) puoi attivare
l'instradamento via proxy SOCKS5 `127.0.0.1:9050`. Avvia prima Orbot.
Il proxy vale per API, copertine e riproduzione video; la risoluzione DNS avviene dentro Tor
(funzionano anche gli indirizzi `.onion`).

## Struttura
```
.github/workflows/build_apk.yml
settings.gradle.kts, build.gradle.kts, gradle.properties
gradle/wrapper/gradle-wrapper.properties (+ jar), gradlew, gradlew.bat
app/build.gradle.kts
app/src/main/AndroidManifest.xml
app/src/main/res/...                       (tema, icona, banner TV)
app/src/main/java/com/streamplayer/tv/
  Config.kt, App.kt, MainActivity.kt, MainViewModel.kt
  data/        Models.kt, SessionStore.kt, NetworkModule.kt, XtreamApi.kt
  player/      PlayerQueue.kt, PlayerActivity.kt
  ui/theme/    Theme.kt
  ui/components/Components.kt
  ui/screens/  LoginScreen.kt, HomeScreen.kt, BrowseScreen.kt, SeriesDetailScreen.kt
```

Versioni: Gradle 8.9 · AGP 8.5.2 · Kotlin 2.0.20 · Compose BOM 2024.09.00 · Media3 1.4.1 · Coil 2.7.0 · OkHttp 4.12.0 · minSdk 26 · targetSdk 34.
