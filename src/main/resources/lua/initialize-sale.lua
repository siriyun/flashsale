redis.call('hset', KEYS[1], 'stock', ARGV[1], 'start', ARGV[2], 'end', ARGV[3])
return 'OK'
