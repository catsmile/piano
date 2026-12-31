import mido, time, os, sys
log = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'midi_watch.log')
log = r'C:\_Projects\piano\midi_watch.log'
def w(line):
    with open(log, 'a', encoding='utf-8') as f:
        f.write(line + '\n')
names = [n for n in mido.get_input_names() if 'SMK' in n or 'MIDI' in n]
w(f"=== start {time.strftime('%Y-%m-%d %H:%M:%S')} ports={names}")
ports = []
def cb(msg, name):
    w(f"{time.strftime('%H:%M:%S')} [{name}] {msg}")
for n in names:
    try:
        p = mido.open_input(n, callback=lambda m, _n=n: cb(m, _n))
        ports.append(p)
    except Exception as e:
        w(f"open err {n}: {e}")
end = time.time() + 900  # 15 минут
last_names = tuple(names)
while time.time() < end:
    time.sleep(2)
    try:
        cur = tuple(mido.get_input_names())
    except Exception:
        continue
    if cur != last_names:
        last_names = cur
        w(f"=== ports changed {time.strftime('%H:%M:%S')} {cur}")
        for p in ports:
            try: p.close()
            except Exception: pass
        ports = []
        for n in cur:
            if 'SMK' in n or 'MIDI' in n:
                try:
                    p = mido.open_input(n, callback=lambda m, _n=n: cb(m, _n))
                    ports.append(p)
                except Exception as e:
                    w(f"open err {n}: {e}")
for p in ports:
    try: p.close()
    except Exception: pass
w("=== end")
