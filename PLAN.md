# Cirrus: aplicație meteo Android, open source

## Context

Vrei o aplicație meteo pentru tine și câțiva prieteni, dată ca APK și publicată open source pe GitHub, la nivelul unei aplicații de pe Google Play, dar fără publicare acolo. Ce o deosebește: un **rezumat pe o linie** citit în 2 secunde dimineața și **avertizări oficiale** afișate doar când sunt active.

Codul îl scrie un agent AI (Claude Code, Antigravity sau altul). Tu testezi pe telefon și faci pașii marcați **[TU]**. Folderul `D:\aplicatie meteo` este gol, deci pornim de la zero.

## Decizii fixate

| Subiect | Decizie |
|---|---|
| Nume, ID | Cirrus, `io.github.chiciota.cirrus` (nu se mai schimbă după prima instalare la prieteni) |
| Tehnologie | Kotlin + Jetpack Compose + Material 3, minSdk 26 (Android 8) |
| Licență | GPL-3.0 |
| Limbă | Engleză implicit, **chiar și pe un telefon în română**; româna se alege din setări |
| Distribuție | APK în GitHub Releases + cont Google „limited distribution” (gratuit, maxim 50 de dispozitive) |
| Date | Open-Meteo, fără cheie API. Modele: Auto / ECMWF / ICON |
| Stil | Material 3 aerisit, gradient discret după vreme și oră, fără animații de ploaie sau nori, dark mode |

**Alese de mine. Spune dacă vrei altfel:**
- Fără Google Play Services: locația vine din Android, doar aproximativă.
- Fără locație în fundal: widgetul și notificările folosesc orașul fixat sau ultima locație cunoscută. **Consecință acceptată:** dacă pleci din oraș și nu deschizi aplicația, rămân pe locul vechi. De aceea arată mereu numele orașului.
- Avertizări oficiale numai pentru România în v1. În alte țări, bannerul lipsește, iar setările explică de ce.
- Fără reclame, statistici de utilizare sau conturi.
- O verificare pe zi a versiunii noi pe GitHub, cu un anunț discret. Se poate opri. La tap se deschide pagina de release în browser; aplicația nu descarcă și nu instalează APK-uri.
- Avertizările ANM pentru fenomene imediate (nowcasting) nu intră în v1. Codurile galben, portocaliu și roșu vin oricum prin Meteoalarm.

## Ce am verificat la surse (27 dec. 2026)

Agentul respectă aceste limite și nu le presupune altfel.

