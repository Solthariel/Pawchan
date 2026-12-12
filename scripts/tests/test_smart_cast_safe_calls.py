"""Every module is built with allWarningsAsErrors, and K2 reports an unnecessary safe call (`x?.`), `x!!` or `x ?:` on a
value the compiler already knows is not null: inside `if (x != null)`, after `if (x == null) return`, inside the
arguments of `x?.let { }` / `x?.copy(...)`, or under a flag such as `val ok = x != null && ...; if (ok)`. This
approximate scanner finds those places before Gradle does. The three entries in ALLOWED are false positives that
exist in the original sources and compile fine."""
import bisect
import os
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ALLOWED = {
    ('data/database/src/test/kotlin/com/solthariel/pawchan/data/database/RoomThreadLibraryTest.kt', 'stored'),
    ('data/network/src/main/kotlin/com/solthariel/pawchan/data/network/proxy/ProxyRedirectGuard.kt', 'connection'),
}

"""Approximate detector for K2 'unnecessary safe call / non-null assertion / elvis' caused by smart casts."""
def clean(src):
    out=[];i=0;n=len(src)
    while i<n:
        c=src[i]
        if src.startswith('//',i):
            j=src.find('\n',i); j=n if j<0 else j; out.append(' '*(j-i)); i=j
        elif src.startswith('/*',i):
            j=src.find('*/',i+2); j=n if j<0 else j+2
            out.append(''.join(ch if ch=='\n' else ' ' for ch in src[i:j])); i=j
        elif src.startswith('"""',i):
            j=src.find('"""',i+3); j=n if j<0 else j+3
            out.append(''.join(ch if ch=='\n' else ' ' for ch in src[i:j])); i=j
        elif c=='"':
            j=i+1
            while j<n and src[j]!='"':
                if src[j]=='\\': j+=1
                j+=1
            seg=src[i:j+1]
            # keep ${...} content blanked
            out.append('"'+' '*(len(seg)-2)+'"'); i=j+1
        elif c=="'":
            j=i+1
            while j<n and src[j]!="'":
                if src[j]=='\\': j+=1
                j+=1
            out.append("' '".ljust(j+1-i)); i=j+1
        else: out.append(c); i+=1
    return ''.join(out)
ID=r'[A-Za-z_]\w*'
def nonnull_from_cond(cond,flags):
    if '||' in cond: return set()
    names=set(re.findall(r'(?<![\w.])('+ID+r')\s*!=\s*null',cond))
    for f in re.findall(r'(?<![\w.!])('+ID+r')(?!\s*[(.\w])',cond):
        if f in flags and not re.search(r'!\s*'+f+r'\b',cond): names|=flags[f]
    return names
