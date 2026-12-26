-- M134-S 1인칭 상태 기계. TaCZ 기본 상태 기계를 물려받고 네 가지만 바꾼다.
--   배럴 회전(spin_up / spin_loop / spin_down), 반동 안정화(fire_kick -> fire), 재장전, 센서 코어 대기 동작
local default = require("tacz_default_state_machine")

local STATIC = default.STATIC_TRACK_LINE
local KICK = default.GUN_KICK_TRACK_LINE
local BLEND = default.BLENDING_TRACK_LINE
local MAIN = default.MAIN_TRACK

local SPIN_TRACK = default.blending_track_top.value
default.blending_track_top.value = SPIN_TRACK + 1

local UP_TIME, DOWN_TIME = 0.35, 1.5
local UP_POWER, DOWN_POWER = 4 / 3, 1.5   -- 클립의 속도 곡선 지수 (각도 곡선 지수 - 1)
local HOLD_MS = 180                       -- 마지막 발사 뒤 회전을 유지하는 시간
local KICK_ROUNDS = 8                     -- 처음 이만큼은 강한 반동 클립을 쓴다

local spin = { started = 0, from = 0, last_shot = -100000, rounds = 0 }

local function now(context)
    return context:getCurrentTimestamp()
end

local function wantsSpin(context)
    if (context.isCharging ~= nil and context:isCharging()) then
        return true
    end
    return now(context) - spin.last_shot < HOLD_MS
end

local function clamp01(x)
    return math.max(0, math.min(1, x))
end

local function speedUp(context)
    return clamp01((now(context) - spin.started) / 1000 / UP_TIME + spin.from) ^ UP_POWER
end

local function speedDown(context)
    return (1 - clamp01((now(context) - spin.started) / 1000 / DOWN_TIME + spin.from)) ^ DOWN_POWER
end

local function play(context, name, mode, from)
    local track = context:getTrack(BLEND, SPIN_TRACK)
    context:runAnimation(name, track, true, mode, 0)
    if (from > 0) then
        context:setAnimationProgress(track, from, true)
    end
    spin.started = now(context)
    spin.from = from
end

-- ============================ 배럴 회전 ============================
local spin_states = { idle = {}, up = {}, loop = {}, down = {} }

function spin_states.idle.update(this, context)
    if (wantsSpin(context)) then
        spin.speed = 0
        context:trigger(this.INPUT_SPIN_UP)
    end
end

function spin_states.idle.transition(this, context, input)
    if (input == INPUT_SHOOT) then
        return this.spin_states.loop
    elseif (input == this.INPUT_SPIN_UP) then
        return this.spin_states.up
    end
end

function spin_states.up.entry(this, context)
    -- 감속 중에 다시 당기면 지금 속도에서 이어서 가속한다
    play(context, "spin_up", PLAY_ONCE_HOLD, clamp01((spin.speed or 0) ^ (1 / UP_POWER)))
end

function spin_states.up.update(this, context)
    if (not wantsSpin(context)) then
        spin.speed = speedUp(context)
        context:trigger(this.INPUT_SPIN_STOP)
    elseif (context:isHolding(context:getTrack(BLEND, SPIN_TRACK))) then
        context:trigger(this.INPUT_SPIN_FULL)
    end
end

function spin_states.up.transition(this, context, input)
    if (input == INPUT_SHOOT or input == this.INPUT_SPIN_FULL) then
        return this.spin_states.loop
    elseif (input == this.INPUT_SPIN_STOP) then
        return this.spin_states.down
    end
end

function spin_states.loop.entry(this, context)
    play(context, "spin_loop", LOOP, 0)
end

function spin_states.loop.update(this, context)
    if (not wantsSpin(context)) then
        spin.speed = 1
        context:trigger(this.INPUT_SPIN_STOP)
    end
end

function spin_states.loop.transition(this, context, input)
    if (input == this.INPUT_SPIN_STOP) then
        return this.spin_states.down
    end
end

function spin_states.down.entry(this, context)
    play(context, "spin_down", PLAY_ONCE_STOP, clamp01(1 - (spin.speed or 1) ^ (1 / DOWN_POWER)))
end

function spin_states.down.update(this, context)
    if (wantsSpin(context)) then
        spin.speed = speedDown(context)
        context:trigger(this.INPUT_SPIN_UP)
    elseif (context:isStopped(context:getTrack(BLEND, SPIN_TRACK))) then
        context:trigger(this.INPUT_SPIN_END)
    end
end

function spin_states.down.transition(this, context, input)
    if (input == INPUT_SHOOT) then
        return this.spin_states.loop
    elseif (input == this.INPUT_SPIN_UP) then
        return this.spin_states.up
    elseif (input == this.INPUT_SPIN_END) then
        return this.spin_states.idle
    end
end

-- ============================ 반동 ============================
local gun_kick_state = {}

function gun_kick_state.transition(this, context, input)
    if (input == INPUT_SHOOT) then
        if (now(context) - spin.last_shot > 500) then
            spin.rounds = 0
        end
        spin.rounds = spin.rounds + 1
        spin.last_shot = now(context)
        local name = (spin.rounds <= KICK_ROUNDS) and "fire_kick" or "fire"
        context:runAnimation(name, context:findIdleTrack(KICK, false), true, PLAY_ONCE_STOP, 0)
    end
    return nil
end

-- ============================ 재장전 / 점검 ============================
local idle_state = setmetatable({}, { __index = default.main_track_states.idle })

function idle_state.transition(this, context, input)
    local track = context:getTrack(STATIC, MAIN)
    if (input == INPUT_RELOAD) then
        local empty = context:getAmmoCount() <= 0
        context:runAnimation(empty and "reload_empty" or "reload", track, false, PLAY_ONCE_STOP, 0.2)
        return this.main_track_states.idle
    end
    if (input == INPUT_INSPECT) then
        if (context:getAimingProgress() < 1) then
            context:runAnimation("inspect", track, false, PLAY_ONCE_STOP, 0.2)
            return this.main_track_states.inspect
        end
        return nil
    end
    return default.main_track_states.idle.transition(this, context, input)
end

-- ============================ 센서 코어 대기 동작 ============================
local base_track_state = setmetatable({}, { __index = default.base_track_state })

function base_track_state.entry(this, context)
    default.base_track_state.entry(this, context)
    context:runAnimation("eye_idle", context:getTrack(BLEND, default.LOOP_TRACK), true, LOOP, 0)
end

local M = setmetatable({
    base_track_state = base_track_state,
    gun_kick_state = gun_kick_state,
    spin_states = spin_states,
    main_track_states = setmetatable({
        idle = idle_state,
        charge = {},
        final = { isfinal = -1 }
    }, { __index = default.main_track_states }),
    INPUT_SPIN_UP = "smart_minigun_spin_up",
    INPUT_SPIN_FULL = "smart_minigun_spin_full",
    INPUT_SPIN_STOP = "smart_minigun_spin_stop",
    INPUT_SPIN_END = "smart_minigun_spin_end"
}, { __index = default })

function M:initialize(context)
    default.initialize(self, context)
    spin.speed = 0
    spin.rounds = 0
    spin.last_shot = -100000
end

function M:states()
    return {
        self.base_track_state,
        self.bolt_caught_states.normal,
        self.main_track_states.start,
        self.gun_kick_state,
        self.movement_track_states.idle,
        self.ADS_states.normal,
        self.spin_states.idle
    }
end

return M
