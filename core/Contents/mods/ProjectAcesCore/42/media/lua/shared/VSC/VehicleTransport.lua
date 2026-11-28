require "VSC/VehicleKeys"

-- Server/solo transport state. A caller owns the slot, receipt, terrain rules
-- and recovery journal. No network command is registered here.
local T = {}
VSC.VehicleTransport = T
local keys = VSC.VehicleKeys

local function clone(value, depth)
    local kind = type(value)
    if kind == "number" then
        assert(value == value and math.abs(value) < math.huge, "non-finite transport data")
    elseif kind == "table" then
        assert(depth < 16, "transport data is cyclic or nested too deeply")
        local out = {}
        for key, child in pairs(value) do
            assert(type(key) == "string" or type(key) == "number", "unsupported transport key")
            out[key] = clone(child, depth+1)
        end
        return out
    else
        assert(kind == "string" or kind == "boolean" or kind == "nil", "unsupported transport data")
    end
    return value
end

local function replaceData(target, values)
    local old = {}
    for key in pairs(target) do old[#old+1] = key end
    for _, key in ipairs(old) do target[key] = nil end
    for key, value in pairs(values) do target[key] = clone(value, 0) end
end

local function difference(a,b,path)
    if type(a) ~= type(b) then return path end
    if type(a) == "number" then return math.abs(a-b) > .0001 and path or nil end
    if type(a) ~= "table" then return a ~= b and path or nil end
    for key, value in pairs(a) do
        local mismatch=difference(value,b[key],path.."."..tostring(key))
        if mismatch then return mismatch end
    end
    for key in pairs(b) do if a[key] == nil then return path.."."..tostring(key) end end
end

local itemFields = {
    {"getID","setID"}, {"getConditionMax","setConditionMax"}, {"getCondition","setCondition"},
    {"getKeyId","setKeyId"}, {"getCurrentUses","setCurrentUses"},
    {"getUsedDelta","setUsedDelta"}, {"getCurrentAmmoCount","setCurrentAmmoCount"},
    {"isRoundChambered","setRoundChambered"}, {"isContainsClip","setContainsClip"},
    {"isJammed","setJammed"}, {"getAge","setAge"}, {"isCooked","setCooked"},
    {"isBurnt","setBurnt"}, {"isFrozen","setFrozen"}, {"isTaintedWater","setTaintedWater"},
    {"isFavorite","setFavorite"}, {"isCustomName","setCustomName"},
    {"getActualWeight","setActualWeight"}, {"getMaxCapacity","setMaxCapacity"},
}

local function captureFields(target, fields)
    local values = {}
    for i, field in ipairs(fields) do
        local get, set = target[field[1]], target[field[2]]
        if get and set then values[i] = clone(get(target),0) end
    end
    return values
end

local function restoreFields(target, fields, values)
    for i, field in ipairs(fields) do
        if values[i] ~= nil then
            local set=assert(target[field[2]],"unavailable item setter "..field[2])
            set(target,values[i])
        end
    end
end

local captureContainer, restoreContainer
local function captureItem(item, depth)
    if not item then return false end
    assert(depth < 12, "cargo containers nested too deeply")
    local result = {
        kind=item:getFullType(), fields=captureFields(item,itemFields), data=clone(item:getModData(),0),
    }
    if item.isCustomName and item:isCustomName() then result.name=item:getName() end
    if instanceof(item,"InventoryContainer") then result.items=captureContainer(item:getInventory(),depth+1) end
    return result
end

captureContainer = function(container, depth)
    if not container then return false end
    local result = {capacity=container:getCapacity(), items={}}
    local list = container:getItems()
    for i=0,list:size()-1 do result.items[i+1]=captureItem(list:get(i),depth) end
    return result
end

local function restoreItem(state)
    if not state then return nil end
    local item = instanceItem(state.kind)
    assert(item and item:getFullType()==state.kind, "missing cargo item "..state.kind)
    restoreFields(item,itemFields,state.fields)
    if state.name then item:setName(state.name) end
    replaceData(item:getModData(),state.data)
    if state.items then restoreContainer(item:getInventory(),state.items) end
    return item
end

restoreContainer = function(container, state)
    assert((container ~= nil) == (state ~= false), "container layout changed")
    if not container then return end
    container:removeAllItems()
    if container:getCapacity()~=state.capacity then container:setCapacity(state.capacity) end
    for _, item in ipairs(state.items) do
        local restored=restoreItem(item)
        assert(container:AddItem(restored) == restored, "container refused cargo")
    end
end

local function snapshot(v)
    local state = {
        script=v:getScriptName(), skin=v:getSkinIndex(), rust=v:getRust(), keyId=v:getKeyId(),
        hue=v:getColorHue(), saturation=v:getColorSaturation(), color=v:getColorValue(),
        quality=v:getEngineQuality(), loudness=v:getEngineLoudness(), power=v:getEnginePower(),
        ignition=v:isKeysInIgnition(), door=v:isKeyIsOnDoor(), hotwired=v:isHotwired(),
        broken=v:isHotwiredBroken(), key=captureItem(v:getCurrentKey(),0),
        data=clone(v:getModData(),0), parts={},
    }
    for i=0,v:getPartCount()-1 do
        local part=v:getPartByIndex(i)
        local door, window=part:getDoor(),part:getWindow()
        state.parts[part:getId()]={
            condition=part:getCondition(), amount=part:getContainerContentAmount(),
            data=clone(part:getModData(),0), item=captureItem(part:getInventoryItem(),0),
            container=captureContainer(part:getItemContainer(),0),
            door=door and {open=door:isOpen(),locked=door:isLocked()},
            window=window and {open=window:isOpen(),delta=window:getOpenDelta()},
        }
    end
    return state
end

function T.capture(vehicle)
    assert(not isClient(), "transport capture must run on the authority")
    local state = {version=1, portable=snapshot(vehicle)}
    if VSCCaptureVehicleTransport then
        state.native=assert(VSCCaptureVehicleTransport(vehicle),"native transport capture failed")
    end
    return state
end

function T.spawn(state, square, heading)
    assert(not isClient() and state.version==1, "unsupported transport state")
    local saved=state.portable
    if state.native and VSCSpawnVehicleTransport then
        return VSCSpawnVehicleTransport(state.native,saved.script,square,heading),true
    end
    return keys.spawnReplacement(saved.script,{id=saved.keyId},function()
        return addVehicleDebug(saved.script,IsoDirections.N,saved.skin,square)
    end)
end

function T.restore(state, v, native)
    assert(not isClient() and state.version==1, "unsupported transport state")
    local saved=state.portable
    if not native then
        assert(v:getScriptName()==saved.script, "different vehicle script")
        v:setSkinIndex(saved.skin)
        v:updateSkin()
        v:setRust(saved.rust)
        v:setColorHSV(saved.hue,saved.saturation,saved.color)
        v:setEngineFeature(saved.quality,saved.loudness,saved.power)
        keys.identity(v,{id=saved.keyId})
        replaceData(v:getModData(),saved.data)
        local generated=v:getCurrentKey()
        if generated then
            local ignition=assert(generated:getContainer(),"generated key has no ignition container")
            ignition:removeAllItems()
        end
        v:setCurrentKey(restoreItem(saved.key))
        v:setKeyIsOnDoor(saved.door)
        v:setHotwired(saved.hotwired)
        v:setHotwiredBroken(saved.broken)
        for id, row in pairs(saved.parts) do
            local part=assert(v:getPartById(id),"missing vehicle part "..id)
            part:setInventoryItem(restoreItem(row.item))
            part:setCondition(row.condition)
            replaceData(part:getModData(),row.data)
            local door, window=part:getDoor(),part:getWindow()
            if row.door then door:setOpen(row.door.open);door:setLocked(row.door.locked) end
            if row.window then window:setOpen(row.window.open);window:setOpenDelta(row.window.delta) end
            if row.amount ~= nil then part:setContainerContentAmount(row.amount) end
            restoreContainer(part:getItemContainer(),row.container)
            v:transmitPartItem(part)
            v:transmitPartCondition(part)
            v:transmitPartModData(part)
            if row.door then v:transmitPartDoor(part) end
            if row.window then v:transmitPartWindow(part) end
        end
        v:updatePartStats()
        v:updateTotalMass()
        v:transmitEngine()
        v:transmitColorHSV()
    end
    v:transmitAlarmed()
    v:transmitModData()
    if native and VSCVerifyVehicleTransport and not VSCVerifyVehicleTransport(state.native,v) then
        return false,"native vehicle parts or key"
    end
    return T.verify(state,v)
end

function T.verify(state,v,receiptKey)
    local actual=snapshot(v)
    if receiptKey then actual.data[receiptKey]=state.portable.data[receiptKey] end
    local mismatch=difference(state.portable,actual,"vehicle")
    return mismatch==nil,mismatch
end

return T
