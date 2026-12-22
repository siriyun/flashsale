"""Run only against an isolated Compose project. Run from the repository root."""
import check as app
import os, uuid, csv, time, statistics, sys
from pathlib import Path
from collections import Counter

assert os.environ['COMPOSE_PROJECT_NAME'].endswith('-bench')
assert os.environ['PORT'] != '8080'
root = Path('perf/jmeter')
label = sys.argv[1]
assert label.replace('-', '').isalnum()
app.shop = app.login('13800000001')
tokens = [uuid.uuid4().hex for _ in range(1000)]
# Dedicated test accounts. Session setup is outside the measured window.
app.sql('insert ignore into app_user(id,phone) values ' + ','.join(
    "(%d,'%d')" % (10000 + i, 13700000000 + i) for i in range(1000)))
app.redis('\n'.join('SET token:%s %d EX 1800' % (token, 10000 + i) for i, token in enumerate(tokens)))
(root / 'tokens.csv').write_text('\n'.join(tokens) + '\n')


def run(name, stock=0, extra=[]):
    a = app.publish(stock) if stock else '0'
    path = label + '-' + name + ('-warm' if extra else '') + '.jtl'
    assert not (root / path).exists()
    app.compose('run', '--rm', 'jmeter', '-n', '-t', '/tests/' + name + '.jmx', '-Jactivity=' + a, '-l',
                '/tests/' + path, *extra)
    samples = list(csv.DictReader((root / path).open(encoding='utf8')))
    elapsed = sorted(int(r['elapsed']) for r in samples)
    start = min(int(r['timeStamp']) for r in samples)
    stop = max(int(r['timeStamp']) + int(r['elapsed']) for r in samples)
    seconds = (stop - start) / 1000
    codes = Counter(r['responseCode'] for r in samples)
    print(path, a, codes, 'QPS', round(len(samples) / seconds, 1), 'P50/95/99',
          *[elapsed[int(len(samples) * p) - 1] for p in (.5, .95, .99)], flush=True)
    if stock:
        for _ in range(120):
            values = app.sql(
                "select count(*),count(distinct user_id),coalesce(max(created_at),0) from voucher_order where activity_id=" + a)
            count, unique, end = map(int, values.split())
            if count >= codes['202']: break
            time.sleep(.5)
        left = app.api('activities/' + a)['available_stock']
        cached = app.redis('HGET sale:' + a + ' stock')
        print('orders', count, 'unique', unique, 'remaining', left, cached, 'accepted/s',
              round(codes['202'] / seconds, 1), 'committed/s', round(count * 1000 / (max(stop, end) - start), 1),
              flush=True)
        assert count == unique == stock == codes['202'] and left == 0 and cached in ('', '0')
        assert codes['202'] + codes['409'] == len(samples)
    else:
        assert codes['200'] == len(samples)


try:
    run('merchant-read', extra=['-Jloops=20'])
    run('merchant-read')
    run('seckill-correctness', 100)
    run('seckill-throughput', 1000)
finally:
    (root / 'tokens.csv').unlink(missing_ok=True)
