local n = tonumber(redis.call('get', KEYS[1]) or '0')
if n < tonumber(ARGV[1]) then
  redis.call('set', KEYS[1], ARGV[1])
end
return 'OK'
