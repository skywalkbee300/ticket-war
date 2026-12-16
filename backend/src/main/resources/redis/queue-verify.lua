local binding = redis.call('GET', KEYS[1])
if not binding or redis.call('GET', KEYS[2]) ~= ARGV[1] then return 'MISSING' end
local uid, gid, exp = string.match(binding, '^(%d+):(%d+):(%d+)')
if uid ~= ARGV[3] or gid ~= ARGV[4] or tonumber(exp) ~= tonumber(ARGV[5]) then return 'INVALID' end
local score = redis.call('ZSCORE', KEYS[3], ARGV[2])
if score and tonumber(score) == tonumber(exp) and tonumber(exp) > tonumber(ARGV[6]) then return 'ACTIVE' end
if redis.call('ZSCORE', KEYS[4], ARGV[2]) then return 'WAITING' end
return 'EXPIRED'
