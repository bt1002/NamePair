"""Builds app/src/main/assets/names.tsv from Social Security yobYYYY.txt files plus tools/meanings.txt.
Usage: python3 tools/build_names.py FOLDER_OF_YOB_FILES"""
import collections, glob, os, re, sys
here = os.path.dirname(os.path.abspath(__file__))
Y = {}
for f in glob.glob(os.path.join(sys.argv[1], 'yob*.txt')):
    m, g = {}, {}
    for line in open(f):
        n, s, c = line.strip().split(',')
        (m if s == 'M' else g)[n] = int(c)
    Y[int(re.search(r'yob(\d{4})', f)[1])] = (m, g)
last = max(Y)
M = {}
for line in open(os.path.join(here, 'meanings.txt'), encoding='utf-8'):
    n, o, w, t = line.rstrip('\n').split('|')
    M[n] = (o, w, t)
for line in open(os.path.join(here, 'variants.txt')):
    vs, base = line.strip().split('=')
    if base in M:
        for v in vs.split():
            o, _, t = M[base]
            if v != base: M.setdefault(v, (o, f'Spelling variant of {base}', t))
tot = collections.Counter()
for y in range(last - 4, last + 1): tot.update(Y[y][0])
picked = []
for n, c in tot.most_common():
    girls = sum(Y[y][1].get(n, 0) for y in range(last - 4, last + 1))
    if girls > c * .8: continue
    picked.append(n)
    if len(picked) == 1000: break
picked += [n for n in M if n not in set(picked) and tot[n]]
rank = {n: i + 1 for i, (n, _) in enumerate(sorted(Y[last][0].items(), key=lambda x: (-x[1], x[0])))}
total = {y: sum(Y[y][0].values()) for y in Y}
top = {y: {n for n, _ in sorted(Y[y][0].items(), key=lambda x: (-x[1], x[0]))[:300]} for y in range(1900, last + 1, 10)}
rows = []
for n in picked:
    o, w, t = M.get(n, ('', '', ''))
    rates = []
    for d in range(1900, last + 1, 10):
        ys = [y for y in range(d, d + 10) if y in Y]
        rates.append(round(1e5 * sum(Y[y][0].get(n, 0) for y in ys) / sum(total[y] for y in ys)))
    r = rank.get(n, 0)
    st = []
    if sum(n in v for v in top.values()) >= len(top) - 2: st.append('Classic')
    old, new = max(rates[:6]), max(rates[8:])
    if old >= 10 and rates[8] < old * .5 and rates.index(max(rates[:9])) <= 5 and 'Classic' not in st: st.append('Vintage')
    if max(rates[:8]) < 5 and new >= 5: st.append('Modern')
    if r and r <= 100: st.append('Top 100')
    if not r or r > 500: st.append('Uncommon')
    if 'b' in t: st.append('Biblical')
    if 'n' in t: st.append('Nature')
    rows.append('\t'.join([n, o, w, ','.join(st), str(r), ','.join(map(str, rates))]))
out = os.path.join(here, '../app/src/main/assets/names.tsv')
open(out, 'w', encoding='utf-8').write(f'#{last}\n' + '\n'.join(rows) + '\n')
print(len(rows), 'names;', sum(1 for r in rows if r.split('\t')[2]), 'with meanings; not in data:', [n for n in M if n not in set(picked)])
print(collections.Counter(s for r in rows for s in r.split('\t')[3].split(',')))
