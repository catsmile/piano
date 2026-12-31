"""Локальный сервер Piano Lab.

- http://127.0.0.1:8907/index.html  — статика без кэша (Web MIDI / Web Audio)
- ws://127.0.0.1:8908               — MIDI-мост: все входящие MIDI-сообщения с ПК
  (включая физическую клавиатуру) уходят в открытую страницу JSON-ом.
- GET /__selftest_midi              — проиграть тестовые ноты через мост (для проверки).

Запуск: .venv\\Scripts\\python.exe serve.py  (или py -3.13 serve.py)
Зависимости: mido, python-rtmidi, websockets  (см. requirements.txt).
"""
import asyncio
import http.server
import json
import os
import re
import socketserver
import threading
import time

PORT = 8907
WS_PORT = 8908
ROOT = os.path.dirname(os.path.abspath(__file__))

HTTP_THREAD = None
WS_LOOP = None
WS_CLIENTS = set()
MIDI_PORTS = []
MIDI_INPUTS = []  # ВАЖНО: держим ссылки на открытые порты mido, иначе они собираются GC и закрываются
MIDI_ERROR = ""
MIDI_RX_COUNT = 0
MIDI_LAST = []

try:
    import mido
except Exception as exc:  # pragma: no cover
    mido = None
    MIDI_ERROR = f"mido: {exc}"

try:
    from websockets.asyncio.server import serve as ws_serve
except Exception as exc:  # pragma: no cover
    ws_serve = None
    MIDI_ERROR = (MIDI_ERROR + "; " if MIDI_ERROR else "") + f"websockets: {exc}"

_last_sent = {}


def _on_midi(msg, port_name=""):
    """Колбэк mido (поток rtmidi): пересылаем канальные сообщения в WebSocket-клиенты."""
    global MIDI_RX_COUNT, MIDI_LAST
    try:
        if WS_LOOP is None:
            return
        if msg.is_meta or msg.type in (
            "clock", "active_sensing", "songpos", "song_select", "tune_request", "reset", "sysex"
        ):
            return
        raw = [int(b) & 0xFF for b in msg.bytes()]
        if len(raw) < 2:
            return
        key = bytes(raw)
        now = time.monotonic()
        if now - _last_sent.get(key, 0.0) < 0.004:  # дедуп эха между портами
            return
        _last_sent[key] = now
        MIDI_RX_COUNT += 1
        MIDI_LAST[:] = [port_name, raw]
        payload = json.dumps({"type": "midi", "data": raw})
        asyncio.run_coroutine_threadsafe(_broadcast_text(payload), WS_LOOP)
    except Exception:
        pass


async def _broadcast_text(payload):
    for ws in list(WS_CLIENTS):
        try:
            await ws.send(payload)
        except Exception:
            WS_CLIENTS.discard(ws)


def _close_midi_inputs():
    for port in MIDI_INPUTS:
        try:
            port.close()
        except Exception:
            pass
    MIDI_INPUTS.clear()
    MIDI_PORTS.clear()


def _open_midi_inputs():
    global MIDI_PORTS, MIDI_ERROR
    if mido is None:
        return
    try:
        names = list(mido.get_input_names())
    except Exception as exc:
        MIDI_ERROR = f"get_input_names: {exc}"
        return
    # Сначала порты SMK / M-VAVE; если таких нет — открываем все MIDI-входы
    matched = [n for n in names if re.search(r"smk|m-vave|pianolab", n, re.I)]
    targets = matched if matched else names
    for name in targets:
        try:
            # ВАЖНО: сохраняем объект порта в MIDI_INPUTS — без ссылки mido-порт закрывается сборщиком мусора
            port = mido.open_input(name, callback=lambda msg, _name=name: _on_midi(msg, _name))
            MIDI_INPUTS.append(port)
            MIDI_PORTS.append(name)
        except Exception as exc:
            MIDI_ERROR = f"{name}: {exc}"
    if MIDI_INPUTS:
        MIDI_ERROR = ""


