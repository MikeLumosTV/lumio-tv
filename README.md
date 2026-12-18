# Lumio TV (Android TV)

IPTV-speler voor Android TV / Google TV. Bevat zelf geen zenders of content: je voegt je eigen Xtream Codes- of M3U-bron toe.

## APK bouwen zonder computer-installatie (GitHub Actions)
1. Maak een gratis GitHub-account en een nieuwe repository.
2. Upload de inhoud van deze map (met `.github/workflows/build.yml`).
3. Ga naar **Actions** > **Build** > wacht tot het klaar is > download artifact `lumio-tv-debug-apk`.
4. Installeer `app-debug.apk` op je Android TV (bijv. met Downloader of `adb install`).

## Standaard metadata (TMDB) inbakken
De app bevat zelf een TMDB-sleutel, zodat gebruikers niets hoeven in te vullen en direct posters, titels, beschrijvingen en scores zien.
1. Maak een gratis account op themoviedb.org en vraag een API-sleutel aan (Instellingen > API).
2. Ga in je GitHub-repository naar **Settings > Secrets and variables > Actions > New repository secret**.
3. Maak het secret `TMDB_API_KEY` aan met je sleutel. Optioneel ook `OMDB_API_KEY` (omdbapi.com) voor IMDb- en Rotten Tomatoes-scores.
4. Start de build opnieuw (Actions > Run workflow). De sleutel wordt in de APK gezet.

Let op: een ingebakken sleutel is uit de APK te halen. Voor een gratis TMDB-sleutel is dat gebruikelijk. In de app zelf is geen sleutelveld meer.

## Eerste gebruik
- Eerste start: welkomstpagina met posters en de knop "Playlist toevoegen" (Xtream of M3U). Daarna kies of maak je een kijkprofiel (maximaal 5). Profielen blijven bewaard en hebben elk hun eigen "Verder kijken".

## Let op
- Deze code is nog niet gecompileerd. Mislukt de build, kopieer dan de foutmelding uit GitHub Actions; die is meestal snel op te lossen.
- Nog niet aanwezig: sporttab, thema's, Trakt/Simkl, Plex/Emby.
- Titels, posters en scores komen van TMDB. Deze app wordt niet gesteund of gecertificeerd door TMDB.

## Updates via GitHub Releases
- Zet de repository op **Public**. Elke build (push naar `main` of "Run workflow") maakt automatisch een Release (`v<nummer>`) met `Lumio-TV.apk`.
- De app zoekt bij het opstarten naar een nieuwere release en toont "Update beschikbaar". Ook te starten via Instellingen > Over.
- `app/lumio.keystore` is de vaste ondertekeningssleutel; zonder die sleutel kan Android een update niet over de oude versie heen installeren. Upload dit bestand dus mee (het staat niet in .gitignore).
- Bij de eerste update vraagt Android om "Onbekende apps installeren" toe te staan voor Lumio TV.
- Let op: de allereerste installatie met deze sleutel kan niet over een eerdere test-installatie (andere sleutel) heen; verwijder die eerst.
