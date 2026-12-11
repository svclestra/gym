# Teretana 2.0

Nadogradnja originalne Android aplikacije `rs.greencloud.teretana`. Android 8.0+; srpski jezik; nema naloga, servera, internet dozvole ni slanja podataka. Treninzi, oporavak i obroci su u privatnoj SQLite bazi. Fotografije su u privatnom direktorijumu aplikacije.

## Šta je novo

- Trening: 20 lokalnih šematskih vodiča u dve pozicije, tehnika i napomene; prethodni unos; ponavljanja i opcioni kg po seriji; tajmer pauze 60/90/120 sekundi (dok je aplikacija aktivna); beleške i fotografija sprave. Kamera vraća manju fotografiju; iz galerije se učitava veća slika, smanjena radi prostora.
- Istorija: izbor datuma, izmena i brisanje treninga; pregled sačuvanih fotografija.
- Plan: predlozi Push, Pull, noge i trup; dodir otvara konkretnu vežbu. Plan je informativan, nije zamena za rehabilitaciju.
- Dan: po datumu, unos sna, težine, vode, energije, beleške; dodavanje/izmena/brisanje obroka i dnevni zbir kcal, proteina, UH i masti. 35 generičkih namirnica sa približnim vrednostima na 100 g (nije verifikovana baza brendova). Količina u gramima; ručni unos sa deklaracije, bez prepoznavanja hrane sa fotografije. Sačuvaj oporavak pre menjanja datuma ili dodavanja obroka.
- Napredak: trening u poslednjih sedam dana, serije, ponavljanja, volumen iz evidentiranih težina, najveća evidentirana težina po vežbi i istorija oporavka. Težina bez opterećenja može ostati prazna ili 0; volumen ne računa sopstvenu telesnu masu.

## Izgradnja APK-a

Otvori folder `Teretana` u Android Studiju, sinhronizuj Gradle i izaberi Build > Build APK(s). Ili iz terminala:

```sh
./gradlew assembleDebug
```

Na Windowsu: `gradlew.bat assembleDebug`. Potrebni JDK 17, Android SDK 35 i Gradle 8.9 (wrapper je uključen). Rezultat: `app/build/outputs/apk/debug/app-debug.apk`. Za alternativnu izgradnju uključen je GitHub Actions workflow (privatni repozitorijum, Actions > Build Android APK > Run workflow). GitHub build nije izvršen ovde.

## Nadogradnja i podaci

VersionCode 2; VersionName 2.0; zadržan ID aplikacije i naziv baze `teretana.db`. Migracija SQLite v1→v2 dodaje kolone i tabele bez brisanja postojećih treninga. Android prihvata instalaciju preko stare verzije isključivo ako je novi APK potpisan istim ključem. Stari ključ nije u ovom projektu. Nemoj deinstalirati staru aplikaciju ako imaš podatke koje želiš da zadržiš. Deinstalacija briše privatnu bazu i fotografije.

## Provera

`python3 tests/check_data.py` proverava SQL migraciju na lokalnoj SQLite bazi, zbir probnih obroka i prisustvo vodiča i namirnica. Java sintaksa je proverena parserom JDK-a. Android SDK i Gradle distribucija nisu dostupni u trenutnom okruženju; pokušaj izgradnje je zaustavljen greškom mrežnog pristupa. APK nije napravljen niti je aplikacija testirana na telefonu; potrebno je proveriti interfejs, dozvole kamere i ponašanje na uređaju nakon izgradnje.
