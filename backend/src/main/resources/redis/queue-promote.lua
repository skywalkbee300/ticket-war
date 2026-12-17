local now = tonumber(ARGV[1])
redis.call('ZREMRANGEBYSCORE', KEYS[1], '-inf', now)
local active = redis.call('ZCARD', KEYS[1])
local promoted = 0
-- Bound each poll's work, even when a large abandoned queue has expired.
for n = 1, 256 do
  local head = redis.call('ZRANGE', KEYS[2], 0, 0)
  if #head == 0 then break end
  local jti = head[1]
  local key = ARGV[3] .. jti
  local binding = redis.call('GET', key) or ''
  local uid, gid, exp = string.match(binding, '^(%d+):(%d+):(%d+)')
  if gid ~= ARGV[4] or not exp or tonumber(exp) <= now then
    redis.call('ZREM', KEYS[2], jti)
  elseif active >= tonumber(ARGV[2]) then
    break
  else
    redis.call('ZREM', KEYS[2], jti)
    redis.call('ZADD', KEYS[1], exp, jti)
    active = active + 1
    promoted = promoted + 1
  end
end
if active > 0 then redis.call('EXPIRE', KEYS[1], tonumber(ARGV[5]) * 2) end
return promoted
