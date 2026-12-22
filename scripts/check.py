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


def api(path, token='', body=None, method=None, expected=None):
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
    assert expected is None, (path, result)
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
    api('me/follows/1', user, {}, 'PUT')
    assert api('merchants') and api('merchants/1')
    api('merchants/999999', expected=404)
    a = publish(2)
    o = order(a)
    assert api('seckill/' + a, user, {}, expected=409)['requestId'] == o
    api('me/orders/' + o, other, expected=404)
    pay = 'me/orders/' + o + '/mock-pay'
    api(pay, user, dict(success=False), expected=409)
    v = api(pay, user, dict(success=True))['voucherId']
    assert v == api(pay, user, dict(success=True))['voucherId']
    code = api('me/vouchers/' + v, user)['code']
    api('merchant/redemptions', otherShop, dict(code=code), expected=409)
    api('merchant/redemptions', shop, dict(code=code))
    api('merchant/redemptions', shop, dict(code=code), expected=409)
    assert api('me/orders/' + o, user)['status'] == 'USED'
    assert api('merchant/activities/' + a + '/sales', shop)['redeemed'] == 1
    messages = api('me/messages', user)
    assert messages and not api('me/messages', other)
    api('me/messages/' + str(messages[0]['id']) + '/read', user, {}, 'PATCH')
    assert api('me/messages?read=true', user)
    a = publish(1, 2)
    o = order(a)
    api('me/orders/' + o + '/mock-pay', user, dict(success=True))
    time.sleep(5)
    assert api('me/orders/' + o, user)['status'] == 'REFUNDED'
    api('seckill/' + a, user, {}, expected=409)
    if int(os.getenv('PAY_SECONDS', '900')) <= 15:
        a = publish(1)
        first = order(a)
        time.sleep(int(os.environ['PAY_SECONDS']) + 4)
        assert api('me/orders/' + first, user)['status'] == 'CLOSED'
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