# second pass: simple per-token check using same scoping, implemented as single pass with positions
def scan(path):
    src=Path(path).read_text(encoding='utf-8')
    t=clean(src)
    starts=[0]
    for l in t.split('\n'): starts.append(starts[-1]+len(l)+1)
    import bisect
    stack=[set()];flags={};res=[]
    stmt_start=0;i=0;n=len(t)
    tok=re.compile(r'(?<![\w.])('+ID+r')\s*(\?\.|!!|\?:)')
    while i<n:
        c=t[i]
        if c in '{(':
            h=t[stmt_start:i];hs=h.strip();facts=set()
            if c=='(':
                m=re.search(r'(?<![\w.])('+ID+r')\s*\?\.\s*'+ID+r'\s*(?:<[^<>]*>)?\s*$',h)
                if m: facts.add(m.group(1))
            else:
                m=re.search(r'\bif\s*\((.*)\)\s*$',hs,re.S)
                if m: facts|=nonnull_from_cond(m.group(1),flags)
                m=re.search(r'(?<![\w.])('+ID+r')\s*\?\.\s*'+ID+r'\s*(?:\([^{}]*\))?\s*$',hs,re.S)
                if m: facts.add(m.group(1))
                m=re.search(r'(?<![\w.])('+ID+r')\s*\?\.\s*'+ID+r'\s*\(.*$',hs,re.S)
                if m: facts.add(m.group(1))
            stack.append(set(stack[-1])|facts)
            if c=='{': stmt_start=i+1
            i+=1;continue
        if c in '})':
            if len(stack)>1: stack.pop()
            if c=='}': stmt_start=i+1
            i+=1;continue
        if c=='\n':
            seg=t[stmt_start:i].rstrip()
            nxt=t[i+1:i+200].lstrip()
            cont=seg.endswith(('&&','||','=','(',',','->','+','-','*','/','?:','.','?.','{','&','|')) or nxt.startswith(('&&','||','.','?.','?:',')','+','-','*','/','=','{','else','->',','))
            if not cont and seg.strip():
                stmt=seg.strip()
                m=re.match(r'^if\s*\(\s*('+ID+r')\s*==\s*null\s*\)\s*(return|continue|break|throw)\b',stmt)
                if m: stack[-1].add(m.group(1))
                m=re.match(r'^(?:val|var)\s+('+ID+r')\s*=\s*(.*)$',stmt,re.S)
                if m:
                    fl=nonnull_from_cond(m.group(2),flags)
                    if fl and '||' not in m.group(2): flags[m.group(1)]=fl
                for m in re.finditer(r'(?<![\w.])('+ID+r')\s*\?:\s*(?:return|continue|break|throw)\b',stmt): stack[-1].add(m.group(1))
                m=re.match(r'^(?:val|var\s+\w+\s*=\s*)?(?:requireNotNull|checkNotNull)\(\s*('+ID+r')\s*[,)]',stmt)
                if m: stack[-1].add(m.group(1))
                stmt_start=i+1
            elif not seg.strip(): stmt_start=i+1
            i+=1;continue
        m=tok.match(t,i) if (c.isalpha() or c=='_') and (i==0 or not (t[i-1].isalnum() or t[i-1] in '_.')) else None
        if m:
            name,op=m.group(1),m.group(2)
            # a fact established in this very statement before the op does not count (x?.a ?: ...)
            if name in stack[-1] and name not in ('this','it'):
                ln=bisect.bisect_right(starts,i)
                res.append((ln,name,op,src.split('\n')[ln-1].strip()[:120]))
            i=m.end();continue
        i+=1
    return res


class SmartCastSafeCallsTest(unittest.TestCase):
    def test_no_unnecessary_safe_call_on_a_smart_cast_value(self):
        found = []
        for directory, _, names in os.walk(ROOT):
            relative = Path(directory).relative_to(ROOT).as_posix()
            if relative.startswith(('.git', 'build')) or '/build' in relative or relative.startswith('check-reports'):
                continue
            for name in names:
                if not name.endswith('.kt'):
                    continue
                path = Path(directory) / name
                key = path.relative_to(ROOT).as_posix()
                for line, value, operator, text in scan(str(path)):
                    if (key, value) not in ALLOWED:
                        found.append(f'{key}:{line}: {value}{operator}  | {text}')
        self.assertEqual([], found)

    def test_the_scanner_still_finds_the_two_mistakes_that_broke_the_build(self):
        import tempfile
        samples = {
            'a.kt': 'fun f(x: String?) {\n    val ok = x != null\n    if (ok) {\n        x?.length\n    }\n}\n',
            'b.kt': 'fun g(w: W?) {\n    w?.copy(n = {\n        val r = w?.c\n    })\n}\n',
            'c.kt': 'fun h(x: String?) {\n    if (x == null) return\n    x?.length\n}\n',
            'd.kt': 'fun k(x: String?) {\n    x?.length\n    x ?: return\n}\n',
        }
        with tempfile.TemporaryDirectory() as folder:
            for name, source in samples.items():
                (Path(folder) / name).write_text(source, encoding='utf-8')
            hits = {name: scan(str(Path(folder) / name)) for name in samples}
        self.assertTrue(hits['a.kt'] and hits['b.kt'] and hits['c.kt'])
        self.assertEqual([], hits['d.kt'])


if __name__ == '__main__':
    unittest.main()
