import json, sys
# Prints a per-probe table: reference exit/stdout/first stderr line, SiyoLLVM today.
def cell(s, n=400):
    s = (s or '').replace('|', '\\|').replace('\n', ' / ')
    return s if len(s) <= n else s[:n] + ' …'
print('| probe | reference exit | reference stdout | reference stderr (first line) | SiyoLLVM build today |')
print('|---|---|---|---|---|')
for f in sys.argv[1:]:
    for k, v in json.load(open(f)).items():
        r, e = v['ref'], v['emit']
        today = 'accepted' if e['rc'] == 0 else 'rejected: ' + cell(e['err'] or e['out'], 160)
        print(f"| `{k}` | {r['rc']} | {cell(r['out'])} | {cell(r['err'])} | {today} |")
