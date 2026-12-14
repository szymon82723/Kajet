<div align="center">

<img src="docs/banner.svg" alt="Kajet – notatki do szkoły" width="100%"/>

### Twój zeszyt, tylko lepszy. ✨

Pisz rysikiem jak w prawdziwym zeszycie, wstawiaj tabele i zdjęcia, rysuj proste linie linijką,<br/>
a wzory zapisuj symbolami π, Δ, √ czy x². Wszystko poukładane w kolorowych przedmiotach.

[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](#-instalacja)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.3-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Compose-Material%203%20Expressive-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://m3.material.io)
[![License](https://img.shields.io/badge/licencja-Apache%202.0-blue?style=for-the-badge)](LICENSE)

</div>

---

## 📸 Jak to wygląda

<table>
  <tr>
    <td width="50%"><img src="docs/screenshots/edytor.jpg" alt="Edytor"/><p align="center"><b>Edytor</b>: kartka w kratkę, pisanie rysikiem</p></td>
    <td width="50%"><img src="docs/screenshots/home.jpg" alt="Start"/><p align="center"><b>Start</b>: przedmioty dodasz jednym dotknięciem</p></td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/screenshots/przedmioty.jpg" alt="Przedmioty"/><p align="center"><b>Przedmioty</b>: kolorowe foldery na zeszyty</p></td>
    <td width="50%"><img src="docs/screenshots/nowy-zeszyt.jpg" alt="Nowy zeszyt"/><p align="center"><b>Nowy zeszyt</b>: linie, kratka, kropki albo czysta kartka</p></td>
  </tr>
</table>

---

## 🚀 Co potrafi

| | Funkcja | Opis |
|:-:|---|---|
| ✏️ | **Pisanie rysikiem** | Grubość kreski zależy od nacisku, kreski są wygładzane. Rysik pisze, palec przewija i powiększa. |
| 🖍️ | **Zakreślacz i gumka** | Zakreślacz kładzie się pod pismem, jak na prawdziwej kartce. Gumka usuwa całe kreski. |
| ⭕ | **Lasso** | Zaznaczasz kawałek notatki, a potem go przesuwasz, kopiujesz, zmieniasz mu kolor albo usuwasz. |
| ⌨️ | **Tekst z klawiatury** | Tryb **automatyczny**: tekst sam zaczyna się na pierwszej wolnej linijce, idzie po liniach i przechodzi na kolejną stronę. Albo tryb ręczny: tekst tam, gdzie dotkniesz. |
| 📊 | **Tabele** | Wybierasz wiersze i kolumny, a nagłówek jest pogrubiony. „Dalej” na klawiaturze przechodzi do następnej komórki. |
| 🖼️ | **Zdjęcia z galerii** | Wstawiasz, przesuwasz, zmieniasz rozmiar i piszesz po nich, np. po zdjęciu tablicy z lekcji. |
| 📐 | **Linijka i ekierka** | Przesuwasz je palcem, obracasz dwoma palcami (przyciąganie co 15°), mają podziałkę w mm. Kreska przy krawędzi jest idealnie prosta. |
| π | **Symbole** | Litery greckie, cyfry rzymskie, symbole matematyczne, indeksy (x², H₂O), fizyka i chemia. |
| 🔎 | **Wyszukiwanie** | Szuka w nazwach przedmiotów i zeszytów, w tekście i w tabelach. |
| 📄 | **Eksport do PDF** | Cały zeszyt w formacie A4, gotowy do wysłania nauczycielowi albo koledze. |
| ↩️ | **Cofnij / Ponów** | Do 200 ostatnich zmian. Zapis jest automatyczny. |
| 🎨 | **Material You** | Kolory z tapety, tryb ciemny, kształty Material 3 Expressive, które zmieniają się z animacją. |

> 🔒 **Prywatność:** notatki zostają tylko na Twoim tablecie. Nie ma konta ani chmury, a aplikacja nie potrzebuje uprawnień.

---

## 📦 Instalacja

**Z kodu źródłowego** (potrzebne: Android SDK z platformą 37 i JDK 17 lub nowszy):

```bash
git clone https://github.com/szymon82723/Kajet.git
cd Kajet
./gradlew :androidApp:assembleDebug
adb install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
```

Testy:

```bash
./gradlew :shared:testAndroidHostTest
```

---

## 🛠️ Z czego jest zbudowany

- **Kotlin** + **Jetpack Compose** z **Material 3 Expressive** (`MaterialExpressiveTheme`, `MaterialShapes`, `HorizontalFloatingToolbar`, `FloatingActionButtonMenu`, `ButtonGroup`, `LoadingIndicator`)
- **Room** (SQLite): przedmioty, zeszyty i strony
- **Navigation Compose** z przejściami shared element
- Własny silnik pisma: obrys kreski z naciskiem, bufor ścieżek, przyciąganie do linijki
- Eksport PDF przez `android.graphics.pdf.PdfDocument` (ten sam kod rysowania co na ekranie)

```
androidApp/                 aktywność, manifest, ikona
shared/src/commonMain/      ekrany, edytor, baza danych, model
shared/src/androidMain/     baza na Androidzie, PDF, wybór zdjęć
```

---

<div align="center">

Zrobione z ❤️ dla wszystkich, którym kończą się zeszyty w połowie semestru.

⭐ **Jeśli Kajet Ci się przydaje, zostaw gwiazdkę!** ⭐

</div>
