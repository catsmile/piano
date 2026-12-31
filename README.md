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

## Локальная веб-версия: детское приложение «Пэд-Лаб» (`index.html`)

Корневая страница `http://127.0.0.1:8907/index.html` — это то же детское приложение, что в APK, но работающее в браузере:
- интерфейс «Пэд-Лаб»: 8 пэдов, наборы «Барабаны / Песня / Аккорды / Numb», программирование пэдов (✏️), 25 клавиш, «Волшебные ноты», «Бит»; набор **🎵 Numb** — вступление Linkin Park (110 BPM, F#m–D–A–E): пэд 1 — синт-хук с эхом целиком (C# E C# F# A G# … C# E C# A G# E; тап — один проход, держишь — повторяется), пэды 2–3 — половинки хука, пэд 4 — струнные аккорды на 4 такта, пэды 5–8 — струнные F#m / D / A / E по одному; «Бит» в этом наборе играет хук + струнные + барабаны + бас в сетке тактов (хук с затакта), подписи аккордов меняются на F#m D A E;
- тембр **Пианино** — настоящие сэмплы **Salamander Grand Piano** (9 опорных нот C3–C5, `piano_samples.js`, лицензия CC BY 3.0, Alexander Holm); тембр **Гитара** — сэмплы открытых струн электрогитары (E2 A2 D3 G3 B3 E4, `guitar_samples.js`, из `Tonejs/audio`/Berklee), которые питч-шифтятся по нотам, зацикливаются на время удержания и идут через перегруз `WaveShaper` + кабинетный фильтр; орган и синтпоп — синтез;
- **MIDI по локальному мосту**: `serve.py` (порт 8907, без кэша) + WebSocket-мост `ws://127.0.0.1:8908` (`mido`/`rtmidi` слушает `SMK25 0`, `MIDIIN2`, `MIDIIN3` и шлёт сообщения в страницу). Работает в любом браузере, включая встроенный браузер OpenCode, **без разрешений Web MIDI**; статус — `✅ MIDI-мост: SMK25`. В браузере без моста / на GitHub Pages остаётся обычный Web MIDI (кнопка «Подключить MIDI»);
- в Android-приложении тот же `kid.html` использует нативный BLE MIDI (`PianoBridge`), мост в браузере не нужен;
- `/__selftest_midi` — проиграть тестовые ноты через мост (проверка канала);
- `pianolab.html` — прежний «взрослый» Piano Lab (61 клавиша, запись/экспорт `.mid`, контроллеры и т.д.), открывается по `http://127.0.0.1:8907/pianolab.html`.

Запуск: `start.cmd` — поднимает скрытый `serve.py` (из `.venv` или `py -3.13`) и открывает `http://127.0.0.1:8907/index.html`. Зависимости моста: `pip install -r requirements.txt` (mido, python-rtmidi, websockets; `.venv` локальный, в git не входит). Проверено: без разрешений Web MIDI (OpenCode-браузер и чистый профиль Edge) мост отдаёт `SMK25 0 +2`; тестовые ноты подсвечивают клавиши и пишутся в MIDI-лог; пианино играет сэмплами (1 `AudioBufferSource`, 0 осцилляторов).

## Android-приложение «Пэд-Лаб» (`phone-app/`, APK `pianolab-kid.apk`)

Нативное приложение (Kotlin, WebView + Web Audio, BLE MIDI через BluetoothGatt): телефон подключается к SMK25V2 по BLE MIDI и сам синтезирует звук. Наборы `Барабаны / Песня / Аккорды`, пэды программируются (редактор ✏️), клавиши с переключателем тембра **Пианино / Орган / Синтпоп / Гитара (электрогитара с перегрузом)** и «волшебными нотами» (ля-минор), кнопка «Бит» — оригинальная подложка Am–F–C–G (без сэмплов Linkin Park). Пульс-пэды звучат сразу при коротком тапе. «Пианино» — настоящие сэмплы Salamander Grand Piano (9 нот C3–C5, CC BY 3.0) + физмодель как фолбэк до загрузки; педаль CC64 и зал сохранены. APK v1.9 2026-12-31 (3 417 088 Б, SHA-256 `D623F2FE…0153741`): новый набор пэдов **🎵 Numb** — вступление Linkin Park на синтезе (хук C# E C# F# A G# / C# E C# A G# E с эхом, F#m–D–A–E, пэды 1–8, «Бит» с барабанами и басом), без сэмплов LP; гитара на сэмплах Distortion Guitar (GeneralUser GS), сэмплированное пианино, CSS-fallback для старых WebView, все SMK-порты, MIDI-лог, исправлено залипание клавиш. Сборка: `JAVA_HOME=...jdk-21`, `phone-app\gradlew.bat testDebugUnitTest assembleDebug`; 11 JUnit-тестов парсера BLE-MIDI. MidiSuite (стабильная распаковка): `tools\MidiSuite\Midi Suite\Midi Suite.exe`. Подробности — `phone-app/README.md`.

## Приложения

- Синтезаторы (Windows, бесплатно): Surge XT (surge-synthesizer.github.io), Vital (vital.audio), Dexed (asb2m10.github.io/dexed).
- DAW: Reaper (reaper.fm, триал), Tracktion Waveform Free (tracktion.com/products/waveform-free), LMMS, FL Studio Demo, Ableton Live Lite.
- Обучение/ноты: Synthesia (synthesiagame.com), MuseScore 4 (musescore.org), Piano Booster.
- MIDI-утилиты: MIDI-OX (midiox.com), VMPK (vmpk.sourceforge.io).
- Мобильные: SincoOTA (прошивка), Midi Suite (редактор), GarageBand (iOS), Koala Sampler (koalasampler.com), FL Studio Mobile, n-Track.
