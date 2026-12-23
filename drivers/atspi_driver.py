# AT-SPI driver for ui_test.adapters.atspi: line-delimited EDN over stdio,
# pyatspi on the other side. Verbs: :find {:role :name :test-id}, :invoke
# {:id :action :text :value}, :read {:id :what}. A tiny EDN reader/writer
# keeps the dependency at zero.
import sys

def edn_read(s):
    i = 0
    def skip():
        nonlocal i
        while i < len(s) and s[i] in " \t,": i += 1
    def parse():
        nonlocal i
        skip()
        c = s[i]
        if c == "{":
            i += 1; m = {}
            while True:
                skip()
                if s[i] == "}": i += 1; return m
                k = parse()
                v = parse(); m[k] = v
                skip()
                if s[i] == ",": i += 1
        if c == "[":
            i += 1; v = []
            while True:
                skip()
                if s[i] == "]": i += 1; return v
                v.append(parse()); skip()
                if s[i] == ",": i += 1
        if c == '"':
            i += 1; out = []
            while s[i] != '"':
                out.append(s[i]); i += 1
            i += 1; return "".join(out)
        if s[i:i+4] == "true": i += 4; return True
        if s[i:i+5] == "false": i += 5; return False
        if s[i:i+3] == "nil": i += 3; return None
        if c == ":":
            i += 1; j = i
            while j < len(s) and (s[j].isalnum() or s[j] in "-_*/?!=<>"): j += 1
            k = s[i:j]; i = j; return ":" + k
        j = i
        while j < len(s) and (s[j].isdigit() or s[j] in ".-eE+"): j += 1
        n = s[i:j]; i = j
        return float(n) if "." in n or "e" in n or "E" in n else int(n)
    return parse()

def edn_write(x):
    if x is None: return "nil"
    if x is True: return "true"
    if x is False: return "false"
    if isinstance(x, str): return '"' + x.replace("\\", "\\\\").replace('"', '\\"') + '"'
    if isinstance(x, (int, float)): return repr(x)
    if isinstance(x, list): return "[" + " ".join(edn_write(v) for v in x) + "]"
    if isinstance(x, dict): return "{" + " ".join(":" + k + " " + edn_write(v) for k, v in x.items()) + "}"
    raise TypeError(x)

def walk(acc):
    yield acc
    for i in range(acc.get_child_count()):
        yield from walk(acc.get_child_at_index(i))

def find(args):
    import pyatspi
    desktop = pyatspi.Registry.getDesktop(0)
    for acc in walk(desktop):
        if acc is None: continue
        if args.get(":role") and acc.get_role_name() != args[":role"]: continue
        if args.get(":name") and acc.get_name() != args[":name"]: continue
        if args.get(":test-id"):
            attrs = acc.get_attributes() or {}
            if attrs.get("test-id", attrs.get("testid")) != args[":test-id"]: continue
        return acc
    return None

CACHE = []

def main():
    for line in sys.stdin:
        line = line.strip()
        if not line: continue
        msg = edn_read(line)
        verb, args = (msg[":verb"] or "").lstrip(":"), msg[":args"] or {}
        try:
            if verb == "find":
                acc = find(args)
                if acc is None: r = {"found": False}
                else:
                    CACHE.append(acc)
                    st = None
                    try: st = acc.get_state()
                    except Exception: st = None
                    r = {"found": True, "handle": len(CACHE) - 1,
                         "name": acc.get_name(), "role": acc.get_role_name(),
                         "state": [] if (st is None or st.contains(pyatspi.STATE_ENABLED)) else ["disabled"]}
            elif verb == "invoke":
                acc = CACHE[args[":handle"]]
                act = acc.get_action()
                if act is None: raise RuntimeError("no action")
                act.do_action(0)
                r = {"ok": True}
            elif verb == "read":
                acc = CACHE[args[":handle"]]
                what = args[":what"]
                if what == ":text": r = {"text": acc.get_name()}
                elif what == ":value": r = {"value": acc.get_text() if hasattr(acc, "get_text") else acc.get_name()}
                else: r = {"state": [str(s) for s in acc.get_state()]}
            elif verb == "visible":
                tgt = args.get(":target", args)
                r = {"visible": find(tgt) is not None}
            elif verb == "screenshot":
                path = args[":path"]
                from gi.repository import Gdk
                scr = Gdk.Screen.get_default()
                root = scr.get_root_window()
                pb = Gdk.pixbuf_get_from_window(root, 0, 0, root.get_width(), root.get_height())
                pb.savev(path, "png", [], [])
                r = {"path": path}
            else:
                raise RuntimeError("unknown verb " + verb)
        except Exception as e:
            sys.stdout.write(edn_write({"id": msg[":id"], "error": str(e)}) + "\n")
        else:
            sys.stdout.write(edn_write({"id": msg[":id"], "result": r}) + "\n")
        sys.stdout.flush()

main()
