require "VSC/Registry"
if not isServer() then return end
-- Native key removal is a server command in B42. The engine transition must
-- happen on that same authority, including removal from the stock dashboard.
Events.OnClientCommand.Add(function(module,command,player)
    if module~="vehicle" or command~="removeKeyFromIgnition" then return end
    local v=player and player:getVehicle()
    if v and v:getDriver()==player and VSC.Registry.get(v)
        and (v:isEngineRunning() or v:isEngineStarted() or v:isStarting()) then v:shutOff() end
end)
