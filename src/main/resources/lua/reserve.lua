local a=KEYS[1]
local t=tonumber(ARGV[1])
if redis.call('exists',a)==0 then return 'NOT_READY' end
if t<tonumber(redis.call('hget',a,'start')) then return 'NOT_STARTED' end
if t>=tonumber(redis.call('hget',a,'end')) then return 'ENDED' end
local old=redis.call('hget',a,ARGV[2])
if old then return old end
if tonumber(redis.call('hget',a,'stock'))<=0 then return 'SOLD_OUT' end
redis.call('hincrby',a,'stock',-1)
redis.call('hset',a,ARGV[2],ARGV[3])
redis.call('set',KEYS[2],ARGV[2])
redis.call('zadd',KEYS[3],t,ARGV[4])
return 'OK'
