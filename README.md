# NachtKlok

Android-wekker met rode 7-segment LED-cijfers op een zwarte achtergrond.

## Wat hij doet
- Grote rode digitale klok (met zwak zichtbare "uit"-segmenten, knipperende dubbele punt)
- Wekker met snooze, werkdagen-optie en volume dat langzaam opbouwt; werkt ook op het vergrendelscherm
- **Start vanzelf als je de lader aansluit**, alleen binnen een tijdvenster (standaard 21:00–02:00)
  - *Direct starten*, of *Eerst vragen* (melding met Ja / Nee)
  - Ligt de telefoon al aan de lader als het venster begint? Dan start hij ook
  - Optie: klok sluiten als je de lader loskoppelt
- Klok schuift elke minuut een stukje (tegen inbranden)
- **Helderheid**: veeg op de klok omhoog/omlaag, of gebruik de schuifregelaar. Onder 10% worden ook de cijfers gedimd, zodat het donkerder wordt dan het minimum van je telefoon
- **Wekkergeluid kiezen** uit de standaard wekkergeluiden van je telefoon (of je eigen geluiden die Android kent)
- **Altijd aan en zuinig**: het scherm blijft aan, maar wordt maar 1× per minuut opnieuw getekend (zonder seconden/knipperen). Zwarte achtergrond = op OLED-schermen staan die pixels echt uit
- Datum, volgende wektijd en batterij % onder de klok

Tik op de klok voor het menu (Instellingen / Sluiten). Veeg omhoog/omlaag voor helderheid.

## Downloaden

Elke push naar `main` bouwt automatisch een nieuwe APK en zet die onder **Releases**.
Vaste downloadlink (werkt zonder inloggen als de repo openbaar is):

`https://github.com/<gebruiker>/<repo>/releases/latest/download/NachtKlok.apk`

Open de link op je telefoon, tik op het bestand en sta "installeren uit onbekende bron" toe.
Nieuwe versies installeren gewoon over de oude heen.

## Eerste keer instellen op de telefoon
1. Open de app → tik op de klok → **Instellingen**
2. Sta meldingen toe
3. Voor *Direct starten*: tik op **‘Over andere apps tonen’ toestaan** en zet het aan.
   Zonder deze toestemming laat Android een app niet zelf opstarten vanuit de achtergrond.
   De klok verschijnt dan alleen vanzelf als het scherm uit of vergrendeld is, anders zie je een melding.
4. Zet **batterijoptimalisatie** uit voor NachtKlok (vooral op Samsung/Xiaomi), anders kan Android
   de lader-detectie na een tijdje stoppen.
5. Druk op **Test wekker** om te checken of het wekkerscherm goed verschijnt.

Er staat een stille melding "NachtKlok wacht op de lader". Die is nodig, omdat Android 8+ het
lader-signaal alleen doorgeeft aan apps die draaien. Je kunt die meldingscategorie in de
Android-instellingen verbergen.

Minimaal Android 8.0.
