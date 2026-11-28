require 'VSC/AircraftStorage'
require 'VSC/AircraftIndex'
require 'Vehicles/TimedActions/ISEnterVehicle'
require 'TimedActions/ISTimedActionQueue'

local S=VSC.AircraftStorage
local Action=ISBaseTimedAction:derive('VSCAircraftUnpackAction')

function Action:isValid()return S.canChange(self.character,self.aircraft,self.operation)end
function Action:waitToStart()
    self.character:faceThisObject(self.aircraft)
    return self.character:shouldBeTurning()
end
function Action:start()self:setActionAnim('VehicleWorkOnMid')end
function Action:perform()
    if self:isValid() then
        if isClient() then
            sendClientCommand(self.character,'VSCAircraftStorage','change',{id=self.aircraft:getId(),action=self.operation})
        else
            S.change(self.character,self.aircraft,self.operation)
        end
    end
    ISBaseTimedAction.perform(self)
end

local function queue(player,vehicle,operation)
    if not S.canChange(player,vehicle,operation) then return end
    local action=ISBaseTimedAction.new(Action,player)
    action.aircraft=vehicle;action.operation=operation;action.maxTime=player:isTimedActionInstant() and 1 or 150
    action.stopOnWalk=true;action.stopOnRun=true
    ISTimedActionQueue.add(action)
end

local original=ISEnterVehicle.isValid
function ISEnterVehicle:isValid()
    if not self.started and S.mode(self.vehicle) then return false end
    return original(self)
end

Events.OnFillWorldObjectContextMenu.Add(function(index,menu,_,test)
    if test then return end
    local player=getSpecificPlayer(index)
    for _,vehicle in ipairs(VSC.AircraftScan.list())do
        local operation=S.mode(vehicle) or 'pack'
        if S.canChange(player,vehicle,operation) then
            local label=operation=='pack' and 'UI_VSC_AircraftPack' or 'UI_VSC_AircraftUnpack'
            menu:addOption(getText(label),player,queue,vehicle,operation)
        end
    end
end)

local last=-1000
Events.OnTick.Add(function()
    local now=getTimestampMs()
    if now>=last and now-last<250 then return end
    last=now
    for _,vehicle in ipairs(VSC.AircraftScan.list())do
        if S.profiles[vehicle:getScriptName()] then S.apply(vehicle)end
    end
end)
