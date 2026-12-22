-- A worker that dies after acquiring the lease leaves a retriable entry.
local due = redis.call('zscore', KEYS[1], ARGV[1])
if due and tonumber(due) <= tonumber(ARGV[2]) then
  redis.call('zadd', KEYS[1], ARGV[3], ARGV[1])
  return 'yes'
end
