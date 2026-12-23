-- 重新發送：檢查間隔與次數，通過後換上新的驗證碼（原子操作，同時送出的兩個重送請求只有一個會成功）
-- KEYS[1] 挑戰 key
-- ARGV[1] token
-- ARGV[2] 帳號指標 key 前綴
-- ARGV[3] TTL（毫秒）
-- ARGV[4] 現在時間（毫秒）
-- ARGV[5] 重送最短間隔（毫秒）
-- ARGV[6] 重送次數上限
-- ARGV[7] 新驗證碼的雜湊
-- 回傳 {結果, 剩餘等待毫秒}：結果 >= 1 為重送後的累計次數；-1 挑戰不存在或已被取代；-2 太頻繁；-3 次數已達上限（挑戰作廢）
local owner = redis.call('HGET', KEYS[1], 'owner')
if not owner then
    return {-1, 0}
end
local pointer = ARGV[2] .. owner
if redis.call('GET', pointer) ~= ARGV[1] then
    return {-1, 0}
end
local elapsed = tonumber(ARGV[4]) - tonumber(redis.call('HGET', KEYS[1], 'sentAt'))
if elapsed < tonumber(ARGV[5]) then
    return {-2, tonumber(ARGV[5]) - elapsed}
end
local resends = tonumber(redis.call('HGET', KEYS[1], 'resends'))
if resends >= tonumber(ARGV[6]) then
    redis.call('DEL', KEYS[1], pointer)
    return {-3, 0}
end
redis.call('HMSET', KEYS[1], 'otpHash', ARGV[7], 'sentAt', ARGV[4], 'attempts', '0', 'resends', tostring(resends + 1))
redis.call('PEXPIRE', KEYS[1], ARGV[3])
redis.call('PEXPIRE', pointer, ARGV[3])
return {resends + 1, 0}
