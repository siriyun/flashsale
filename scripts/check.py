"""Local Docker Compose integration checks; creates its own activities and users."""
import os, time, subprocess, json, uuid, random, sys, re
from urllib.request import Request, urlopen
from urllib.error import HTTPError
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path


def compose(*args, data=None):
    return subprocess.check_output(['docker', 'compose', *args], input=data, text=True, encoding='utf8',
                                   errors='replace')


def redis(command):
    return compose('exec', '-T', 'redis', 'redis-cli', '--raw', data=command + '\n').strip()


def sql(statement):
    return compose('exec', '-T', 'db', 'sh', '-c',
                   'MYSQL_PWD="$MYSQL_PASSWORD" exec mysql -N -u"$MYSQL_USER" "$MYSQL_DATABASE"',
                   data=statement + ';\n').strip()


def api(path, token='', body=None, method=None, expected=None, allow_success=False):
    req = Request('http://127.0.0.1:' + os.getenv('PORT', '8080') + '/api/' + path,
                  json.dumps(body).encode() if body != None else None,
                  {'Content-Type': 'application/json', 'Authorization': 'Bearer ' + token}, method=method)
    try:
        with urlopen(req, timeout=20) as r:
            result = json.loads(r.read() or 'null')
    except HTTPError as e:
        data = e.read()
        if e.code == expected: return json.loads(data)
        raise AssertionError((path, e.code, data))
    assert expected is None or allow_success, (path, result)
    return result


def login(p):
    redis('del limit:' + p)
    api('auth/code', body={'phone': p})
    return api('auth/login', body={'phone': p, 'code': redis('get otp:' + p)})['token']


def publish(stock, seconds=600):
    v = api('merchant/vouchers', shop, dict(title='Demo', faceCents=10000, priceCents=7900, validSeconds=seconds))['id']
    t = int(time.time() * 1000)
    a = api('merchant/activities', shop, dict(templateId=v, startsAt=t - 60000, endsAt=t + 3600000, stock=stock))['id']
    for _ in range(2): api('merchant/activities/' + a + '/publish', shop, {})
    return a


def order(a):
    rid = api('seckill/' + a, user, {})['requestId']
    for i in range(100):
        r = api('seckill/result/' + rid, user)
        if r['status'] == 'SUCCESS': return r['orderId']
        time.sleep(.1)
    raise AssertionError(r)


def smoke():
    account = api('auth/me', shop)
    assert account['role'] == 'MERCHANT' and account['merchantId'] == 1
    assert api('auth/me', user)['role'] == 'USER'
    api('merchant/orders', user, expected=403)
    api('merchants?page=0', expected=409)
    api('me/follows/1', user, {}, 'PUT')
    assert api('merchants') and api('merchants/1')
    # This script runs against disposable projects. Verify cache invalidation on both reads.
    merchant = api('merchants/1')
    try:
        name = 'Test-' + uuid.uuid4().hex
        api('merchant/profile', shop, dict(name=name, address=merchant['address']), 'PATCH')
        assert api('merchants/1')['name'] == name
        assert api('merchants')[0]['name'] == name
    finally:
        api('merchant/profile', shop, dict(name=merchant['name'], address=merchant['address']), 'PATCH')
    api('merchants/999999', expected=404)
    a = publish(2)
    assert any(item['activityId'] == a for item in api('merchants/1/vouchers'))
    api('merchant/activities/' + a + '/publish', otherShop, {}, expected=404)
    o = order(a)
    assert api('seckill/' + a, user, {}, expected=409)['requestId'] == o
    api('me/orders/' + o, other, expected=404)
    pay = 'me/orders/' + o + '/mock-pay'
    api(pay, user, dict(success=False), expected=409)
    # Multiple clients retry the same payment, possibly on different JVMs.
    with ThreadPoolExecutor(8) as pool:
        ids = list(pool.map(lambda _: api(pay, user, dict(success=True))['voucherId'], range(8)))
    assert len(set(ids)) == 1
    v = ids[0]
    assert v == api(pay, user, dict(success=True))['voucherId']
    assert sql("SELECT COUNT(*) FROM payment_record WHERE kind='PAY' AND order_id=" + o) == '1'
    query = '?status=PAID&activityId=' + a
    assert [item['id'] for item in api('me/orders' + query, user)] == [o]
    assert [item['id'] for item in api('merchant/orders' + query, shop)] == [o]
    assert not api('merchant/orders' + query, otherShop)
    assert not api('me/orders' + query, other)
    available = api('me/vouchers?status=AVAILABLE', user)
    assert any(item['id'] == v for item in available) and all(not item.get('code') for item in available)
    api('me/vouchers/' + v, other, expected=404)
    code = api('me/vouchers/' + v, user)['code']
    api('merchant/redemptions', otherShop, dict(code=code), expected=409)
    def redeem(_):
        return api('merchant/redemptions', shop, dict(code=code), expected=409, allow_success=True)
    with ThreadPoolExecutor(8) as pool:
        outcomes = list(pool.map(redeem, range(8)))
    assert outcomes.count(None) == 1 and outcomes.count({'error': 'NOT_REDEEMABLE'}) == 7
    api('merchant/redemptions', shop, dict(code=code), expected=409)
    assert api('me/orders/' + o, user)['status'] == 'USED'
    assert api('merchant/activities/' + a + '/sales', shop)['redeemed'] == 1
    messages = api('me/messages', user)
    assert messages and not api('me/messages', other)
    api('me/messages/' + str(messages[0]['id']) + '/read', user, {}, 'PATCH')
    assert api('me/messages?read=true', user)
    api('me/follows/1', user, method='DELETE')
    a = publish(1, 2)
    o = order(a)
    api('me/orders/' + o + '/mock-pay', user, dict(success=True))
    time.sleep(5)
    assert api('me/orders/' + o, user)['status'] == 'REFUNDED'
    assert sql("SELECT COUNT(*) FROM payment_record WHERE kind='REFUND' AND order_id=" + o) == '1'
    assert api('activities/' + a)['available_stock'] == 0
    api('seckill/' + a, user, {}, expected=409)
    if int(os.getenv('PAY_SECONDS', '900')) <= 15:
        a = publish(1)
        first = order(a)
        time.sleep(int(os.environ['PAY_SECONDS']) + 4)
        assert api('me/orders/' + first, user)['status'] == 'CLOSED'
        assert api('me/orders/' + first + '/mock-pay', user, dict(success=True),
                   expected=409)['error'] == 'ORDER_CLOSED'
        assert api('activities/' + a)['available_stock'] == 1
        second = order(a)
        assert first != second
        api('me/orders/' + second + '/mock-pay', user, dict(success=True))
    api('auth/logout', user, {})
    api('auth/me', user, expected=401)
    print('PASS', api('health'))


if __name__ == '__main__':
    shop = login('13800000001')
    otherShop = login('13800000002')
    user, other = [login('139' + str(random.randrange(10000000, 99999999))) for _ in range(2)]
    smoke()
