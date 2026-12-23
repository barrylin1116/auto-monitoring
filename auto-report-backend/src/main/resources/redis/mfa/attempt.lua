-- 佔用一次驗證機會（原子操作）。挑戰不存在時不會像單獨 HINCRBY 那樣建出一個沒有 TTL 的殘留 key
-- KEYS[1] 挑戰 key
-- ARGV[1] token
-- ARGV[2] 帳號指標 key 前綴
-- ARGV[3] 驗證次數上限
-- 回傳 {累計次數, otpHash, username}；{-1} 挑戰不存在或已被同帳號較新的挑戰取代；{-2} 超過次數上限（挑戰作廢）
local owner = redis.call('HGET', KEYS[1], 'owner')
if not owner then
    return {-1}
end
local pointer = ARGV[2] .. owner
if redis.call('GET', pointer) ~= ARGV[1] then
    return {-1}
end
local attempts = redis.call('HINCRBY', KEYS[1], 'attempts', 1)
if attempts > tonumber(ARGV[3]) then
    redis.call('DEL', KEYS[1], pointer)
    return {-2}
end
return {attempts, redis.call('HGET', KEYS[1], 'otpHash'), redis.call('HGET', KEYS[1], 'username')}
