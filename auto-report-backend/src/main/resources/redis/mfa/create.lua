-- 建立 MFA 挑戰（原子操作）
-- KEYS[1] 挑戰 key   mfa:{purpose}:challenge:{token}
-- KEYS[2] 帳號指標   mfa:{purpose}:user:{owner}，指向該帳號目前唯一有效的 token
-- ARGV[1] token
-- ARGV[2] TTL（毫秒）
-- ARGV[3] 挑戰 key 前綴（用來刪除同帳號舊的挑戰）
-- ARGV[4..] 欄位、值成對
-- 回傳 1 = 建立成功；0 = token 已存在（碰撞，呼叫端換一個 token 重試，不覆蓋別人的資料）
if redis.call('EXISTS', KEYS[1]) == 1 then
    return 0
end
local previous = redis.call('GET', KEYS[2])
if previous and previous ~= ARGV[1] then
    redis.call('DEL', ARGV[3] .. previous)
end
redis.call('HMSET', KEYS[1], unpack(ARGV, 4))
redis.call('PEXPIRE', KEYS[1], ARGV[2])
redis.call('SET', KEYS[2], ARGV[1], 'PX', ARGV[2])
return 1
