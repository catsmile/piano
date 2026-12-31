# M-VAVE SMK25V2 (SMK-25 Black) — Пэд-Лаб и заметки

**Скачать APK:** [страница загрузки](https://catsmile.github.io/piano/) · [прямая ссылка](https://github.com/catsmile/piano/releases/latest/download/pianolab-kid.apk)  
**Репозиторий:** https://github.com/catsmile/piano

Дата: 2026-12-30 (обновлено 2026-12-31).

## Что за устройство

- M-VAVE / SINCO **SMK25V2** (на коробке/сайте — SMK-25 Black), чёрный корпус, 25 полноразмерных скоростных клавиш, 8 RGB-пэдов (velocity + aftertouch), 8 бесконечных энкодеров, 2 сенсорные полосы (Pitch/Mod), OLED, USB, 1/4" джек педали, BLE MIDI, батарея 2000 мА·ч.
- USB: `VID_4353&PID_4B4D`, bcdDevice 0100. В Windows виден как USB Audio/MIDI «SMK25» с тремя парами портов: `SMK25`, `MIDIIN2/OUT2`, `MIDIIN3/OUT3`.
- MidiSuite 2.0.2 показывает устройство как **SMK25**, версия прошивки в углу — **v131**.
- M-UPGRADE v3.12.2410 определяет устройство как **SMK25V2**, `Current firmware 131`.

## Прошивка

- Установлена **v131 (1.31)**.
- На официальном download.html для SMK25V2 есть только **Mobile Firmware V200 (2026-12-16)** — в разделе для приложения **SincoOTA** (Android/iOS). Новое в V200: dual-Bluetooth (управление через приложение + отдельное подключение к внешним BLE-устройствам), переключение BLE Central/Peripheral, кастомные скрипты.
- В разделе **PC Firmware** для SMK25V2 ничего нет.
- Попытка выбрать `SMK25V2_200.fwsc` в M-UPGRADE даёт ошибку `Invalid OTA firmware: missing or incomplete model, version, or metadata` — это формат SincoOTA, не M-UPGRADE. **Прошивка не обновлялась**, устройство осталось на 1.31.
- Обновить до V200 можно только через SincoOTA на телефоне (APK: `https://resource.m-vave.com/software/app/SincoOTA.apk`, 6.9 МБ). Устройство при этом подключается к телефону по USB OTG или BLE.

## Подключение

1. **USB** (сейчас): plug-and-play, Windows видит MIDI-порты без драйверов. Одновременно заряжается.
2. **BLE MIDI**: зажать кнопку BT на клавиатуре. Windows 10/11 — нужен Bluetooth 5.0 и утилита **Sinco Connector** (BT MIDI Connector, Win10/11) с сайта; macOS — напрямую через Audio MIDI Setup; iOS/Android — в приложениях с BLE MIDI (GarageBand, FL Studio Mobile и т.п.).
3. **1/4" джек (Sustain)**: в MidiSuite → вкладка **Glob → Port** переключить `Pedal` → `MIDI OUT`. После этого джек работает как MIDI OUT для железа (нужен переходник 6,35 мм → 5-pin MIDI), по мануалу.
4. **Беспроводные адаптеры A/B** M-VAVE (продаются отдельно): B — в USB компа, A — в MIDI IN синтезатора.
5. **Телефон/планшет**: USB-C OTG (USB MIDI class-compliant) или BLE.

## MidiSuite 2.0.2 (десктоп)

Редактирование: пэды (Note/CC/Program Change, канал, min/max velocity, цвет, aftertouch), энкодеры 1–16 (CC/aftertouch/pitch), пэды 1–16, полосы Pitch/Mod, Pedal (Switch/Continuous, CC, Up/Down), Transport, Pad Calibration Mode; Arp (Mode, Octave, Gate, Swing, Latch, Time, Sync, Tempo), SC/CH (Smart Scale/Chord), Glob (Pad Curve, Key Curve, Pitch Step 128, Aftertouch on/off, Port: Pedal/MIDI OUT), Presets. Вкладка Knob 1–4 по умолчанию: Pad 1–4 = ноты E2(40), F2(41), F#2(42), G2(43) на канале 10.

## Piano Lab (этот проект)

`index.html` + `serve.py` + `start.cmd` — локальный Web MIDI/Web Audio полигон:
- **Два канала MIDI:** основной — локальный **WebSocket-мост** из `serve.py` (порт 8908): `mido`/`rtmidi` слушает все MIDI-входы SMK25 на ПК и шлёт события в страницу, поэтому клавиатура работает в любом браузере (включая встроенный браузер OpenCode) **без разрешений Web MIDI**. Если мост недоступен — через 0.7 с включается обычный Web MIDI с кнопкой «Подключить MIDI» и запросом разрешения (Chrome/Edge, все SMK-порты).
- Клавиатура C2–C7 (61 клавиша), подсветка активных нот, «MIDI-поток», пэды (ноты 36–43) и контроллеры (CC, bend, aftertouch).
- Синтезатор Web Audio: тембры **Пианино** (по умолчанию; физмодель: негармонические обертоны, две струны, молоточек, демпфер, стереопанорама, свёрточный зал, педаль CC64), Электро-пиано, Орган, Синт-лид, Пэд; velocity, sustain, pitch bend ±2 полутона.
- Баннер-подсказка: звук разблокируется первым кликом/клавишей (autoplay-политика браузеров), подсказка исчезает; клавиатура ПК (`A W S E D F T G Y H U J K O L P ; '`, октава `Z`/`X`) работает и после выбора тембра/громкости.
- Запись/воспроизведение/экспорт `.mid`, демо-аккорды; состояние нажатых клавиш — множества по источникам (не залипают).
- `serve.py` отдаёт статику без кэша (`no-store`), `/__selftest_midi` проигрывает тестовые ноты через мост (проверка канала).
- Запуск: `start.cmd` (поднимает скрытый `serve.py` из `.venv` или `py -3.13`, открывает `http://127.0.0.1:8907/index.html`). Зависимости моста: `pip install -r requirements.txt` (mido, python-rtmidi, websockets). Проверено: мост видит `SMK25 0, MIDIIN2 (SMK25) 1, MIDIIN3 (SMK25) 2`; в Edge и в браузере OpenCode тестовые ноты приходят, клавиши подсвечиваются.

## Android-приложение «Пэд-Лаб» (`phone-app/`, APK `pianolab-kid.apk`)

Нативное приложение (Kotlin, WebView + Web Audio, BLE MIDI через BluetoothGatt): телефон подключается к SMK25V2 по BLE MIDI и сам синтезирует звук. Наборы `Барабаны / Песня / Аккорды`, пэды программируются (редактор ✏️), клавиши с переключателем тембра **Пианино / Орган / Синтпоп** и «волшебными нотами» (ля-минор), кнопка «Бит» — оригинальная подложка Am–F–C–G (без сэмплов Linkin Park). Пульс-пэды звучат сразу при коротком тапе. «Пианино» — физмодель с негармоническими обертонами, двумя струнами, молоточком, демпфером, педалью CC64 и свёрточным залом. APK v1.1 2026-12-31 (2 590 878 Б, SHA-256 `4402008F…C704017`): физмодель пианино, CSS-fallback для старых WebView, Web MIDI слушает все SMK-порты, MIDI-лог по тапу на нижнюю подпись, исправлено залипание клавиш. Сборка: `JAVA_HOME=...jdk-21`, `phone-app\gradlew.bat testDebugUnitTest assembleDebug`; 11 JUnit-тестов парсера BLE-MIDI. MidiSuite (стабильная распаковка): `tools\MidiSuite\Midi Suite\Midi Suite.exe`. Подробности — `phone-app/README.md`.

## Приложения

- Синтезаторы (Windows, бесплатно): Surge XT (surge-synthesizer.github.io), Vital (vital.audio), Dexed (asb2m10.github.io/dexed).
- DAW: Reaper (reaper.fm, триал), Tracktion Waveform Free (tracktion.com/products/waveform-free), LMMS, FL Studio Demo, Ableton Live Lite.
- Обучение/ноты: Synthesia (synthesiagame.com), MuseScore 4 (musescore.org), Piano Booster.
- MIDI-утилиты: MIDI-OX (midiox.com), VMPK (vmpk.sourceforge.io).
- Мобильные: SincoOTA (прошивка), Midi Suite (редактор), GarageBand (iOS), Koala Sampler (koalasampler.com), FL Studio Mobile, n-Track.
