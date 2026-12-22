if redis.call('hget',KEYS[1],ARGV[1])==ARGV[2] then
 redis.call('hincrby',KEYS[1],'stock',1)
 redis.call('hdel',KEYS[1],ARGV[1])
end
return 'OK'
