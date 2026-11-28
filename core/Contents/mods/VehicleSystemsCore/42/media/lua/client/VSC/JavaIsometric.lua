require 'VSC/Settings'
require 'VSC/Registry'
local previousHeight,previousTerrain
local held=false
local function sync()
    if not VSCSetJavaIsometric or (VSC.CockpitDebug and VSC.CockpitDebug.luaPresentation) then return end
    local height,terrain=VSC.Settings.javaIsometric()
    if height~=previousHeight or terrain~=previousTerrain then
        VSCSetJavaIsometric(height,terrain);previousHeight=height;previousTerrain=terrain
    end
    local player=getPlayer();local vehicle=player and player:getVehicle()
    local active=player and not player:isDead() and VSC.Registry.get(vehicle)
        and (not VSCIsIsometricView or VSCIsIsometricView())
    if active and VSCSyncJavaIsometricFlight then
        local runtime=VSC.Runtime
        local body=runtime and runtime.vehicleId==vehicle:getId() and runtime.body
        local reading=not body and VSC.AvionicsAdapter and VSC.AvionicsAdapter.get(vehicle)
        local grounded=body and body.grounded
        if not body and reading then grounded=reading.grounded end
        if type(grounded)=='boolean' then VSCSyncJavaIsometricFlight(vehicle,grounded) end
    end
    if not active and held and VSCResetJavaIsometric then VSCResetJavaIsometric() end
    held=active and true or false
end
local function release()
    previousHeight=nil;previousTerrain=nil
    held=false
    if VSCResetJavaIsometric then VSCResetJavaIsometric() end
end
Events.OnTickEvenPaused.Add(sync)
Events.OnGameStart.Add(sync)
Events.OnMainMenuEnter.Add(release)
Events.OnDisconnect.Add(release)
Events.OnPlayerDeath.Add(release)