def _reopen_midi_inputs():
    global MIDI_RX_COUNT, MIDI_LAST
    try:
        _close_midi_inputs()
        _open_midi_inputs()
        MIDI_RX_COUNT = 0
        MIDI_LAST = []
        if WS_LOOP is not None:
            payload = json.dumps({
                "type": "hello",
                "ports": MIDI_PORTS,
                "midiReady": bool(MIDI_PORTS),
                "error": MIDI_ERROR,
            })
            asyncio.run_coroutine_threadsafe(_broadcast_text(payload), WS_LOOP)
    except Exception:
        pass


def _midi_watchdog():
    """Следит за горячим подключением клавиатуры: при смене списка портов переоткрывает их."""
    last_names = None
    while True:
        time.sleep(2.0)
        try:
            names = tuple(mido.get_input_names()) if mido is not None else ()
        except Exception:
            continue
        if last_names is None:
            last_names = names
            continue
        if names != last_names:
            last_names = names
            _reopen_midi_inputs()


async def _ws_handler(websocket):
    WS_CLIENTS.add(websocket)
    try:
        await websocket.send(json.dumps({
            "type": "hello",
            "ports": MIDI_PORTS,
            "midiReady": bool(MIDI_PORTS),
            "error": MIDI_ERROR,
        }))
        async for _ in websocket:
            pass
    except Exception:
        pass
    finally:
        WS_CLIENTS.discard(websocket)


async def _selftest_sequence():
    # C4 — E4 — G4 — C5 аккордом, через мост
    notes = [60, 64, 67, 72]
    for n in notes:
        await _broadcast_text(json.dumps({"type": "midi", "data": [0x90, n, 100]}))
        await asyncio.sleep(0.18)
    await asyncio.sleep(0.25)
    for n in notes:
        await _broadcast_text(json.dumps({"type": "midi", "data": [0x80, n, 0]}))


class Handler(http.server.SimpleHTTPRequestHandler):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=ROOT, **kwargs)

    def end_headers(self):
        self.send_header("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0")
        self.send_header("Pragma", "no-cache")
        self.send_header("Expires", "0")
        super().end_headers()

    def do_GET(self):
        path = self.path.split("?", 1)[0]
        if path == "/__midi_debug":
            body = json.dumps({
                "ports": MIDI_PORTS,
                "openPorts": len(MIDI_INPUTS),
                "rxCount": MIDI_RX_COUNT,
                "last": MIDI_LAST,
                "error": MIDI_ERROR,
            }).encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)
            return
        if path == "/__selftest_midi":
            if WS_LOOP is not None:
                asyncio.run_coroutine_threadsafe(_selftest_sequence(), WS_LOOP)
            body = json.dumps({"ok": True, "ports": MIDI_PORTS}).encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)
            return
        super().do_GET()

    def log_message(self, *args):
        pass


class Server(socketserver.ThreadingTCPServer):
    allow_reuse_address = True
    daemon_threads = True


def _serve_http():
    with Server(("127.0.0.1", PORT), Handler) as httpd:
        httpd.serve_forever()


async def _main_async():
    global WS_LOOP
    WS_LOOP = asyncio.get_running_loop()
    _open_midi_inputs()
    if ws_serve is None:
        print("WebSocket-мост недоступен: не установлен пакет websockets")
        await asyncio.Future()
    async with ws_serve(_ws_handler, "127.0.0.1", WS_PORT, max_size=65536):
        print(f"Piano Lab: http://127.0.0.1:{PORT}/index.html")
        print(f"MIDI-мост: ws://127.0.0.1:{WS_PORT}  порты: {MIDI_PORTS or 'нет'}"
              + (f"  ({MIDI_ERROR})" if MIDI_ERROR else ""))
        await asyncio.Future()


def main():
    threading.Thread(target=_serve_http, daemon=True).start()
    threading.Thread(target=_midi_watchdog, daemon=True).start()
    asyncio.run(_main_async())


if __name__ == "__main__":
    main()