| Sursă | Constatare | Consecință |
|---|---|---|
| [Open-Meteo](https://open-meteo.com/en/terms) | Gratuit necomercial, sub 10.000 cereri/zi, atribuire CC BY 4.0 | Cache local și credit în About |
| `models=icon_seamless` | Fără UV și vizibilitate; date pentru circa 7 zile | UV și vizibilitate se iau din Auto. Se afișează doar zilele existente |
| `models=ecmwf_ifs` | Fără UV; restul complet pe 10 zile | UV se ia din Auto |
| [RainViewer](https://www.rainviewer.com/api/transition-faq.html) | Doar ultimele 2 ore, zoom maxim 7, 100 cereri/minut/IP, uz personal și educațional | Fără radar „în viitor”; cadrele se încarcă treptat |
| [Meteoalarm](https://feeds.meteoalarm.org/) | JSON pe țară, fără cheie; zone cu cod NUTS3 | Singura sursă de avertizări în v1; conține avertizările oficiale ANM |
| ANM nowcasting (XML) | Funcționează; zona este text cu județ și localități | Opțional, după v1.0. Condițiile de reutilizare nu le-am găsit |
| [geoBoundaries](https://www.geoboundaries.org/) ROU ADM1 | Poligoanele celor 42 de județe, CC BY 4.0. Pe 983 de puncte aleatorii, 978 coincid cu harta Eurostat; circa 56 KB comprimat după simplificare | Coordonate → județ, complet offline |
| Eurostat GISCO (NUTS3) | Are direct codurile, dar uzul comercial cere acord separat | Nu se include în repo, din cauza GPL |
| [OpenFreeMap](https://openfreemap.org/) | Fără cheie; stilurile `positron` și `dark` răspund | Harta de sub radar |
| [Verificarea Google](https://developer.android.com/developer-verification) | Se extinde global în 2027, inclusiv la APK-uri directe | Cont limitat înainte de distribuție |

## Arhitectură

Două module, ca logica să se testeze rapid, fără emulator:

```
domain/   Kotlin pur: modele, SummaryEngine, CountyLocator, AlertMatcher, ThresholdRules, conversii de unități
app/      data/   remote (openmeteo, meteoalarm, radar, github), local (Room, DataStore), location, repository
          ui/     theme, home, details, places, radar, settings, components
          background/   workers, notifications
          widget/       Glance
```

- **Flux:** rețea → Room → `Flow` → ViewModel → Compose. Ecranul citește numai din Room, deci modul offline vine de la sine.
- **Biblioteci:** Hilt, Retrofit + OkHttp + kotlinx.serialization, Room, DataStore, WorkManager, Navigation 3, Glance, MapLibre, commons-suncalc (faza lunii).
- **Grafice:** Compose Canvas propriu, fără bibliotecă.

### Versiuni: setul A, cu setul B ca rezervă

Cerințele sunt citite din pachetele publicate, dar niciun set nu a fost încă construit.

| | Setul A (se încearcă primul) | Setul B (merge cu Android Studio Otter, deja instalat) |
|---|---|---|
| AGP / Gradle | 9.5.3 / 9.6.0+ | 8.13.2 / 8.13+ |
| compileSdk / targetSdk | 37.1 / 37 | 36 / 36 |
| Kotlin | **2.4.21**, nu 2.5.0 | 2.3.21 |
| Pluginul `org.jetbrains.kotlin.android` | **nu** se aplică (inclus în AGP 9) | se aplică |
| Compose BOM | 2026.12.00 | 2026.06.01 |
| Lifecycle / Core | 2.11.1 / 1.20.0 | 2.10.0 / 1.18.0 |
| Hilt | 2.61 | 2.58 (de la 2.59 cere AGP 9) |
| kotlinx.serialization | 1.13.0 | 1.11.0 |

- **La fel în ambele:** KSP 2.3.16, Navigation 3 1.2.2, Glance 1.2.0, Room 2.8.5, WorkManager 2.12.0, DataStore 1.3.0, Activity 1.13.1, coroutines 1.11.0, Retrofit 3.0.0, OkHttp 5.5.1 *(pe Setul B: **OkHttp 5.4.0**, deoarece `okhttp-android 5.5.0+` cere `compileSdk 37`)*, MapLibre 13.8.1 (nu varianta `-globe`), suncalc 3.11.
- **De ce Kotlin 2.4.21:** Hilt 2.61 include cititorul de metadate Kotlin 2.3.21, care acoperă cel mult Kotlin 2.4. AGP 9.5.3 aduce implicit 2.2.10, deci versiunea se declară explicit.
- **Regula de coborâre:** dacă primul build pe setul A dă conflicte de versiuni, agentul are cel mult **două** încercări de reparare. Apoi trece **complet** pe setul B, fără să mai întrebe, notează motivul în `PLAN.md` și continuă. Seturile nu se amestecă.
- **Navigație:** numai Navigation 3 (`androidx.navigation3`). Fără `navigation-compose`, `NavController` sau `NavHost`.

## Reguli pentru orice agent (devin `AGENTS.md`)

1. Lucrează la o singură fază odată. O fază e gata când trec toate criteriile ei, nu când compilează.
2. La finalul fazei: rulează verificările, bifează în `PLAN.md`, fă un commit, apoi oprește-te și spune ce trebuie testat pe telefon.
3. Niciun text vizibil direct în cod. Fiecare text există în `values/` (engleză) și `values-ro/`.
4. Parserele se testează pe răspunsuri reale salvate în `src/test/resources`. Nu inventa câmpuri de API.
5. Fără biblioteci noi sau permisiuni noi fără acordul utilizatorului. Permisiuni aprobate: internet, starea rețelei, locație aproximativă, notificări, pornire după restart, plus cele adăugate automat de bibliotecile din plan. **Interzise:** `REQUEST_INSTALL_PACKAGES`, `ACCESS_BACKGROUND_LOCATION`, `ACCESS_FINE_LOCATION`.
6. Nu cere, nu afișa și nu salva parole sau cheia de semnare. Push și release doar cu acord.
7. Codul, commiturile (Conventional Commits) și documentația sunt în engleză.

## Pașii

### Faza 0: Pregătire
- [x] **[TU]** Pentru setul A: actualizează Android Studio la Rabbit 3 (2026.2.3) și instalează din SDK Manager Platform 37.1 și Build-Tools 37. Dacă nu vrei să actualizezi, spune-i agentului să înceapă direct cu setul B. *(Ales direct **Setul B**: Android Studio Otter 2025.2.1, JDK 21.0.8, SDK Platform 36, Build-Tools 36.1.0.)*
- [x] **[TU]** Confirmă că `chiciota` este numele exact de pe GitHub și creează repo-ul gol `cirrus`. *(Confirmat `chiciota`; creat repo public gol la https://github.com/chiciota/cirrus.)*
- [x] **[TU]** Pe telefon: activează Developer options → USB debugging.

### Faza 1: Fundația
- [x] `git init`, `.gitignore` (inclusiv `*.jks`, `keystore.properties`), `LICENSE`, `README.md`.
- [x] `PLAN.md` rămâne în rădăcina proiectului; regulile de mai sus trec, în engleză, în `AGENTS.md`; `CLAUDE.md` și `GEMINI.md` doar trimit la `AGENTS.md`.
- [x] Proiect Gradle cu modulele `app` și `domain`, pe setul A sau B după regula de coborâre.
- [x] Întâi un build minim care folosește deja Hilt, Room prin KSP și un ecran Navigation 3, ca eventualele conflicte să apară acum. Apoi tema de bază.
- [x] GitHub Actions pentru fiecare push: build, teste, lint.

**Gata când:** `./gradlew :domain:test testDebugUnitTest lintDebug assembleDebug` trece și aplicația pornește pe telefon.

### Faza 2: Datele
- [x] Clienți Open-Meteo: prognoză (`past_days=1`, `forecast_days=10`, `timezone=auto`), calitatea aerului, căutare de orașe.
- [x] Selectarea modelului, cu UV și vizibilitate completate din Auto. Temperatura și ploaia **nu** se amestecă între modele.
- [x] Room: orașe și ultima prognoză pentru fiecare, cu ora și modelul. Reîmprospătare la deschidere dacă datele sunt mai vechi de 30 de minute.
- [x] Coordonate rotunjite la 2 zecimale înainte de trimitere.

**Gata când:** testele acoperă valori `null`, schimbarea orei, oraș din alt fus orar, lipsa internetului și toate cele trei modele.

### Faza 3: Rezumatul pe o linie
`SummaryEngine` întoarce date structurate, iar textul se formează din resurse, ca să meargă în ambele limbi.
- [x] **Partea 1, comparația:** maxima de azi față de ieri. Sub 2°C diferență: „ca ieri”. După ora 18: mâine față de azi.
- [x] **Partea 2, evenimentul următor din 18 ore**, în ordinea: furtună, polei, ninsoare, ploaie, vânt puternic, ceață, îngheț, UV ridicat. Dacă nu e nimic: „fără ploaie”.
- [x] Ploaia contează de la 50% probabilitate și 0,2 mm/oră. Dacă plouă deja, spune când se oprește.
- [x] Ore întregi, nu minute. Țintă: cel mult 60 de caractere.

**Gata când:** trec cel puțin 25 de scenarii în tabelul de teste, în ambele limbi, inclusiv „Cu 4°C mai rece ca ieri, plouă după 17:00”.

### Faza 4: Ecranul principal
- [x] Temă: culori light și dark, un font cu ă â î ș ț, cifre de lățime egală, gradient după 5 grupe de vreme × 4 momente ale zilei, cu tranziție lentă.
- [x] Ordinea: oraș → banner de avertizare (doar dacă există) → temperatură → rezumat → 24 de ore → zilele → carduri pe 2 coloane.
- [x] Stări complete: încărcare, offline cu ora actualizării, eroare cu reîncercare, niciun oraș ales.

**Gata când:** textul are contrast de minim 4,5:1 pe toate gradientele și ecranul arată bine în light, dark, font mărit la 200% și ecran îngust.

### Faza 5: Orașe, locație, setări → **v0.1, folosibilă zilnic**
- [x] Căutare, favorite, reordonare, ștergere, glisare între orașe.
- [x] **Locația curentă nu blochează ecranul.** Se afișează imediat ultimul loc salvat, iar căutarea rulează separat:
  1. `LocationManagerCompat.getCurrentLocation` cu `FUSED_PROVIDER` pe Android 12+, dacă există; altfel `NETWORK_PROVIDER`.
  2. Limită totală de 8 secunde. Apoi `getLastKnownLocation`, dacă are sub 2 ore.
  3. Dacă tot nu există: rămâne ultimul loc salvat, cu mesaj scurt și buton de căutare manuală.
- [x] **Coordonate → județ**, offline: `CountyLocator` caută punctul în poligoanele geoBoundaries, cărora li se atașează codul NUTS3 după nume. Se folosește și pentru orașele căutate, nu doar pentru GPS.
- [x] Un punct din România aflat la cel mult 5 km în afara poligoanelor (litoral, graniță) primește cel mai apropiat județ. Dacă țara nu e cunoscută, nu se ghicește.
- [x] **Coordonate → nume de oraș:** `Geocoder` din Android, cu limită de 5 secunde, apoi numele județului, apoi „Locația curentă”. Rezultatul se salvează. Fără Nominatim sau BigDataCloud, ca locația să nu ajungă la încă un serviciu.
- [x] Setări: limbă, temă, unități (°C/°F, km/h, m/s, mph, hPa/mmHg), model meteo cu o explicație scurtă.
- [x] Limba `en` se setează explicit la prima pornire; altfel, un telefon în română ar porni aplicația în română.

**Gata când:** aplicația merge complet cu permisiunea refuzată, cu locația telefonului oprită și fără `Geocoder`; căutarea locației se termină mereu în 8 secunde; testele `CountyLocator` trec pentru București, Voluntari, Otopeni, Mangalia, Sulina, Giurgiu, Orșova, Sofia și Chișinău; limba se schimbă fără repornire manuală.

### Faza 6: Detalii și grafice
- [x] Carduri: precipitații, vânt și rafale, UV, umiditate și punct de rouă, presiune, vizibilitate, calitatea aerului, polen, soare, lună.
- [x] La tap: grafic pe 24 de ore și pe zile, cu valoarea exactă la atingere.
- [x] Un card fără date dispare. Nu afișează „0” în locul lipsei.

**Gata când:** graficele pot fi citite și cu TalkBack și valorile coincid cu răspunsul API.

### Faza 7: Avertizări oficiale
- [x] Meteoalarm: `https://feeds.meteoalarm.org/api/v1/warnings/feeds-romania`. Nivelul 2 = galben, 3 = portocaliu, 4 = roșu.
- [x] Potrivirea se face după codul NUTS3 dat de `CountyLocator` (Faza 5), nu după numele județului. O zonă cu cod necunoscut se ignoră și se notează în log.
- [x] Bannerul arată codul, fenomenul, județul și intervalul. La tap: textul integral, sursa și ora emiterii.
- [x] Dacă sursa nu răspunde, apare „avertizări indisponibile”, nu „nicio avertizare”.
- [ ] **[TU]** La prima avertizare ANM reală, compară textul din aplicație cu cel de pe meteoalarm.org. În decembrie 2026 feedul României era gol, iar arhiva are doar varianta Atom, fără textul integral.

**Gata când:** testele acoperă avertizare activă, viitoare, expirată, anulată, din alt județ și două simultan. Exemple reale: feedul viu al unei țări cu avertizări și arhiva web.archive.org pentru România (iunie 2025, ianuarie 2026).

### Faza 8: Widget și notificări → **v0.5**
- [x] Widget Glance în 2 mărimi: temperatură + pictogramă; temperatură + rezumat + orele următoare. Actualizare la circa o oră.
- [x] Alegere în setări: oraș fixat sau ultima locație cunoscută. Widgetul și notificarea arată mereu numele orașului; tap pe widget deschide aplicația și actualizează locația.
- [x] Notificare de dimineață cu rezumatul, la ora aleasă (implicit 07:00, poate întârzia câteva minute). *(Două alarme inexacte: una cu fereastră de 10 minute și una care sună și în somn profund.)*
- [x] Alerte cu praguri reglabile: ploaie, îngheț, vânt. Avertizările oficiale au canal separat.
- [x] Același eveniment anunță o singură dată. Liniște 22–07, cu excepția codului portocaliu și roșu.
- [x] Permisiunea de notificări se cere doar când pornești prima notificare.

- [ ] **[TU]** Confirmă rezumatul de dimineață 3 zile la rând, pe telefonul tău.

**Gata când:** funcționează după repornirea telefonului și în limba aleasă, iar **[TU]** ai confirmat 3 dimineți la rând. *(Repornirea și ambele limbi sunt verificate pe emulatorul cu Android 16.)*

### Faza 9: Radar
- [x] Hartă MapLibre + OpenFreeMap (light/dark) și ultimele 2 ore de radar, cu redare și ora cadrului. *(Varianta `android-sdk-opengl` a aceleiași versiuni: mai mică și merge și fără Vulkan. Permisiunile ei pentru locație precisă și Wi-Fi sunt scoase din manifest.)*
- [x] Sursă limitată la zoom 7. Peste, RainViewer trimite o imagine cu „Zoom Level Not Supported”.
- [x] Tile-uri de 512 px, ultimul cadru primul, celelalte treptat, sub 100 de cereri pe minut. *(Cel mult 90, din care 78 pentru încărcarea din fundal.)*
- [x] Radarul stă în spatele unei interfețe `RadarSource`, ca să poată fi înlocuit.

**Gata când:** redarea nu depășește limita, iar lipsa radarului nu afectează restul aplicației.

### Faza 10: Finisare și lansare → **v1.0**
- [x] TalkBack, zone de atingere de 48 dp, R8, profil de pornire, pictogramă adaptivă și monocromă.
- [x] Verificarea de versiune nouă: cel mult o dată pe zi, doar un anunț care deschide pagina GitHub Release în browser.
- [x] About: surse și licențe (inclusiv geoBoundaries), date trimise și cui (inclusiv `Geocoder`-ul telefonului), „nu folosi aplicația pentru decizii de siguranță”.
- [x] README cu capturi, instalare și build; `CONTRIBUTING.md`, `CHANGELOG.md`, șabloane de issue.
- [ ] **[TU]** Generează cheia de semnare și păstreaz-o în două locuri. Dacă o pierzi, prietenii nu mai pot actualiza aplicația.
- [ ] **[TU]** Creează contul Google limitat, înregistrează ID-ul și amprenta SHA-256 a cheii, apoi invită prietenii.
- [ ] **[TU]** Pune cheia și parolele în GitHub Secrets.
- [x] La tag `v*`, GitHub Actions construiește APK-ul semnat și îl publică împreună cu suma SHA-256. *(Configurat în `app/build.gradle.kts` și `.github/workflows/release.yml`; intră în acțiune după ce pui secretele pe GitHub și împingi primul tag.)*

**Gata când:** un prieten instalează v1.0 de pe GitHub, apoi trece la v1.0.1 fără să piardă orașele salvate.

## După v1.0, opțional

- [ ] **[TU]** Întreabă ANM dacă feedul nowcasting poate fi folosit. Nimic din v1 nu depinde de răspuns.
- [ ] Cu acord: `https://www.meteoromania.ro/avertizari-nowcasting-xml.php`, potrivit după județ **și** localitate, cu ora României. Potrivirea ignoră diacriticele și diferența ş/ș. O culoare necunoscută se afișează neutru.

## Verificare generală

La fiecare fază:
```powershell
./gradlew :domain:test testDebugUnitTest lintDebug assembleDebug
```
```powershell
./gradlew installDebug
```
- **Pe telefon:** pornire curată, mod avion, light și dark, engleză și română, locație refuzată.
- **Comparație:** temperatura și ploaia din aplicație față de open-meteo.com, pentru același oraș și model.
- **Emulator:** Android 8 (minSdk) și versiunea din targetSdk (37 la setul A, 36 la setul B), la fazele 5, 8 și 10.

## Riscuri

- **RainViewer** și-a redus deja serviciul gratuit și poate continua. De aceea radarul e ultimul și izolat.
- **Telefoanele Xiaomi, Oppo, Samsung** pot opri actualizările în fundal. Setările vor avea un ghid scurt.
- **Regulile Google din 2027** nu au încă o dată exactă pentru România. Reverifică pagina înainte de faza 10.
- **Versiunile** nu au fost construite încă. Faza 1 le confirmă, cu setul B ca ieșire.
- **Fără nowcasting ANM**, furtunile și ceața din următoarele ore pot scăpa. Radarul arată doar trecutul și numai când îl deschizi, iar alertele pe praguri depind de prognoza orară, deci compensează doar parțial.
- **Lângă granița dintre județe**, locația aproximativă poate alege județul vecin. De aceea bannerul scrie județul.
