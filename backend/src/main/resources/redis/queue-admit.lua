-- Compare the user pointer and allocate the permit in the same Redis operation.
local current = redis.call('GET', KEYS[1]) or ''
if current ~= ARGV[1] then return {'RETRY'} end
local now = tonumber(ARGV[8])
redis.call('ZREMRANGEBYSCORE', KEYS[3], '-inf', now)
local active = redis.call('ZCARD', KEYS[3])
if current ~= '' and ARGV[9] ~= '' then
  local binding = redis.call('GET', ARGV[12] .. ARGV[9]) or ''
  local uid, gid, exp = string.match(binding, '^(%d+):(%d+):(%d+)')
  local score = redis.call('ZSCORE', KEYS[3], ARGV[9])
  local rank = redis.call('ZRANK', KEYS[4], ARGV[9])
  if uid == ARGV[10] and gid == ARGV[11] and tonumber(exp) == tonumber(ARGV[13]) and tonumber(exp) > now then
    if score and tonumber(score) == tonumber(exp) then return {'OK', current, active, 0} end
    if rank then return {'OK', current, active, rank + 1} end
  end
  -- A broken binding must not leave the user's old permit occupying capacity.
  redis.call('ZREM', KEYS[3], ARGV[9])
  redis.call('ZREM', KEYS[4], ARGV[9])
  redis.call('DEL', ARGV[12] .. ARGV[9])
  active = redis.call('ZCARD', KEYS[3])
end
local waiting = redis.call('ZCARD', KEYS[4])
local maximum = tonumber(ARGV[6])
if (active >= maximum or waiting > 0) and waiting >= maximum * 20 then return {'FULL'} end
redis.call('SET', KEYS[2], ARGV[4], 'EX', ARGV[5])
redis.call('SET', KEYS[1], ARGV[3], 'EX', ARGV[5])
local position = 0
if active < maximum and waiting == 0 then
  redis.call('ZADD', KEYS[3], ARGV[7], ARGV[2])
  active = active + 1
else
  local sequence = redis.call('INCR', KEYS[5])
  redis.call('ZADD', KEYS[4], sequence, ARGV[2])
  position = redis.call('ZRANK', KEYS[4], ARGV[2]) + 1
end
redis.call('EXPIRE', KEYS[3], tonumber(ARGV[5]) * 2)
redis.call('EXPIRE', KEYS[4], tonumber(ARGV[5]) * 2)
redis.call('EXPIRE', KEYS[5], tonumber(ARGV[5]) * 2)
return {'OK', ARGV[3], active, position}
