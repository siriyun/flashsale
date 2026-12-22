-- A stale worker must never overwrite a newer version or another worker's lease.
if redis.call('get', KEYS[1]) == ARGV[1] and redis.call('get', KEYS[2]) == ARGV[2] then
  redis.call('set', KEYS[3], ARGV[3], 'EX', 330)
  redis.call('del', KEYS[1])
end
return 'OK'
