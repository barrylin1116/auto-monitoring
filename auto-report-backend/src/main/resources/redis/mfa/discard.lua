-- 作廢挑戰。ARGV[3] 有值時只在 otpHash 相符時才刪（驗證成功的消耗：同時送出的兩個正確請求只有一個會成功）
-- KEYS[1] 挑戰 key
-- ARGV[1] token
-- ARGV[2] 帳號指標 key 前綴
-- ARGV[3] 預期的 otpHash（空字串代表不比對）
-- 回傳 1 = 由本次呼叫刪除；0 = 挑戰不存在或 otpHash 不符
local owner = redis.call('HGET', KEYS[1], 'owner')
if not owner then
    return 0
end
if ARGV[3] ~= '' and redis.call('HGET', KEYS[1], 'otpHash') ~= ARGV[3] then
    return 0
end
redis.call('DEL', KEYS[1])
local pointer = ARGV[2] .. owner
if redis.call('GET', pointer) == ARGV[1] then
    redis.call('DEL', pointer)
end
return 1
