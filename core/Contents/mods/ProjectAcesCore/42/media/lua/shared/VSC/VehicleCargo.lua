require "VSC/VehicleTransport"

VSC = VSC or {}
VSC.VehicleCargo = VSC.VehicleCargo or {}
local legacyFlightStates = {"C172FlightData","PA18FlightData","MWHFlightData","JetFlightData"}
-- All carriers share these reservations for the life of the active world.
local reservedVehicles = setmetatable({}, {__mode="k"})
Events.OnInitGlobalModData.Add(function()
    reservedVehicles = setmetatable({}, {__mode="k"})
end)

-- A carrier provides persistent slot IDs, world-data and journal names. It owns
-- proximity, orientation, capacity and legacy formats. Never expose the slot
-- operations directly to client commands.
function VSC.VehicleCargo.new(options)
    local S = {}
    local pending = {}
    local placementCache = {}

    -- Global ModData and the vehicle DB are saved independently. Persist a
    -- placement intent before spawning so an older world save cannot replay it.
    local function journalPath(receipt)
        assert(#receipt==36 and receipt:match("^[%x%-]+$"),"invalid cargo receipt")
        return options.journal.."/"..receipt..".txt"
    end

    local function readPlacement(path)
        local reader=getFileReader(path,false)
        if not reader then return nil,false end
        local line=reader:readLine()
        reader:close()
        return line,true
    end

    local function placementLocked(receipt)
        if placementCache[receipt]==nil then
            local line,exists=readPlacement(journalPath(receipt))
            placementCache[receipt]=exists and line~="rolled back"
        end
        return placementCache[receipt]
    end

    local function recordPlacement(receipt,placing)
        local path=journalPath(receipt)
        local writer=getFileWriter(path,true,false)
        if not writer then return false end
        local line=placing and "placing" or "rolled back"
        local ok=pcall(function() writer:writeln(line) end)
        local closed=pcall(function() writer:close() end)
        if not (ok and closed and readPlacement(path)==line) then
            placementCache[receipt]=true
            return false
        end
        placementCache[receipt]=placing
        return true
    end

    local function key(car, slot)
        return tostring(car)..":"..tostring(slot)
    end

    local function records()
        return ModData.getOrCreate(options.records)
    end

    local function present(vehicle)
        if not vehicle or vehicle:isRemovedFromWorld() or not vehicle:getCurrentSquare() then return false end
        return getCell():getVehicles():contains(vehicle)
    end

    local function atDestination(vehicle,row)
        if not present(vehicle) then return false end
        local square=vehicle:getCurrentSquare()
        -- Stock addVehicleDebug starts at the tile origin. Core's native restore centers it.
        local offset=row.centered and .5 or 0
        return square:getZ()==row.level and math.floor(vehicle:getZ())==row.level
            and square:TreatAsSolidFloor() and not square:isWaterSquare()
            and (vehicle:getX()-row.x-offset)^2+(vehicle:getY()-row.y-offset)^2<.6^2
    end

    function S.status(car, slot)
        local row = records()[key(car,slot)]
        if not row then return "empty" end
        if row.phase == "loaded" and not placementLocked(row.receipt) then return row.receipt end
        return "busy"
    end

    function S.script(car, slot)
        local row = records()[key(car,slot)]
        return row and row.state.portable.script
    end

    function S.metadata(car, slot, receipt, name)
        local row = records()[key(car,slot)]
        if row and row.receipt == receipt and row.metadata then return row.metadata[name] end
    end

    local function parked(vehicle)
        local data=vehicle:getModData()
        local saved=data.AviationCoreAirbornePersistenceV1
        if type(saved)=="table" and saved.airborne==true then return false end
        for _, key in ipairs(legacyFlightStates) do
            local state=data[key]
            if type(state)=="table" and type(state.mode)=="string" and state.mode~="GROUND" then return false end
        end
        local definition=VSC.Registry and VSC.Registry.get(vehicle)
        return not (definition and VSC.WaterDeck and VSC.WaterDeck.hasRiders(vehicle,definition))
    end

    function S.load(car, slot, vehicle, level, metadata)
        local id = key(car,slot)
        if records()[id] or reservedVehicles[vehicle] then return "busy" end
        if not present(vehicle) or vehicle:getCurrentSquare():getZ() ~= level
            or math.floor(vehicle:getZ()) ~= level or not vehicle:isStopped()
            or not vehicle:getCurrentSquare():TreatAsSolidFloor() or vehicle:getCurrentSquare():isWaterSquare()
            or vehicle:isEngineRunning() or vehicle:isEngineStarted()
            or vehicle:getVehicleTowing() or vehicle:getVehicleTowedBy()
            or (options.isAircraft(slot) and not parked(vehicle)) then return "unsafeAircraft" end
        for seat=0,vehicle:getMaxPassengers()-1 do
            if vehicle:isSeatOccupied(seat) then return "unsafeAircraft" end
        end
        local ok,state = pcall(VSC.VehicleTransport.capture,vehicle)
        if not ok then print(options.log.." cargo capture: "..tostring(state));return "error" end
        local row = {phase="loading",receipt=getRandomUUID(),state=state,level=level}
        if metadata then
            if type(metadata) ~= "table" then return "error" end
            row.metadata = {}
            for name, value in pairs(metadata) do
                local kind = type(value)
                if type(name) ~= "string"
                    or (kind ~= "boolean" and kind ~= "string" and kind ~= "number") then return "error" end
                row.metadata[name] = value
            end
        end
        records()[id] = row
        reservedVehicles[vehicle] = true
        local removed,err = pcall(vehicle.permanentlyRemove,vehicle)
        if not removed then
            print(options.log.." cargo removal: "..tostring(err))
            if present(vehicle) then
                records()[id] = nil
                reservedVehicles[vehicle] = nil
                return "error"
            end
        end
        pending[id] = {vehicle=vehicle, at=getTimestampMs()+500}
        return "busy"
    end

    local function clearance(x,y,level,heading,length,width)
        local cell = getCell()
        local span = math.ceil(length+width)
        local angle = math.rad(heading)
        local dx,dy = math.sin(angle),math.cos(angle)
        local tiles = {}
        for ty=y-span,y+span do
            for tx=x-span,x+span do
                local along = math.abs((tx-x)*dx+(ty-y)*dy)
                local across = math.abs((tx-x)*dy-(ty-y)*dx)
                if along<=length and across<=width then
                    local sq = cell:getGridSquare(tx,ty,level)
                    if not sq or not sq:TreatAsSolidFloor() or sq:isWaterSquare() or sq:isSolid() or sq:isSolidTrans()
                       or sq:isVehicleIntersecting() or sq:getMovingObjects():size()>0 then return end
                    local north, west = tiles[tx..":"..(ty-1)], tiles[(tx-1)..":"..ty]
                    if (north and sq:isSomethingTo(north)) or (west and sq:isSomethingTo(west)) then return end
                    tiles[tx..":"..ty]=sq
                end
            end
        end
        return cell:getGridSquare(x,y,level)
    end

    local function rollback(id, row, candidate)
        row.phase="removing"
        local ok,err=pcall(candidate.permanentlyRemove,candidate)
        if not ok then
            print(options.log.." rollback removal: "..tostring(err))
            if present(candidate) then return end
        end
        pending[id]={vehicle=candidate,at=getTimestampMs()+500}
    end

    function S.unload(car, slot, receipt, x, y, level, heading, length, width)
        local id = key(car,slot)
        local row = records()[id]
        if not row then return "empty" end
        if not length or not width then return options.missingAircraft end
        if row.phase ~= "loaded" or row.receipt ~= receipt then return "busy" end
        if placementLocked(receipt) then return "busy" end
        if not getScriptManager():getVehicle(row.state.portable.script) then return options.missingAircraft end
        local square=clearance(x,y,level,heading,length,width)
        if not square then return "unsafeGround" end
        if not recordPlacement(receipt,true) then return "error" end

        row.phase="placing"
        row.x,row.y,row.level=x,y,level
        local candidate,native
        local ok,err=pcall(function()
            candidate,native=VSC.VehicleTransport.spawn(row.state,square,heading)
            if not candidate then return end
            reservedVehicles[candidate] = true
            row.centered=native==true
            candidate:setPreviouslyEntered(true)
            if not native then candidate:setAngles(0,heading,0) end
            local intact,mismatch=VSC.VehicleTransport.restore(row.state,candidate,native)
            assert(intact,"restored vehicle differs from cargo: "..tostring(mismatch))
            if options.isAircraft(slot) then candidate:getModData().VSCFlightState = nil end
            if options.restored then options.restored(candidate) end
            candidate:getModData()[options.marker]=receipt
            candidate:transmitModData()
            if native and VSCSaveVehicleTransport and VSCVehicleTransportSaved then
                row.sqlId=VSCSaveVehicleTransport(candidate)
                assert(row.sqlId>0,"unable to queue native vehicle save")
            end
        end)
        if not ok or not candidate then
            if candidate then rollback(id,row,candidate) end
            -- When spawn itself failed there may be a partially registered object.
            -- Leave the persisted intent locked instead of spawning a second one.
            print(options.log.." cargo placement: "..tostring(err))
            return "error"
        end
        pending[id]={vehicle=candidate,at=getTimestampMs()+1000}
        return "busy"
    end

    function S.tick(now)
        for id, job in pairs(pending) do
            if now>=job.at then
                local row = records()[id]
                local vehicle = job.vehicle
                if not row then
                    reservedVehicles[vehicle], pending[id] = nil, nil
                elseif row.phase=="loading" or row.phase=="removing" then
                    if vehicle:isRemovedFromWorld() and not present(vehicle) then
                        if row.phase=="loading" or recordPlacement(row.receipt,false) then row.phase="loaded" end
                        reservedVehicles[vehicle], pending[id] = nil, nil
                    end
                elseif row.phase=="placing" then
                    if atDestination(vehicle,row) and vehicle:getModData()[options.marker]==row.receipt then
                        if not row.sqlId or VSCVehicleTransportSaved and VSCVehicleTransportSaved(row.sqlId,row.receipt) then
                            records()[id]=nil
                            reservedVehicles[vehicle], pending[id] = nil, nil
                        elseif now-job.at>15000 then
                            -- Database ownership is uncertain. Keep the receipt locked.
                            pending[id]=nil
                        end
                    else
                        print(options.log.." refusing misplaced cargo at "..tostring(vehicle:getX())..","..
                            tostring(vehicle:getY())..","..tostring(vehicle:getZ()).." for "..row.x..","..row.y..","..row.level)
                        rollback(id,row,vehicle)
                    end
                end
            end
        end
    end

    Events.OnInitGlobalModData.Add(function() pending,placementCache={},{} end)
    return S
end
