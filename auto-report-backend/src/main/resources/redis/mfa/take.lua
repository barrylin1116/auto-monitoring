-- 取出並刪除（原子操作，同一張憑證只能被消耗一次），同時回傳剩餘 TTL 供失敗時歸還
-- KEYS[1] 憑證 key
-- 回傳 {值, 剩餘毫秒}；憑證不存在時回傳空陣列
local value = redis.call('GET', KEYS[1])
if not value then
    return {}
end
local ttl = redis.call('PTTL', KEYS[1])
redis.call('DEL', KEYS[1])
return {value, ttl}
