-- M134-S 서버 로직
--   1) 스마트 탄퍼짐 보정 : 연사할수록 탄퍼짐이 줄어든다 (calcSpread)
--   2) 오버드라이브       : 회전이 안정되면 1200 -> 1500 RPM 으로 올라간다 (shoot)
-- 예열 0.35초는 smart_minigun_data.json 의 "charging" 이 담당한다 (TaCZ 1.1.8+).
local M = {}

-- 발사 모드 번호 (AUTO, SEMI, BURST 순서)
local MODE_AUTO = 0

-- script_param 이 비어 있어도 동작하도록 하는 기본값
local DEFAULTS = {
    stable_rounds = 18,       -- 이만큼 쏘면 보정이 끝난다
    stable_spread = 0.32,     -- 보정이 끝났을 때의 탄퍼짐 배율
    grace_ms = 350,           -- 사격을 멈춰도 보정이 유지되는 시간
    recover_per_second = 30,  -- 유지 시간이 지난 뒤 1초에 풀리는 발수
    overdrive_rounds = 20,    -- 1500 RPM 에 들어가는 연사 발수
    overdrive_every = 4       -- n번 격발마다 한 발 추가 (4 -> 1200 * 5/4 = 1500)
}

local function param(api, key)
    local params = api:getScriptParams()
    if (params ~= nil and params[key] ~= nil) then
        return params[key]
    end
    return DEFAULTS[key]
end

local function loadState(api)
    local state = api:getCachedScriptData()
    if (state == nil) then
        state = { heat = 0, triggers = 0 }
    end
    return state
end

-- 0(차가움) ~ 1(안정) 을 부드러운 곡선으로 바꾼다. 초반에 빨리 안정된다.
local function stability(api, heat)
    local x = heat / param(api, "stable_rounds")
    if (x > 1) then x = 1 end
    if (x < 0) then x = 0 end
    return 1 - (1 - x) * (1 - x)
end

function M.shoot(api)
    local state = loadState(api)
    local now = api:getCurrentTimestamp()
    local last = api:getLastShootTimestamp()

    if (last < 0) then
        -- 총을 새로 꺼낸 뒤 첫 발
        state.heat = 0
        state.triggers = 0
    else
        local idle = now - last - api:getShootInterval() - param(api, "grace_ms")
        if (idle > 0) then
            state.heat = math.max(0, state.heat - idle / 1000 * param(api, "recover_per_second"))
            state.triggers = 0
        end
    end
    state.triggers = state.triggers + 1
    -- shootOnce 가 바로 calcSpread 를 부르므로 먼저 저장한다
    api:cacheScriptData(state)

    local consume = api:isShootingNeedConsumeAmmo()
    api:shootOnce(consume)

    if (api:getFireMode() == MODE_AUTO
            and state.triggers >= param(api, "overdrive_rounds")
            and state.triggers % param(api, "overdrive_every") == 0
            and api:getAmmoAmount() > 0) then
        api:shootOnce(consume)
    end
end

-- 조준점에서 8블록 앞 평면 위의 탄착점 {x, y}. 바닐라와 같은 삼각분포에 보정 배율을 곱한다.
function M.calcSpread(api, bulletIndex, inaccuracy)
    local state = loadState(api)
    local target = param(api, "stable_spread")
    local scale = 1 + (target - 1) * stability(api, state.heat)
    local radius = 0.0172275 * 8 * inaccuracy * scale

    if (state.heat < param(api, "stable_rounds")) then
        state.heat = state.heat + 1
    end
    api:cacheScriptData(state)

    return {
        (math.random() - math.random()) * radius,
        (math.random() - math.random()) * radius
    }
end

return M
