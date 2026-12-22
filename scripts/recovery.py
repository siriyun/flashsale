"""Failure injection for explicitly isolated verification deployments only."""
import os,time
import check as app
targets = {("verify-sale", "18082"), ("verify-sale-ddd", "18763")}
if (os.environ.get("COMPOSE_PROJECT_NAME"), os.environ.get("PORT")) not in targets:
    raise SystemExit("Use the isolated verify-sale project on 18082")
app.shop=app.login("13800000001")
user=app.login("13911111111")
uid=app.api("auth/me",user)["id"]
activity=app.publish(2)
try:
    app.compose("stop","mq")
    rid=app.api("seckill/"+activity,user,{})["requestId"]
    assert app.api("seckill/result/"+rid,user)["status"]=="PROCESSING"
    app.compose("kill","app")
finally:
    app.compose("up","-d","--wait","--scale","app=2")
for _ in range(120):
    result=app.api("seckill/result/"+rid,user)
    if result["status"]=="SUCCESS":break
    time.sleep(.25)
assert result["status"]=="SUCCESS",result
app.api("me/orders/"+rid+"/mock-pay",user,{"success":True})
# Re-send the identical task to simulate a lost acknowledgement.
app.redis(f"ZADD dispatch 0 {rid}:{activity}:{uid}")
for _ in range(50):
    if app.redis("ZCARD dispatch")=="0":break
    time.sleep(.2)
assert app.redis("ZCARD dispatch")=="0"
assert app.sql("select count(*) from voucher_order where activity_id="+activity)=="1"
assert app.api("activities/"+activity)["available_stock"]==1
assert app.redis("HGET sale:"+activity+" stock")=="1"
print("PASS: broker outage, process kill, recovery and duplicate delivery")
