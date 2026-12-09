# RGB BLEDOM Mobile — Android RGB LED Controller (Material 3 Expressive)

[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-3DDC84?style=flat-square&logo=android&logoColor=white)](./app/build.gradle.kts)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](./app/src/main/java/com/kulykp47/rgbbledom)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203%20Expressive-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](./app/src/main/java/com/kulykp47/rgbbledom/ui/theme/Theme.kt)
[![Bluetooth LE](https://img.shields.io/badge/Bluetooth-BLE%20GATT-0082FC?style=flat-square&logo=bluetooth&logoColor=white)](./app/src/main/java/com/kulykp47/rgbbledom/ble/BleLedManager.kt)

**[Русский](#русский) · [English](#english)**

---

## Русский

Нативное Android-приложение на **Kotlin, Jetpack Compose и Material 3 Expressive** для управления Bluetooth RGB LED-лентами на контроллерах **LEDBLE**, **Triones**, **ELK-BLEDOM**, **MELK** и совместимых BLE-контроллерах. Мобильный порт веб-проекта `rgb_bledom-1.5.0` с полной функциональностью, фоновой службой и нативным Bluetooth LE.

### Дизайн Material 3 Expressive

- **`MaterialExpressiveTheme`** с пружинной физикой анимаций **`MotionScheme.expressive()`**.
- **Морфинг-кнопка питания** (`MaterialShapes.Cookie9Sided` при включении ⇄ скруглённый квадрат при выключении) с живым свечением в цвет ленты и тактильной отдачей.
- **`SplitButtonLayout`** в шапке для быстрого поиска, поиска всех BLE-устройств и быстрого переподключения.
- **`ContainedLoadingIndicator`** (морфинг-индикатор) во время сканирования и подключения.
- **Связанные группы кнопок (`ToggleButton` + `ButtonGroupDefaults.connected*`)** для калибровки RGB, пресетов таймера и фильтров сканера.
- **Волновой индикатор прогресса (`LinearWavyProgressIndicator`)** для таймера сна и динамического цикла.
- **Динамическая палитра**, подстраивающаяся под активный цвет LED-ленты, с выбором темы (Тёмная / Светлая / Системная) и опцией системных цветов **Material You** (Android 12+).

### Возможности

- **Два режима поиска BLE-устройств:**
  - **Быстрый поиск** по популярным префиксам (`LEDBLE`, `Triones`, `ELK-BLEDOM`, `MELK`, `QHM`, `LED`) и известным LED-сервисам (`0xFFE5`, `0xFFD5`, `0xFFF0`, `0xFFE0`, `0xAE00`).
  - **Все BLE** — отображение всех ближайших BLE-устройств без фильтра по имени (с уровнем сигнала RSSI и MAC-адресом).
- **Автоопределение протокола и ручной fallback:**
  - Автоматический выбор **Профиля A (LEDBLE / Triones)** или **Профиля B (ELK-BLEDOM)** по дереву GATT.
  - Если стандартный профиль не найден — ручной выбор любой записываемой характеристики и ручное переключение протокола в консоли отладки.
- **Надёжная передача пакетов BLE:**
  - Сериализованная очередь записи GATT + троттлинг **70 мс** (leading + trailing edge) с гарантированной доставкой финального значения.
  - Автоматический выбор `WRITE_TYPE_NO_RESPONSE` с фолбэком на `WRITE_TYPE_DEFAULT`.
  - Автоматическое переподключение при неожиданном разрыве связи (через 1.5 сек) и баннер быстрого переподключения без повторного поиска.
  - Фоновый `ForegroundService` (`connectedDevice`) удерживает цикл 2 цветов и таймер сна даже при заблокированном экране (с кнопкой «Выключить» в уведомлении).
- **Управление светом и эффектами:**
  - Живой **24-диодный индикатор состояния ленты**.
  - Плавный интерактивный **Color Wheel на Canvas**, редактируемый HEX-код с копированием и RGB-индикатор.
  - Регулировка яркости (`1–100%`) и **8 быстрых пресетов** с перезаписью (по кнопке или долгим нажатием) и сбросом.
  - **Динамический цикл двух цветов (Цвет 1 ⇄ Цвет 2):** плавный косинусный переход с независимой яркостью (`1–100%`) для каждого цвета, регулировкой скорости (`0.9–18.0 сек`), кнопкой «С круга» и обменом цветов `⇄`.
  - **Избранные эффекты:** сохранение наборов (Цвет 1, Цвет 2, обе яркости, скорость) в `DataStore`. Нажатие загружает эффект в редактор **без немедленного запуска**, чтобы можно было подкорректировать параметры перед стартом.
  - **16 встроенных аппаратных режимов контроллера** (перелив, пульсация, резкая смена, стробоскоп).
- **Калибровка RGB и таймер сна:**
  - Переключение порядка каналов (`RGB`, `RBG`, `GRB`, `GBR`, `BRG`, `BGR`) с автосохранением.
  - Таймер автовыключения (`15 / 30 / 60 мин` + произвольно `1–720 мин`) с обратным отсчётом в шапке и на карточке.
- **Консоль отладки BLE (GATT & HEX):**
  - Дерево всех GATT Services и Characteristics с бейджами свойств (`read`, `write`, `writeNoResp`, `notify`, `indicate`).
  - Лог отправленных HEX-пакетов с миллисекундными метками, копированием и очисткой.
  - Ручная отправка произвольных HEX-пакетов (например, `CC 23 33` или `7E 00 04 F0 00 01 FF 00 EF`).

### Поддерживаемые протоколы BLE

#### Профиль A — LEDBLE / Triones

- **Services:** `0xFFD5` или `0xFFE5`
- **Write Characteristics:** `0xFFD9` или `0xFFE9`

| Команда | Байтовый пакет (HEX) | Примечание |
| --- | --- | --- |
| Включить | `CC 23 33` | Питание ON |
| Выключить | `CC 24 33` | Питание OFF |
| Статический цвет | `56 R G B 00 F0 AA` | Яркость применяется программным масштабированием `R, G, B` |
| Встроенный режим | `BB MODE SPEED 44` | `MODE`: `0x25..0x38`, `SPEED`: `0x01` (быстро) .. `0x1F` (медленно) |

#### Профиль B — ELK-BLEDOM

- **Service:** `0xFFF0`
- **Write Characteristic:** `0xFFF3`

| Команда | Байтовый пакет (HEX) | Примечание |
| --- | --- | --- |
| Включить | `7E 00 04 F0 00 01 FF 00 EF` | Питание ON |
| Выключить | `7E 00 04 00 00 00 FF 00 EF` | Питание OFF |
| Статический цвет | `7E 00 05 03 R G B 00 EF` | Порядок каналов учитывается автоматически |
| Яркость | `7E 00 01 VAL 00 00 00 00 EF` | `VAL`: `0x00..0x64` (`0–100%`) |
| Встроенный режим | `7E 00 03 MODE 03 00 00 00 EF` | `MODE`: `0x87..0x9C` |
| Скорость эффекта | `7E 00 02 VAL 00 00 00 00 EF` | `VAL`: `0x00..0x64` (`0–100%`) |

### Установка APK

1. Откройте раздел **[Releases](../../releases)** и скачайте файл **`RGB-BLEDOM-v1.5.0.apk`**.
2. Установите APK на Android-смартфон (Android 8.0 и выше; при необходимости разрешите установку из неизвестных источников).
3. При первом поиске выдайте разрешения на Bluetooth (на Android 12+ геолокация **не требуется** — используется флаг `neverForLocation`).

### Сборка из исходников

Требуется **JDK 17+** и **Android SDK (API 36)**:

```bash
# Запустить модульные тесты протоколов и цветоматематики
./gradlew testDebugUnitTest

# Собрать оптимизированный Release APK
./gradlew assembleRelease

# Или Debug APK
./gradlew assembleDebug
```

Готовый APK появится в `app/build/outputs/apk/release/app-release.apk`.

---

## English

A native Android application built with **Kotlin, Jetpack Compose, and Material 3 Expressive** for controlling Bluetooth RGB LED strips (**LEDBLE**, **Triones**, **ELK-BLEDOM**, **MELK**, and compatible BLE controllers). A full mobile port of the PC web controller `rgb_bledom-1.5.0` featuring native Android BLE GATT communication and background execution support.

### Material 3 Expressive Design

- **`MaterialExpressiveTheme`** powered by spring physics (**`MotionScheme.expressive()`**).
- **Morphing Power Button** (`MaterialShapes.Cookie9Sided` when ON ⇄ rounded squircle when OFF) with live LED color glow and haptic feedback.
- **`SplitButtonLayout`** in the header for Quick Scan, All BLE Devices discovery, and one-tap Quick Reconnect.
- **`ContainedLoadingIndicator`** shape-morphing loader during scanning and connecting.
- **Connected Button Groups (`ToggleButton` + `ButtonGroupDefaults.connected*`)** for RGB channel calibration, timer presets, and scanner filters.
- **Wavy Progress Indicators (`LinearWavyProgressIndicator`)** for the active sleep timer and live dual-color loop.
- **LED-Synchronized Dynamic Color Palette** that smoothly harmonizes with your active strip color, plus Dark / Light / System themes and optional Android 12+ **Material You** wallpaper colors.

### Features

- **Dual BLE Device Discovery:**
  - **Quick Scan** filtered by common LED controller prefixes (`LEDBLE`, `Triones`, `ELK-BLEDOM`, `MELK`, `QHM`, `LED`) and known LED service UUIDs (`0xFFE5`, `0xFFD5`, `0xFFF0`, `0xFFE0`, `0xAE00`).
  - **All BLE** — lists all nearby BLE devices without name filtering, displaying RSSI signal strength and MAC address.
- **Automatic Protocol Detection & Manual Fallback:**
  - Automatically inspects GATT services and selects **Profile A (LEDBLE / Triones)** or **Profile B (ELK-BLEDOM)**.
  - Manual fallback mode lets you pick any writable characteristic and override the protocol right from the Debug Console.
- **Reliable BLE Packet Delivery:**
  - Serialized GATT write queue + **70 ms** leading/trailing throttling guaranteeing final values are always delivered.
  - Prefers `WRITE_TYPE_NO_RESPONSE` with automatic fallback to `WRITE_TYPE_DEFAULT`.
  - Handles unexpected disconnects with gentle 1.5s auto-reconnect and a one-tap Quick Reconnect banner.
  - Background `ForegroundService` (`connectedDevice`) keeps dual-color ping-pong transitions and the sleep timer running even when the screen is locked (with a quick Turn Off notification action).
- **Lighting Controls & Dynamic Effects:**
  - Live **24-diode LED Strip Visualizer**.
  - Smooth interactive **Canvas Color Wheel**, editable HEX input with copy button, and live RGB readout.
  - Brightness slider (`1–100%`) and **8 Quick Presets** with overwrite (toggle mode or long-press) and reset to defaults, persisted via `DataStore`.
  - **Two-Color Dynamic Loop (Color 1 ⇄ Color 2):** smooth cosine ping-pong transition with independent per-color brightness (`1–100%`), transition speed (`0.9–18.0 s`), "From Wheel" quick copy, and swap `⇄`.
  - **Favorite Custom Effects:** save your custom pairs (Color 1, Color 2, both brightness levels, and speed). Tapping a saved favorite loads it into the editor **without auto-starting** so you can adjust parameters before pressing Start.
  - **16 Built-in Hardware Controller Modes** (fade, pulse, jump, strobe).
- **RGB Calibration & Sleep Timer:**
  - Switchable RGB channel order (`RGB`, `RBG`, `GRB`, `GBR`, `BRG`, `BGR`) persisted automatically.
  - Auto-off sleep timer (`15 / 30 / 60 min` + custom `1–720 min`) with live countdown in both the header and timer card.
- **BLE Debug Console (GATT & HEX):**
  - Interactive GATT Services & Characteristics explorer with property badges (`read`, `write`, `writeNoResp`, `notify`, `indicate`).
  - Millisecond-timestamped HEX packet log with copy & clear actions.
  - Manual raw HEX packet sender (e.g. `CC 23 33` or `7E 00 04 F0 00 01 FF 00 EF`).

### Supported BLE Protocols

#### Profile A — LEDBLE / Triones

- **Services:** `0xFFD5` or `0xFFE5`
- **Write Characteristics:** `0xFFD9` or `0xFFE9`

| Command | Byte Packet (HEX) | Notes |
| --- | --- | --- |
| Power ON | `CC 23 33` | Turns strip on |
| Power OFF | `CC 24 33` | Turns strip off |
| Static Color | `56 R G B 00 F0 AA` | Brightness applied via software scaling of `R, G, B` |
| Built-in Mode | `BB MODE SPEED 44` | `MODE`: `0x25..0x38`, `SPEED`: `0x01` (fastest) .. `0x1F` (slowest) |

#### Profile B — ELK-BLEDOM

- **Service:** `0xFFF0`
- **Write Characteristic:** `0xFFF3`

| Command | Byte Packet (HEX) | Notes |
| --- | --- | --- |
| Power ON | `7E 00 04 F0 00 01 FF 00 EF` | Turns strip on |
| Power OFF | `7E 00 04 00 00 00 FF 00 EF` | Turns strip off |
| Static Color | `7E 00 05 03 R G B 00 EF` | Respects selected RGB channel order |
| Brightness | `7E 00 01 VAL 00 00 00 00 EF` | `VAL`: `0x00..0x64` (`0–100%`) |
| Built-in Mode | `7E 00 03 MODE 03 00 00 00 EF` | `MODE`: `0x87..0x9C` |
| Effect Speed | `7E 00 02 VAL 00 00 00 00 EF` | `VAL`: `0x00..0x64` (`0–100%`) |

### Installing the APK

1. Open **[Releases](../../releases)** and download **`RGB-BLEDOM-v1.5.0.apk`**.
2. Install the APK on your Android phone (Android 8.0+ / API 26+; allow installation from unknown sources if prompted).
3. Grant Bluetooth permissions when scanning (on Android 12+, location permission is **not required** thanks to `neverForLocation`).

### Building from Source

Requires **JDK 17+** and **Android SDK (API 36)**:

```bash
# Run protocol & color math unit tests
./gradlew testDebugUnitTest

# Build R8-optimized Release APK
./gradlew assembleRelease

# Or Debug APK
./gradlew assembleDebug
```

The built APK is written to `app/build/outputs/apk/release/app-release.apk`.

### Project Structure

```text
rgb_bledom_mobile/
├── app/src/main/java/com/kulykp47/rgbbledom/
│   ├── ble/        # LedProtocols (Triones / ELK-BLEDOM), BleLedManager, LedControlService
│   ├── data/       # DataStore SettingsRepository
│   ├── model/      # Domain models & ColorMath
│   ├── state/      # LedAppController (60fps dual loop, sleep timer, BLE dispatch) & LedViewModel
│   └── ui/         # MaterialExpressiveTheme, ColorWheel, ExpressivePowerButton, 4 Compose screens
├── app/src/test/   # Unit tests for BLE packets, HEX parser, GATT detection & ColorMath
└── .github/workflows/build-apk.yml
```
